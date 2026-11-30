package com.flash.assistant.core.phone

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.flash.assistant.core.data.UserSettings
import com.flash.assistant.service.FlashAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PhoneController(private val context: Context) {

    companion object {
        private const val TAG = "PhoneController"

        private val COMMON_APP_PACKAGES = mapOf(
            "youtube" to "com.google.android.youtube",
            "whatsapp" to "com.whatsapp",
            "chrome" to "com.android.chrome",
            "browser" to "com.android.chrome",
            "camera" to "com.google.android.GoogleCamera",
            "maps" to "com.google.android.apps.maps",
            "google maps" to "com.google.android.apps.maps",
            "calculator" to "com.google.android.calculator",
            "clock" to "com.google.android.deskclock",
            "spotify" to "com.spotify.music",
            "instagram" to "com.instagram.android",
            "facebook" to "com.facebook.katana",
            "telegram" to "org.telegram.messenger",
            "gmail" to "com.google.android.gm",
            "settings" to "com.android.settings",
            "play store" to "com.android.vending",
            "photos" to "com.google.android.apps.photos",
            "messages" to "com.google.android.apps.messaging",
            "phone" to "com.google.android.dialer"
        )
    }

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun executeAction(
        action: PhoneAction,
        settings: UserSettings = UserSettings(),
        onConfirmationRequired: (PendingConfirmation) -> Unit
    ): ExecutionResult {
        return when (action) {
            is PhoneAction.OpenApp -> {
                if (!settings.toolAppLauncher) {
                    return ExecutionResult(false, "App Launcher tool is disabled in Settings > Connected Tools.")
                }
                openApp(action.appName, action.packageName)
            }
            is PhoneAction.CloseApp -> {
                if (!settings.toolAccessibilityNav) {
                    return ExecutionResult(false, "Accessibility Navigation tool is disabled in Settings > Connected Tools.")
                }
                closeApp(action.appName)
            }
            is PhoneAction.SearchApps -> {
                if (!settings.toolAppLauncher) {
                    return ExecutionResult(false, "App Launcher tool is disabled in Settings > Connected Tools.")
                }
                val matches = searchInstalledApps(action.query)
                if (matches.isEmpty()) {
                    ExecutionResult(false, "No installed apps found matching \"${action.query}\".")
                } else {
                    val listText = matches.take(8).joinToString("\n") { "• ${it.appName} (${it.packageName})" }
                    ExecutionResult(true, "Installed apps matching \"${action.query}\":\n$listText")
                }
            }
            is PhoneAction.SearchContacts -> {
                if (!settings.toolCommunications) {
                    return ExecutionResult(false, "Communications tool is disabled in Settings > Connected Tools.")
                }
                if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
                    return ExecutionResult(
                        success = false,
                        message = "Contacts permission (READ_CONTACTS) is required to search contacts.",
                        needsPermission = Manifest.permission.READ_CONTACTS
                    )
                }
                val contacts = searchContacts(action.query)
                if (contacts.isEmpty()) {
                    ExecutionResult(false, "No contacts found matching \"${action.query}\".")
                } else {
                    val summary = contacts.take(6).joinToString("\n") { "• ${it.name}: ${it.phoneNumber}" }
                    ExecutionResult(true, "Matching contacts:\n$summary")
                }
            }
            is PhoneAction.NavigateBack -> requireAccessibilityNav(settings) { navigateBack() }
            is PhoneAction.NavigateHome -> requireAccessibilityNav(settings) { navigateHome() }
            is PhoneAction.NavigateRecents -> requireAccessibilityNav(settings) { navigateRecents() }
            is PhoneAction.ReadScreen -> requireAccessibilityNav(settings) { readScreenContent() }
            is PhoneAction.TapElement -> requireAccessibilityNav(settings) { tapElement(action.query) }
            is PhoneAction.TypeText -> requireAccessibilityNav(settings) { typeText(action.text) }
            is PhoneAction.Scroll -> requireAccessibilityNav(settings) { scroll(action.direction) }
            is PhoneAction.ToggleFlashlight -> {
                if (!settings.toolHardwareControls) {
                    return ExecutionResult(false, "Hardware Controls tool is disabled in Settings > Connected Tools.")
                }
                toggleFlashlight(action.enable)
            }
            is PhoneAction.AdjustVolume -> {
                if (!settings.toolHardwareControls) {
                    return ExecutionResult(false, "Hardware Controls tool is disabled in Settings > Connected Tools.")
                }
                adjustVolume(action.levelPercent, action.delta, action.stream)
            }
            is PhoneAction.AdjustBrightness -> {
                if (!settings.toolHardwareControls) {
                    return ExecutionResult(false, "Hardware Controls tool is disabled in Settings > Connected Tools.")
                }
                adjustBrightness(action.levelPercent)
            }
            is PhoneAction.CheckBattery -> checkBattery()
            is PhoneAction.OpenSettings -> openSettings(action.setting)
            is PhoneAction.InitiateCall -> {
                if (!settings.toolCommunications) {
                    return ExecutionResult(false, "Communications tool is disabled in Settings > Connected Tools.")
                }
                val resolved = resolvePhoneTarget(action.recipientName, action.phoneNumber)
                if (resolved.second.isBlank()) {
                    return if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
                        ExecutionResult(
                            success = false,
                            message = "Could not find phone number for \"${action.recipientName}\". Grant Contacts permission or specify a phone number.",
                            needsPermission = Manifest.permission.READ_CONTACTS
                        )
                    } else {
                        ExecutionResult(false, "No contact or phone number found for \"${action.recipientName}\".")
                    }
                }
                val (displayName, number) = resolved
                if (settings.confirmSensitiveActions) {
                    onConfirmationRequired(
                        PendingConfirmation(
                            title = "Confirm Phone Call",
                            description = "Call $displayName ($number)?",
                            warning = "This will open your phone dialer or place the call.",
                            onConfirm = { performCall(number) }
                        )
                    )
                    ExecutionResult(
                        success = true,
                        message = "Please confirm calling $displayName ($number).",
                        isPendingConfirmation = true
                    )
                } else {
                    performCall(number)
                }
            }
            is PhoneAction.PrepareSms -> {
                if (!settings.toolCommunications) {
                    return ExecutionResult(false, "Communications tool is disabled in Settings > Connected Tools.")
                }
                val resolved = resolvePhoneTarget(action.recipient, action.recipient)
                val targetNumber = resolved.second.ifBlank { action.recipient }
                val targetLabel = if (resolved.first != targetNumber && resolved.first.isNotBlank()) {
                    "${resolved.first} ($targetNumber)"
                } else {
                    targetNumber
                }
                if (settings.confirmSensitiveActions) {
                    onConfirmationRequired(
                        PendingConfirmation(
                            title = "Confirm SMS Draft",
                            description = "Prepare SMS to $targetLabel:\n\"${action.message}\"",
                            warning = "Your default messaging app will open with this draft.",
                            onConfirm = { performSms(targetNumber, action.message) }
                        )
                    )
                    ExecutionResult(
                        success = true,
                        message = "Please confirm preparing SMS to $targetLabel.",
                        isPendingConfirmation = true
                    )
                } else {
                    performSms(targetNumber, action.message)
                }
            }
            is PhoneAction.PrepareWhatsApp -> {
                if (!settings.toolCommunications) {
                    return ExecutionResult(false, "Communications tool is disabled in Settings > Connected Tools.")
                }
                val resolved = resolvePhoneTarget(action.recipient, action.recipient)
                val targetNumber = resolved.second.ifBlank { action.recipient }
                val targetLabel = if (resolved.first.isNotBlank() && resolved.first != targetNumber) {
                    "${resolved.first} ($targetNumber)"
                } else {
                    action.recipient
                }
                if (settings.confirmSensitiveActions) {
                    onConfirmationRequired(
                        PendingConfirmation(
                            title = "Confirm WhatsApp Draft",
                            description = "Prepare WhatsApp message to $targetLabel:\n\"${action.message}\"",
                            warning = "WhatsApp will open with your message pre-filled.",
                            onConfirm = { performWhatsApp(targetNumber, action.message) }
                        )
                    )
                    ExecutionResult(
                        success = true,
                        message = "Please confirm preparing WhatsApp message to $targetLabel.",
                        isPendingConfirmation = true
                    )
                } else {
                    performWhatsApp(targetNumber, action.message)
                }
            }
            is PhoneAction.SwitchPersonality -> {
                ExecutionResult(true, "Switched personality to ${action.personality.displayName}.")
            }
        }
    }

    private inline fun requireAccessibilityNav(
        settings: UserSettings,
        block: () -> ExecutionResult
    ): ExecutionResult {
        if (!settings.toolAccessibilityNav) {
            return ExecutionResult(false, "Accessibility Navigation tool is disabled in Settings > Connected Tools.")
        }
        return block()
    }

    fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun searchInstalledApps(query: String): List<InstalledAppInfo> {
        val cleanQuery = query.trim().lowercase()
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return try {
            val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            resolveInfos.mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = info.loadLabel(pm)?.toString() ?: return@mapNotNull null
                InstalledAppInfo(label, pkg)
            }.distinctBy { it.packageName }
                .filter {
                    cleanQuery.isEmpty() ||
                        it.appName.lowercase().contains(cleanQuery) ||
                        it.packageName.lowercase().contains(cleanQuery)
                }
                .sortedBy { it.appName }
        } catch (e: Exception) {
            Log.e(TAG, "Error querying launcher apps: ${e.message}", e)
            emptyList()
        }
    }

    fun searchContacts(query: String): List<ContactMatch> {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) return emptyList()
        val cleanQuery = query.trim()
        val results = mutableListOf<ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = if (cleanQuery.isNotEmpty()) {
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
        } else null
        val selectionArgs = if (cleanQuery.isNotEmpty()) {
            arrayOf("%$cleanQuery%", "%$cleanQuery%")
        } else null

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val seen = mutableSetOf<String>()
                while (cursor.moveToNext() && results.size < 20) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else continue
                    val number = if (numIdx >= 0) cursor.getString(numIdx) else continue
                    if (!name.isNullOrBlank() && !number.isNullOrBlank() && seen.add("$name|$number")) {
                        results.add(ContactMatch(name.trim(), number.trim()))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Contacts query failed: ${e.message}", e)
        }
        return results
    }

    private fun resolvePhoneTarget(nameOrNumber: String, rawNumber: String): Pair<String, String> {
        val candidate = rawNumber.ifBlank { nameOrNumber }.trim()
        val digitsOnly = candidate.filter { it.isDigit() || it == '+' }
        if (digitsOnly.length >= 3 && candidate.none { it.isLetter() }) {
            return nameOrNumber to digitsOnly
        }
        // Look up by contact name
        val matches = searchContacts(nameOrNumber)
        val best = matches.firstOrNull()
        return if (best != null) {
            best.name to best.phoneNumber.filter { it.isDigit() || it == '+' }
        } else {
            nameOrNumber to ""
        }
    }

    private fun openApp(appName: String, packageNameHint: String?): ExecutionResult {
        val cleanName = appName.trim().lowercase()
        val pm = context.packageManager

        if (!packageNameHint.isNullOrBlank()) {
            val intent = pm.getLaunchIntentForPackage(packageNameHint)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return ExecutionResult(true, "Opened $appName.")
            }
        }

        val mappedPackage = COMMON_APP_PACKAGES[cleanName]
        if (mappedPackage != null) {
            val intent = pm.getLaunchIntentForPackage(mappedPackage)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return ExecutionResult(true, "Opened $appName.")
            }
        }

        // Search launcher activities accurately
        val matches = searchInstalledApps(cleanName)
        val exactMatch = matches.firstOrNull { it.appName.equals(appName.trim(), ignoreCase = true) }
            ?: matches.firstOrNull()

        if (exactMatch != null) {
            val intent = pm.getLaunchIntentForPackage(exactMatch.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return ExecutionResult(true, "Opened ${exactMatch.appName}.")
            }
        }

        return ExecutionResult(false, "Could not find an installed app named \"$appName\" on this device.")
    }

    private fun closeApp(appName: String): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            val ok = service.performHome()
            if (ok) ExecutionResult(true, "Navigated Home from $appName.")
            else ExecutionResult(false, "Could not return Home via Accessibility Service.")
        } else {
            ExecutionResult(
                success = false,
                message = "Accessibility Service must be enabled to navigate away from $appName.",
                needsAccessibility = true
            )
        }
    }

    private fun navigateBack(): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            if (service.performBack()) ExecutionResult(true, "Navigated Back.")
            else ExecutionResult(false, "Failed to perform Back action.")
        } else {
            ExecutionResult(false, "Accessibility permission is required for Back navigation.", needsAccessibility = true)
        }
    }

    private fun navigateHome(): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            if (service.performHome()) ExecutionResult(true, "Navigated to Home screen.")
            else ExecutionResult(false, "Failed to perform Home action.")
        } else {
            ExecutionResult(false, "Accessibility permission is required for Home navigation.", needsAccessibility = true)
        }
    }

    private fun navigateRecents(): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            if (service.performRecents()) ExecutionResult(true, "Opened Recent Apps.")
            else ExecutionResult(false, "Failed to open Recent Apps.")
        } else {
            ExecutionResult(false, "Accessibility permission is required for Recent Apps.", needsAccessibility = true)
        }
    }

    private fun readScreenContent(): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            ExecutionResult(true, service.readVisibleContent())
        } else {
            ExecutionResult(
                false,
                "Accessibility permission is required to read visible screen content.",
                needsAccessibility = true
            )
        }
    }

    private fun tapElement(query: String): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            if (service.clickElementByText(query)) {
                ExecutionResult(true, "Tapped \"$query\".")
            } else {
                ExecutionResult(false, "Could not find a clickable control matching \"$query\" on screen.")
            }
        } else {
            ExecutionResult(false, "Accessibility permission is required to tap controls.", needsAccessibility = true)
        }
    }

    private fun typeText(text: String): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            if (service.typeTextIntoFocused(text)) {
                ExecutionResult(true, "Typed text into the active input field.")
            } else {
                ExecutionResult(false, "No editable input field is currently focused.")
            }
        } else {
            ExecutionResult(false, "Accessibility permission is required to type text.", needsAccessibility = true)
        }
    }

    private fun scroll(direction: String): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            val isDown = direction.equals("down", ignoreCase = true)
            if (service.scroll(isDown)) ExecutionResult(true, "Scrolled $direction.")
            else ExecutionResult(false, "No scrollable container found on current screen.")
        } else {
            ExecutionResult(false, "Accessibility permission is required to scroll.", needsAccessibility = true)
        }
    }

    fun toggleFlashlight(enable: Boolean): ExecutionResult {
        val manager = cameraManager ?: return ExecutionResult(false, "Camera hardware service is unavailable.")
        return try {
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                manager.setTorchMode(cameraId, enable)
                _isFlashlightOn.value = enable
                ExecutionResult(true, if (enable) "Flashlight turned on." else "Flashlight turned off.")
            } else {
                ExecutionResult(false, "This device does not expose a camera flash unit.")
            }
        } catch (e: CameraAccessException) {
            Log.e(TAG, "CameraAccessException toggling torch: ${e.message}")
            ExecutionResult(false, "Unable to toggle flashlight: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Error toggling flashlight: ${e.message}")
            ExecutionResult(false, "Unable to toggle flashlight: ${e.message}")
        }
    }

    private fun adjustVolume(levelPercent: Int?, delta: Int?, streamName: String): ExecutionResult {
        val audio = audioManager ?: return ExecutionResult(false, "Audio service unavailable.")
        val stream = when (streamName.lowercase()) {
            "voice", "call" -> AudioManager.STREAM_VOICE_CALL
            "ring", "ringer" -> AudioManager.STREAM_RING
            "alarm" -> AudioManager.STREAM_ALARM
            "notification" -> AudioManager.STREAM_NOTIFICATION
            else -> AudioManager.STREAM_MUSIC
        }

        val maxVolume = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
        val currentVolume = audio.getStreamVolume(stream)

        return try {
            when {
                levelPercent != null -> {
                    val target = ((levelPercent.coerceIn(0, 100) / 100.0) * maxVolume).toInt()
                    audio.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
                    ExecutionResult(true, "Media volume set to ${levelPercent.coerceIn(0, 100)}%.")
                }
                delta != null -> {
                    val direction = if (delta > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                    audio.adjustStreamVolume(stream, direction, AudioManager.FLAG_SHOW_UI)
                    val newVol = audio.getStreamVolume(stream)
                    val pct = (newVol * 100) / maxVolume
                    ExecutionResult(true, "Volume adjusted to $pct%.")
                }
                else -> {
                    val pct = (currentVolume * 100) / maxVolume
                    ExecutionResult(true, "Current volume is $pct%.")
                }
            }
        } catch (e: SecurityException) {
            ExecutionResult(false, "Do Not Disturb permission is required to adjust ringer volume.")
        } catch (e: Exception) {
            ExecutionResult(false, "Failed to adjust volume: ${e.message}")
        }
    }

    private fun adjustBrightness(levelPercent: Int?): ExecutionResult {
        return try {
            val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val msg = if (levelPercent != null) {
                "Opened Display Settings so you can set brightness to $levelPercent%."
            } else {
                "Opened Display Settings to adjust brightness."
            }
            ExecutionResult(true, msg)
        } catch (e: Exception) {
            ExecutionResult(false, "Failed to open Display Settings: ${e.message}")
        }
    }

    private fun checkBattery(): ExecutionResult {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return ExecutionResult(false, "Could not read battery telemetry on this device.")
        val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val tempTenths = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)

        if (level < 0 || scale <= 0) {
            return ExecutionResult(false, "Battery telemetry unavailable.")
        }
        val pct = (level * 100) / scale
        val statusText = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            else -> "Connected"
        }
        val tempStr = if (tempTenths > 0) " (${tempTenths / 10.0}°C)" else ""
        return ExecutionResult(true, "Battery is at $pct% ($statusText)$tempStr.")
    }

    private fun openSettings(setting: String): ExecutionResult {
        val (action, name) = when (setting.lowercase()) {
            "wifi", "wi-fi", "internet" -> Settings.ACTION_WIFI_SETTINGS to "Wi-Fi"
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth"
            "location", "gps" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location"
            "sound", "volume", "audio" -> Settings.ACTION_SOUND_SETTINGS to "Sound"
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS to "Display"
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS to "Accessibility"
            "application", "apps" -> Settings.ACTION_APPLICATION_SETTINGS to "Apps"
            else -> Settings.ACTION_SETTINGS to "Settings"
        }

        return try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "Opened $name Settings.")
        } catch (e: Exception) {
            ExecutionResult(false, "Could not open $name Settings: ${e.message}")
        }
    }

    private fun performCall(phoneNumber: String): ExecutionResult {
        return try {
            val cleanPhone = phoneNumber.filter { it.isDigit() || it == '+' }
            if (cleanPhone.isEmpty()) {
                return ExecutionResult(false, "Invalid phone number.")
            }
            val useDirectCall = hasPermission(Manifest.permission.CALL_PHONE)
            val intent = Intent(
                if (useDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL,
                Uri.parse("tel:$cleanPhone")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(
                true,
                if (useDirectCall) "Calling $phoneNumber..." else "Opened dialer with $phoneNumber."
            )
        } catch (e: Exception) {
            ExecutionResult(false, "Failed to initiate call: ${e.message}")
        }
    }

    private fun performSms(recipient: String, message: String): ExecutionResult {
        return try {
            val cleanPhone = recipient.filter { it.isDigit() || it == '+' }
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$cleanPhone")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "Opened SMS draft to $recipient.")
        } catch (e: Exception) {
            ExecutionResult(false, "Failed to prepare SMS: ${e.message}")
        }
    }

    private fun performWhatsApp(recipient: String, message: String): ExecutionResult {
        return try {
            val cleanNum = recipient.filter { it.isDigit() }
            val uri = if (cleanNum.isNotEmpty()) {
                Uri.parse("https://api.whatsapp.com/send?phone=$cleanNum&text=${Uri.encode(message)}")
            } else {
                Uri.parse("https://api.whatsapp.com/send?text=${Uri.encode(message)}")
            }
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                `package` = "com.whatsapp"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                ExecutionResult(true, "Opened WhatsApp with your message draft.")
            } catch (_: Exception) {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                ExecutionResult(true, "Opened WhatsApp web draft.")
            }
        } catch (e: Exception) {
            ExecutionResult(false, "Failed to open WhatsApp: ${e.message}")
        }
    }
}
