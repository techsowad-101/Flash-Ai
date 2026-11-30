package com.flash.assistant.core.phone

import com.flash.assistant.core.personality.Personality

sealed class PhoneAction {
    data class OpenApp(val appName: String, val packageName: String? = null) : PhoneAction()
    data class CloseApp(val appName: String, val packageName: String? = null) : PhoneAction()
    data class SearchApps(val query: String) : PhoneAction()
    data class SearchContacts(val query: String) : PhoneAction()
    object NavigateBack : PhoneAction()
    object NavigateHome : PhoneAction()
    object NavigateRecents : PhoneAction()
    object ReadScreen : PhoneAction()
    data class TapElement(val query: String) : PhoneAction()
    data class TypeText(val text: String) : PhoneAction()
    data class Scroll(val direction: String) : PhoneAction() // "up" or "down"
    data class ToggleFlashlight(val enable: Boolean) : PhoneAction()
    data class AdjustVolume(val levelPercent: Int? = null, val delta: Int? = null, val stream: String = "media") : PhoneAction()
    data class AdjustBrightness(val levelPercent: Int? = null, val delta: Int? = null) : PhoneAction()
    object CheckBattery : PhoneAction()
    data class OpenSettings(val setting: String) : PhoneAction() // "wifi", "bluetooth", "location", "sound", "display", "accessibility", "all"
    data class InitiateCall(val recipientName: String, val phoneNumber: String) : PhoneAction()
    data class PrepareSms(val recipient: String, val message: String) : PhoneAction()
    data class PrepareWhatsApp(val recipient: String, val message: String) : PhoneAction()
    data class SwitchPersonality(val personality: Personality) : PhoneAction()
}

data class ExecutionResult(
    val success: Boolean,
    val message: String,
    val needsAccessibility: Boolean = false,
    val needsPermission: String? = null,
    val isPendingConfirmation: Boolean = false
)

data class PendingConfirmation(
    val id: String = System.currentTimeMillis().toString(),
    val title: String,
    val description: String,
    val warning: String = "Please confirm this sensitive action before proceeding.",
    val onConfirm: () -> Unit,
    val onCancel: () -> Unit = {}
)

data class ContactMatch(
    val name: String,
    val phoneNumber: String
)

data class InstalledAppInfo(
    val appName: String,
    val packageName: String
)
