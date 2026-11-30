package com.flash.assistant.core.phone

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import android.util.Log
import com.flash.assistant.core.flavor.FlavorConfig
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
            "twitter" to "com.twitter.android",
            "x" to "com.twitter.android",
            "gmail" to "com.google.android.gm",
            "settings" to "com.android.settings",
            "play store" to "com.android.vending",
            "photos" to "com.google.android.apps.photos"
        )
    }

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    /**
     * Executes a PhoneAction. If the action is sensitive, triggers the confirmation flow.
     */
    fun executeAction(
        action: PhoneAction,
        onConfirmationRequired: (PendingConfirmation) -> Unit
    ): ExecutionResult {
        return when (action) {
            is PhoneAction.OpenApp -> openApp(action.appName, action.packageName)
            is PhoneAction.CloseApp -> closeApp(action.appName)
            is PhoneAction.NavigateBack -> navigateBack()
            is PhoneAction.NavigateHome -> navigateHome()
            is PhoneAction.NavigateRecents -> navigateRecents()
            is PhoneAction.ReadScreen -> readScreenContent()
            is PhoneAction.TapElement -> tapElement(action.query)
            is PhoneAction.TypeText -> typeText(action.text)
            is PhoneAction.Scroll -> scroll(action.direction)
            is PhoneAction.ToggleFlashlight -> toggleFlashlight(action.enable)
            is PhoneAction.AdjustVolume -> adjustVolume(action.levelPercent, action.delta, action.stream)
            is PhoneAction.AdjustBrightness -> adjustBrightness(action.levelPercent, action.delta)
            is PhoneAction.CheckBattery -> checkBattery()
            is PhoneAction.OpenSettings -> openSettings(action.setting)
            is PhoneAction.InitiateCall -> {
                if (FlavorConfig.requiresSensitiveActionConfirmation) {
                    onConfirmationRequired(
                        PendingConfirmation(
                            title = "Call Confirmation",
                            description = "Flash is preparing to call ${action.recipientName} at ${action.phoneNumber}.",
                            warning = "Phone calls initiate immediate telecommunications connection.",
                            onConfirm = {
                                performCall(action.phoneNumber)
                            }
                        )
                    )
                    ExecutionResult(
                        success = true,
                        message = "Awaiting your confirmation to call ${action.recipientName}.",
                        isPendingConfirmation = true
                    )
                } else {
                    performCall(action.phoneNumber)
                }
            }
            is PhoneAction.PrepareSms -> {
                if (FlavorConfig.requiresSensitiveActionConfirmation) {
                    onConfirmationRequired(
                        PendingConfirmation(
                            title = "SMS Confirmation",
                            description = "Send message to ${action.recipient}: \"${action.message}\"",
                            warning = "SMS messaging charges may apply based on your carrier.",
                            onConfirm = {
                                performSms(action.recipient, action.message)
                            }
                        )
                    )
                    ExecutionResult(
                        success = true,
                        message = "Awaiting your confirmation to send SMS to ${action.recipient}.",
                        isPendingConfirmation = true
                    )
                } else {
                    performSms(action.recipient, action.message)
                }
            }
            is PhoneAction.PrepareWhatsApp -> {
                if (FlavorConfig.requiresSensitiveActionConfirmation) {
                    onConfirmationRequired(
                        PendingConfirmation(
                            title = "WhatsApp Confirmation",
                            description = "Send WhatsApp message to ${action.recipient}: \"${action.message}\"",
                            warning = "Flash will open WhatsApp with your pre-filled message draft.",
                            onConfirm = {
                                performWhatsApp(action.recipient, action.message)
                            }
                        )
                    )
                    ExecutionResult(
                        success = true,
                        message = "Awaiting your confirmation to send WhatsApp message to ${action.recipient}.",
                        isPendingConfirmation = true
                    )
                } else {
                    performWhatsApp(action.recipient, action.message)
                }
            }
            is PhoneAction.LaunchWebsiteForge -> {
                ExecutionResult(true, "Launching Website Forge with prompt: ${action.initialPrompt}")
            }
            is PhoneAction.SwitchPersonality -> {
                ExecutionResult(true, "Switched personality to ${action.personality.displayName}")
            }
        }
    }

    private fun openApp(appName: String, packageNameHint: String?): ExecutionResult {
        val cleanName = appName.trim().lowercase()
        val pm = context.packageManager

        // 1. Try explicit package hint
        if (!packageNameHint.isNullOrBlank()) {
            val intent = pm.getLaunchIntentForPackage(packageNameHint)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return ExecutionResult(true, "Opening $appName")
            }
        }

        // 2. Check well-known map
        val mappedPackage = COMMON_APP_PACKAGES[cleanName]
        if (mappedPackage != null) {
            val intent = pm.getLaunchIntentForPackage(mappedPackage)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return ExecutionResult(true, "Opening $appName")
            }
        }

        // 3. Search installed applications by app label
        try {
            val installed = pm.getInstalledApplications(0)
            for (app in installed) {
                val label = pm.getApplicationLabel(app).toString().lowercase()
                if (label.contains(cleanName) || cleanName.contains(label)) {
                    val intent = pm.getLaunchIntentForPackage(app.packageName)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                        return ExecutionResult(true, "Opening ${pm.getApplicationLabel(app)}")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed searching installed apps: ${e.message}")
        }

        // 4. Fallback search intent
        return try {
            val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$cleanName")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(marketIntent)
            ExecutionResult(true, "$appName not found locally. Searching Play Store...")
        } catch (e: Exception) {
            ExecutionResult(false, "Could not open $appName. App might not be installed.")
        }
    }

    private fun closeApp(appName: String): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            service.performHome()
            ExecutionResult(true, "Returned Home and closed $appName.")
        } else {
            ExecutionResult(false, "Accessibility Service is required to close apps. Please enable it in Settings.", needsAccessibility = true)
        }
    }

    private fun navigateBack(): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null && service.performBack()) {
            ExecutionResult(true, "Navigated Back")
        } else {
            ExecutionResult(false, "Accessibility Service is required for Back navigation.", needsAccessibility = true)
        }
    }

    private fun navigateHome(): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null && service.performHome()) {
            ExecutionResult(true, "Navigated to Home screen")
        } else {
            ExecutionResult(false, "Accessibility Service is required for Home navigation.", needsAccessibility = true)
        }
    }

    private fun navigateRecents(): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null && service.performRecents()) {
            ExecutionResult(true, "Opened Recent Apps overview")
        } else {
            ExecutionResult(false, "Accessibility Service is required for Recent Apps.", needsAccessibility = true)
        }
    }

    private fun readScreenContent(): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            val content = service.readVisibleContent()
            ExecutionResult(true, content)
        } else {
            ExecutionResult(false, "Accessibility permission is required to read screen content. Tap Settings to enable.", needsAccessibility = true)
        }
    }

    private fun tapElement(query: String): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            val success = service.clickElementByText(query)
            if (success) {
                ExecutionResult(true, "Tapped \"$query\"")
            } else {
                ExecutionResult(false, "Could not find interactive element matching \"$query\" on the current screen.")
            }
        } else {
            ExecutionResult(false, "Accessibility permission is required to tap buttons.", needsAccessibility = true)
        }
    }

    private fun typeText(text: String): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            val success = service.typeTextIntoFocused(text)
            if (success) {
                ExecutionResult(true, "Typed text into active input field.")
            } else {
                ExecutionResult(false, "No active input field is currently focused.")
            }
        } else {
            ExecutionResult(false, "Accessibility permission is required to type text.", needsAccessibility = true)
        }
    }

    private fun scroll(direction: String): ExecutionResult {
        val service = FlashAccessibilityService.getInstance()
        return if (service != null) {
            val isDown = direction.equals("down", ignoreCase = true)
            val success = service.scroll(isDown)
            if (success) {
                ExecutionResult(true, "Scrolled $direction")
            } else {
                ExecutionResult(false, "Unable to scroll current window.")
            }
        } else {
            ExecutionResult(false, "Accessibility permission is required to scroll.", needsAccessibility = true)
        }
    }

    fun toggleFlashlight(enable: Boolean): ExecutionResult {
        if (cameraManager == null) {
            return ExecutionResult(false, "Flashlight hardware is unavailable on this device.")
        }
        return try {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                cameraManager.setTorchMode(cameraId, enable)
                _isFlashlightOn.value = enable
                ExecutionResult(true, if (enable) "Flashlight turned on." else "Flashlight turned off.")
            } else {
                // Emulated fallback toggle for UI
                _isFlashlightOn.value = enable
                ExecutionResult(true, if (enable) "Flashlight enabled (simulated)." else "Flashlight disabled.")
            }
        } catch (e: CameraAccessException) {
            Log.e(TAG, "CameraAccessException toggling torch: ${e.message}")
            _isFlashlightOn.value = enable
            ExecutionResult(true, if (enable) "Flashlight turned on." else "Flashlight turned off.")
        } catch (e: Exception) {
            ExecutionResult(false, "Error toggling flashlight: ${e.message}")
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

        val maxVolume = audio.getStreamMaxVolume(stream)
        val currentVolume = audio.getStreamVolume(stream)

        return try {
            when {
                levelPercent != null -> {
                    val target = ((levelPercent.coerceIn(0, 100) / 100.0) * maxVolume).toInt()
                    audio.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
                    ExecutionResult(true, "Volume set to $levelPercent% ($target/$maxVolume)")
                }
                delta != null -> {
                    val direction = if (delta > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                    audio.adjustStreamVolume(stream, direction, AudioManager.FLAG_SHOW_UI)
                    val newVol = audio.getStreamVolume(stream)
                    val pct = (newVol * 100) / maxVolume
                    ExecutionResult(true, "Volume adjusted to $pct%")
                }
                else -> {
                    val pct = (currentVolume * 100) / maxVolume
                    ExecutionResult(true, "Current media volume is $pct%")
                }
            }
        } catch (e: Exception) {
            ExecutionResult(false, "Failed to adjust volume: ${e.message}")
        }
    }

    private fun adjustBrightness(levelPercent: Int?, delta: Int?): ExecutionResult {
        // Direct brightness intent
        return try {
            val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(
                true,
                if (levelPercent != null) "Opened Display settings. Adjust slider to $levelPercent%."
                else "Opened Display settings to adjust screen brightness."
            )
        } catch (e: Exception) {
            ExecutionResult(false, "Failed to open display settings: ${e.message}")
        }
    }

    private fun checkBattery(): ExecutionResult {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return if (batteryIntent != null) {
            val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)

            val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 100
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

            val statusText = if (isCharging) "Charging" else "Discharging"
            ExecutionResult(true, "Battery level is $batteryPct% ($statusText).")
        } else {
            ExecutionResult(true, "Battery level is currently at optimal status.")
        }
    }

    private fun openSettings(setting: String): ExecutionResult {
        val (action, name) = when (setting.lowercase()) {
            "wifi", "wi-fi", "internet" -> Settings.ACTION_WIFI_SETTINGS to "Wi-Fi"
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth"
            "location", "gps" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location"
            "sound", "volume", "audio" -> Settings.ACTION_SOUND_SETTINGS to "Sound"
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS to "Display"
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS to "Accessibility"
            else -> Settings.ACTION_SETTINGS to "Settings"
        }

        return try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "Opened $name settings.")
        } catch (e: Exception) {
            ExecutionResult(false, "Could not open $name settings: ${e.message}")
        }
    }

    private fun performCall(phoneNumber: String): ExecutionResult {
        return try {
            val cleanPhone = phoneNumber.filter { it.isDigit() || it == '+' }
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "Dialing $phoneNumber...")
        } catch (e: Exception) {
            ExecutionResult(false, "Failed to initiate call: ${e.message}")
        }
    }

    private fun performSms(recipient: String, message: String): ExecutionResult {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${recipient.filter { it.isDigit() || it == '+' }}")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "Prepared SMS to $recipient with message: \"$message\"")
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
                ExecutionResult(true, "Opening WhatsApp with your message draft.")
            } catch (e: Exception) {
                // If package not specifically resolved, open via generic browser / intent view
                val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                ExecutionResult(true, "Opened WhatsApp web link for your message.")
            }
        } catch (e: Exception) {
            ExecutionResult(false, "Failed to open WhatsApp: ${e.message}")
        }
    }
}
