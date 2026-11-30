package com.flash.assistant.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flash.assistant.core.ai.AssistantEngine
import com.flash.assistant.core.ai.DiagnosticsResult
import com.flash.assistant.core.data.AppLanguage
import com.flash.assistant.core.data.ResponseStyle
import com.flash.assistant.core.firebase.FirebaseInitManager
import com.flash.assistant.core.license.LicenseManager
import com.flash.assistant.core.personality.Personality
import com.flash.assistant.core.phone.PhoneAction
import com.flash.assistant.core.voice.VoiceConfig
import com.flash.assistant.service.FlashAccessibilityService
import com.flash.assistant.ui.components.LiquidGlassBackdrop
import com.flash.assistant.ui.components.LiquidGlassPanel
import com.flash.assistant.ui.theme.StatusError
import com.flash.assistant.ui.theme.StatusSuccess
import com.flash.assistant.ui.theme.StatusWarning
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SettingsScreen(
    engine: AssistantEngine,
    licenseManager: LicenseManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val settings by engine.memoryRepository.settings.collectAsStateWithLifecycle()
    val memories by engine.memoryRepository.memories.collectAsStateWithLifecycle()
    val licenseState by licenseManager.licenseState.collectAsStateWithLifecycle()
    val convCount by engine.memoryRepository.conversationCount.collectAsStateWithLifecycle(initialValue = 0)
    val msgCount by engine.memoryRepository.messageCount.collectAsStateWithLifecycle(initialValue = 0)
    val memCount by engine.memoryRepository.memoryCount.collectAsStateWithLifecycle(initialValue = 0)
    val isAccessActive by FlashAccessibilityService.isServiceActive.collectAsStateWithLifecycle()
    val isFlashlightOn by engine.phoneController.isFlashlightOn.collectAsStateWithLifecycle()
    val firebaseStatus by FirebaseInitManager.status.collectAsStateWithLifecycle()

    var expandedSection by remember { mutableStateOf<String?>("voice") }

    // Local editing states synced cleanly
    var profileName by remember(settings.userName) { mutableStateOf(settings.userName) }
    var profileBio by remember(settings.userBio) { mutableStateOf(settings.userBio) }
    var customInstr by remember(settings.customInstructions) { mutableStateOf(settings.customInstructions) }
    var newMemoryText by remember { mutableStateOf("") }
    var licenseInput by remember { mutableStateOf("") }
    var speechRate by remember(settings.speechRate) { mutableFloatStateOf(settings.speechRate) }
    var speechPitch by remember(settings.pitch) { mutableFloatStateOf(settings.pitch) }
    var contextWindow by remember(settings.contextWindowSize) { mutableFloatStateOf(settings.contextWindowSize.toFloat()) }

    var diagnosticsResult by remember { mutableStateOf<DiagnosticsResult?>(null) }
    var isRunningDiagnostics by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmResetSettings by remember { mutableStateOf(false) }
    var deviceToolOutput by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        Toast.makeText(context, "Permissions updated", Toast.LENGTH_SHORT).show()
    }

    LiquidGlassBackdrop(isDark = settings.isDarkTheme) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .testTag("settings_screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
                )
            }

            // 1. Account and Profile
            item {
                SettingsSectionCard(
                    id = "account",
                    title = "Account & Profile",
                    subtitle = settings.userName.ifBlank { "Set up your profile & edition" },
                    icon = Icons.Default.Person,
                    expanded = expandedSection == "account",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "account") null else "account" }
                ) {
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        label = { Text("Your Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = profileBio,
                        onValueChange = { profileBio = it },
                        label = { Text("About You (Role, Interests)") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateProfile(profileName, profileBio)
                                Toast.makeText(context, "Profile saved", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Profile") }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Access Key (${licenseState.planName})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = licenseInput,
                            onValueChange = { licenseInput = it },
                            placeholder = { Text("FLASH-PRO-2026", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val res = licenseManager.activateKey(licenseInput)
                                if (res.isSuccess) {
                                    licenseInput = ""
                                    Toast.makeText(context, "License activated", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "Invalid key", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Activate") }
                    }
                }
            }

            // 2. Personalization
            item {
                SettingsSectionCard(
                    id = "personalization",
                    title = "Personalization",
                    subtitle = "${settings.personality.displayName} • ${settings.responseStyle.label}",
                    icon = Icons.Default.Tune,
                    expanded = expandedSection == "personalization",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "personalization") null else "personalization" }
                ) {
                    Text("Assistant Personality", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Personality.entries.forEach { p ->
                        val selected = settings.personality == p
                        SelectableRow(
                            title = p.displayName,
                            subtitle = p.subtitle,
                            selected = selected,
                            onClick = { engine.memoryRepository.updatePersonality(p) }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Response Style", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ResponseStyle.entries.forEach { style ->
                            val selected = settings.responseStyle == style
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { engine.memoryRepository.updateResponseStyle(style) }
                            ) {
                                Text(
                                    text = style.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customInstr,
                        onValueChange = { customInstr = it },
                        label = { Text("Custom System Instructions") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateCustomInstructions(customInstr)
                                Toast.makeText(context, "Instructions saved", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Custom Instructions") }
                }
            }

            // 3. Memory Management
            item {
                SettingsSectionCard(
                    id = "memory",
                    title = "Memory Management",
                    subtitle = if (settings.memoryEnabled) "$memCount saved memories" else "Memory paused",
                    icon = Icons.Default.Psychology,
                    expanded = expandedSection == "memory",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "memory") null else "memory" }
                ) {
                    SettingsSwitchRow(
                        title = "Enable Cross-Conversation Memory",
                        subtitle = "Allow Flash to remember key context across chats",
                        checked = settings.memoryEnabled,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateMemorySettings(it, settings.autoExtractMemory)
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Auto-Learn Personal Preferences",
                        subtitle = "Automatically extract helpful facts you share",
                        checked = settings.autoExtractMemory,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateMemorySettings(settings.memoryEnabled, it)
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newMemoryText,
                            onValueChange = { newMemoryText = it },
                            placeholder = { Text("Add memory fact...", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (newMemoryText.isNotBlank()) {
                                    val fact = newMemoryText
                                    newMemoryText = ""
                                    scope.launch { engine.memoryRepository.addMemory("User", fact) }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add memory", tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    memories.forEach { fact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "[${fact.category}] ${fact.content}",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { scope.launch { engine.memoryRepository.removeMemory(fact.id) } },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete memory", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    if (memories.isNotEmpty()) {
                        TextButton(
                            onClick = { scope.launch { engine.memoryRepository.clearAllMemories() } }
                        ) {
                            Text("Clear All Memories", color = StatusError)
                        }
                    }
                }
            }

            // 4. Voice Settings
            item {
                SettingsSectionCard(
                    id = "voice",
                    title = "Voice Settings",
                    subtitle = "${settings.voiceName} • ${String.format(Locale.US, "%.1fx", settings.speechRate)}",
                    icon = Icons.Default.RecordVoiceOver,
                    expanded = expandedSection == "voice",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "voice") null else "voice" }
                ) {
                    VoiceConfig.AVAILABLE_VOICES.forEach { voice ->
                        SelectableRow(
                            title = "${voice.name} (${voice.gender})",
                            subtitle = voice.description,
                            selected = settings.voiceName.equals(voice.id, ignoreCase = true),
                            onClick = { engine.memoryRepository.updateVoice(voice.id) }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Speech Rate: ${String.format(Locale.US, "%.2fx", speechRate)}", fontSize = 12.sp)
                    Slider(
                        value = speechRate,
                        onValueChange = {
                            speechRate = it
                            scope.launch { engine.memoryRepository.settingsStore.updateSpeechParams(it, speechPitch) }
                        },
                        valueRange = 0.6f..1.6f
                    )

                    Text("Voice Pitch: ${String.format(Locale.US, "%.2fx", speechPitch)}", fontSize = 12.sp)
                    Slider(
                        value = speechPitch,
                        onValueChange = {
                            speechPitch = it
                            scope.launch { engine.memoryRepository.settingsStore.updateSpeechParams(speechRate, it) }
                        },
                        valueRange = 0.65f..1.3f
                    )

                    SettingsSwitchRow(
                        title = "Real-Time Live Voice",
                        subtitle = "Bidirectional low-latency voice conversation with barge-in",
                        checked = settings.enableGeminiLiveVoice,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateVoiceBehavior(
                                    settings.autoSpeakChatReplies,
                                    settings.continuousListening,
                                    it
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Auto-Speak Chat Replies",
                        subtitle = "Automatically read text chat responses aloud",
                        checked = settings.autoSpeakChatReplies,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateVoiceBehavior(
                                    it,
                                    settings.continuousListening,
                                    settings.enableGeminiLiveVoice
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Continuous Hands-Free Listening",
                        subtitle = "Keep voice loop active after Flash responds",
                        checked = settings.continuousListening,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateVoiceBehavior(
                                    settings.autoSpeakChatReplies,
                                    it,
                                    settings.enableGeminiLiveVoice
                                )
                            }
                        }
                    )

                    Button(
                        onClick = {
                            val sample = if (settings.appLanguage == AppLanguage.BENGALI) {
                                "নমস্কার, আমি ফ্ল্যাশ। আমি বাংলা এবং ইংরেজি উভয় ভাষাতেই সাহায্য করতে পারি।"
                            } else {
                                "Flash online. Speaking with a natural, mature masculine voice."
                            }
                            engine.liveClient.speakText(sample)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Test Voice Output") }
                }
            }

            // 5. Language Settings
            item {
                SettingsSectionCard(
                    id = "language",
                    title = "Language Settings",
                    subtitle = "${settings.appLanguage.displayName} (${settings.speechLocale})",
                    icon = Icons.Default.Language,
                    expanded = expandedSection == "language",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "language") null else "language" }
                ) {
                    Text("Assistant Response Language", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    AppLanguage.entries.forEach { lang ->
                        SelectableRow(
                            title = lang.displayName,
                            subtitle = "Speech locale: ${lang.speechLocale}",
                            selected = settings.appLanguage == lang,
                            onClick = { engine.memoryRepository.updateLanguage(lang, lang.speechLocale) }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Speech Recognition Dialect", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    val locales = listOf(
                        "en-US" to "English (US)",
                        "en-IN" to "English (India / Banglish)",
                        "bn-BD" to "বাংলা (Bangladesh)",
                        "bn-IN" to "বাংলা (India)"
                    )
                    locales.forEach { (code, label) ->
                        SelectableRow(
                            title = label,
                            subtitle = code,
                            selected = settings.speechLocale == code,
                            onClick = { engine.memoryRepository.updateLanguage(settings.appLanguage, code) }
                        )
                    }
                }
            }

            // 6. Appearance
            item {
                SettingsSectionCard(
                    id = "appearance",
                    title = "Appearance",
                    subtitle = if (settings.isDarkTheme) "Liquid Dark" else "Clean Light",
                    icon = Icons.Default.Palette,
                    expanded = expandedSection == "appearance",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "appearance") null else "appearance" }
                ) {
                    SettingsSwitchRow(
                        title = "Liquid Dark Mode",
                        subtitle = "Deep obsidian glass backdrop",
                        checked = settings.isDarkTheme,
                        onCheckedChange = { engine.memoryRepository.updateTheme(it) }
                    )
                    SettingsSwitchRow(
                        title = "Reduced Motion",
                        subtitle = "Minimize orb floating and pulse animations",
                        checked = settings.isReducedMotion,
                        onCheckedChange = { engine.memoryRepository.updateReducedMotion(it) }
                    )
                    SettingsSwitchRow(
                        title = "Material You Dynamic Color",
                        subtitle = "Adapt accent palette to device wallpaper (Android 12+)",
                        checked = settings.isDynamicColor,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateAppearance(
                                    settings.isDarkTheme,
                                    settings.isReducedMotion,
                                    it
                                )
                            }
                        }
                    )
                }
            }

            // 7. Notification Settings
            item {
                SettingsSectionCard(
                    id = "notifications",
                    title = "Notification & Haptic Settings",
                    subtitle = if (settings.hapticFeedback) "Haptics active" else "Muted",
                    icon = Icons.Default.Notifications,
                    expanded = expandedSection == "notifications",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "notifications") null else "notifications" }
                ) {
                    SettingsSwitchRow(
                        title = "Voice Session Indicator",
                        subtitle = "Show status feedback during active listening",
                        checked = settings.voiceStatusNotification,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateNotifications(
                                    it, settings.actionAlerts, settings.hapticFeedback
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Phone Action Alerts",
                        subtitle = "Display toast/status updates for device commands",
                        checked = settings.actionAlerts,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateNotifications(
                                    settings.voiceStatusNotification, it, settings.hapticFeedback
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Haptic Feedback",
                        subtitle = "Subtle tactile pulse when triggering voice orb",
                        checked = settings.hapticFeedback,
                        onCheckedChange = {
                            if (it) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateNotifications(
                                    settings.voiceStatusNotification, settings.actionAlerts, it
                                )
                            }
                        }
                    )
                }
            }

            // 8. Privacy and Permissions
            item {
                SettingsSectionCard(
                    id = "privacy",
                    title = "Privacy & Permissions",
                    subtitle = if (isAccessActive) "Accessibility connected" else "Manage device permissions",
                    icon = Icons.Default.Security,
                    expanded = expandedSection == "privacy",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "privacy") null else "privacy" }
                ) {
                    PermissionRow(
                        name = "Microphone (Voice Input)",
                        granted = engine.phoneController.hasPermission(Manifest.permission.RECORD_AUDIO),
                        onAction = { permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) }
                    )
                    PermissionRow(
                        name = "Contacts (Search & Call)",
                        granted = engine.phoneController.hasPermission(Manifest.permission.READ_CONTACTS),
                        onAction = { permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS)) }
                    )
                    PermissionRow(
                        name = "Phone Calls (Direct Dial)",
                        granted = engine.phoneController.hasPermission(Manifest.permission.CALL_PHONE),
                        onAction = { permissionLauncher.launch(arrayOf(Manifest.permission.CALL_PHONE)) }
                    )
                    PermissionRow(
                        name = "Accessibility Service (Navigation & Screen Read)",
                        granted = isAccessActive,
                        onAction = {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    SettingsSwitchRow(
                        title = "Save Chat History Locally",
                        subtitle = "Persist conversations on this device",
                        checked = settings.saveChatHistory,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updatePrivacy(it, settings.confirmSensitiveActions)
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Confirm Sensitive Actions",
                        subtitle = "Always ask before calls, SMS, or WhatsApp drafts",
                        checked = settings.confirmSensitiveActions,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updatePrivacy(settings.saveChatHistory, it)
                            }
                        }
                    )
                }
            }

            // 9. Connected Tools
            item {
                SettingsSectionCard(
                    id = "tools",
                    title = "Connected Tools & Phone Control",
                    subtitle = "App launcher, navigation, hardware, contacts",
                    icon = Icons.Default.Build,
                    expanded = expandedSection == "tools",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "tools") null else "tools" }
                ) {
                    SettingsSwitchRow(
                        title = "App Launcher & Search",
                        subtitle = "Open and search installed Android apps",
                        checked = settings.toolAppLauncher,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateConnectedTools(
                                    it, settings.toolAccessibilityNav, settings.toolHardwareControls, settings.toolCommunications
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Accessibility Screen & Navigation",
                        subtitle = "Back, Home, Recents, Read Screen, Tap, Scroll",
                        checked = settings.toolAccessibilityNav,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateConnectedTools(
                                    settings.toolAppLauncher, it, settings.toolHardwareControls, settings.toolCommunications
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Hardware & Device Settings",
                        subtitle = "Flashlight, Volume, Brightness, Battery, Wi-Fi/BT",
                        checked = settings.toolHardwareControls,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateConnectedTools(
                                    settings.toolAppLauncher, settings.toolAccessibilityNav, it, settings.toolCommunications
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Contacts, Calls, SMS & WhatsApp",
                        subtitle = "Search contacts and prepare communication drafts",
                        checked = settings.toolCommunications,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateConnectedTools(
                                    settings.toolAppLauncher, settings.toolAccessibilityNav, settings.toolHardwareControls, it
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Quick Hardware Verification", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val res = engine.phoneController.executeAction(
                                    PhoneAction.ToggleFlashlight(!isFlashlightOn),
                                    settings
                                ) {}
                                deviceToolOutput = res.message
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(if (isFlashlightOn) "Torch Off" else "Torch On", fontSize = 12.sp) }

                        OutlinedButton(
                            onClick = {
                                val res = engine.phoneController.executeAction(PhoneAction.CheckBattery, settings) {}
                                deviceToolOutput = res.message
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Battery", fontSize = 12.sp) }

                        OutlinedButton(
                            onClick = {
                                val res = engine.phoneController.executeAction(PhoneAction.ReadScreen, settings) {}
                                deviceToolOutput = res.message
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Read Screen", fontSize = 12.sp) }
                    }

                    deviceToolOutput?.let { out ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(out, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // 10. Conversation Settings
            item {
                SettingsSectionCard(
                    id = "conversation",
                    title = "Conversation Settings",
                    subtitle = "Context window: ${settings.contextWindowSize} msgs",
                    icon = Icons.AutoMirrored.Filled.Chat,
                    expanded = expandedSection == "conversation",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "conversation") null else "conversation" }
                ) {
                    SettingsSwitchRow(
                        title = "Auto-Generate Chat Titles",
                        subtitle = "Summarize the first prompt into a short title",
                        checked = settings.autoGenerateTitles,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateConversationPrefs(
                                    it,
                                    settings.contextWindowSize,
                                    settings.streamResponses,
                                    settings.enableWebSearchGrounding
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Stream Responses Live",
                        subtitle = "Show words immediately as they generate",
                        checked = settings.streamResponses,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateConversationPrefs(
                                    settings.autoGenerateTitles,
                                    settings.contextWindowSize,
                                    it,
                                    settings.enableWebSearchGrounding
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Google Search Grounding",
                        subtitle = "Use live Google Search for up-to-date facts and citations",
                        checked = settings.enableWebSearchGrounding,
                        onCheckedChange = {
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateConversationPrefs(
                                    settings.autoGenerateTitles,
                                    settings.contextWindowSize,
                                    settings.streamResponses,
                                    it
                                )
                            }
                        }
                    )
                    Text("Context History Window: ${contextWindow.toInt()} messages", fontSize = 12.sp)
                    Slider(
                        value = contextWindow,
                        onValueChange = {
                            contextWindow = it
                            scope.launch {
                                engine.memoryRepository.settingsStore.updateConversationPrefs(
                                    settings.autoGenerateTitles,
                                    it.toInt(),
                                    settings.streamResponses,
                                    settings.enableWebSearchGrounding
                                )
                            }
                        },
                        valueRange = 4f..40f
                    )
                }
            }

            // 11. Data Management
            item {
                SettingsSectionCard(
                    id = "data",
                    title = "Data Management",
                    subtitle = "$convCount chats • $msgCount messages",
                    icon = Icons.Default.Storage,
                    expanded = expandedSection == "data",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "data") null else "data" }
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val json = engine.memoryRepository.exportConversationsJson()
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, "Flash AI Chat History Export")
                                    putExtra(Intent.EXTRA_TEXT, json)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Export Conversations"))
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export All Conversations (JSON)") }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { confirmClearHistory = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear All Chat History", color = StatusError) }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { confirmResetSettings = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Reset All Settings", color = StatusWarning) }
                }
            }

            // 12. API and Service Status
            item {
                SettingsSectionCard(
                    id = "status",
                    title = "API & Service Status",
                    subtitle = diagnosticsResult?.message ?: "Verify AI, Speech & Device Services",
                    icon = Icons.Default.CloudDone,
                    expanded = expandedSection == "status",
                    isDark = settings.isDarkTheme,
                    onToggle = { expandedSection = if (expandedSection == "status") null else "status" }
                ) {
                    StatusLine(
                        "FirebaseApp",
                        if (firebaseStatus.isFirebaseInitialized) "Initialized" else "Not Initialized",
                        firebaseStatus.isFirebaseInitialized
                    )
                    StatusLine(
                        "App Check",
                        if (firebaseStatus.isAppCheckConfigured) "Configured" else (firebaseStatus.errorMessage ?: "Pending"),
                        firebaseStatus.isAppCheckConfigured
                    )
                    StatusLine("Speech Recognition", if (engine.liveClient.isSpeechRecognitionAvailable()) "Native Recognizer Ready" else "Classic Audio Ready", true)
                    StatusLine("Text-to-Speech Engine", if (engine.liveClient.isTtsAvailable()) "Ready (${settings.voiceName})" else "Initializing...", engine.liveClient.isTtsAvailable())
                    StatusLine("Accessibility Service", if (isAccessActive) "Connected" else "Not Enabled", isAccessActive)
                    StatusLine(
                        "AI Logic Service",
                        diagnosticsResult?.message ?: "Not tested yet",
                        diagnosticsResult?.success ?: true
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (!isRunningDiagnostics) {
                                isRunningDiagnostics = true
                                scope.launch {
                                    diagnosticsResult = engine.geminiBrain.runDiagnostics()
                                    isRunningDiagnostics = false
                                }
                            }
                        },
                        enabled = !isRunningDiagnostics,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isRunningDiagnostics) "Testing Connection..." else "Run Live AI Diagnostics")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear All Chats?") },
            text = { Text("All saved conversations and messages will be permanently deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            engine.memoryRepository.clearAllConversations()
                            confirmClearHistory = false
                            Toast.makeText(context, "Chat history cleared", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmResetSettings) {
        AlertDialog(
            onDismissRequest = { confirmResetSettings = false },
            title = { Text("Reset All Settings?") },
            text = { Text("Restore voice, language, appearance, and personalization settings to defaults.") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            engine.memoryRepository.settingsStore.resetAll()
                            confirmResetSettings = false
                            Toast.makeText(context, "Settings reset", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetSettings = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    id: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    isDark: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    LiquidGlassPanel(
        shape = RoundedCornerShape(22.dp),
        isDark = isDark,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_section_$id")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))
                    content()
                }
            }
        }
    }
}

@Composable
private fun SelectableRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(
    name: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = if (granted) "Granted" else "Not granted",
                fontSize = 11.sp,
                color = if (granted) StatusSuccess else StatusWarning
            )
        }
        OutlinedButton(
            onClick = onAction,
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(if (granted) "Manage" else "Allow", fontSize = 11.sp)
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String, ok: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (ok) StatusSuccess else StatusError
        )
    }
}
