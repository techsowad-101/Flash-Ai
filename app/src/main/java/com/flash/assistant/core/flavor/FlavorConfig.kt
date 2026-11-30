package com.flash.assistant.core.flavor

/**
 * Supported build flavor configurations.
 * - DIRECT: Direct distribution build with advanced automation capabilities.
 * - PLAY: Google Play compliant build with strict policy compliance and user disclosure prompts.
 */
enum class BuildFlavor(val id: String, val displayName: String, val description: String) {
    DIRECT(
        id = "direct",
        displayName = "Direct Edition",
        description = "Direct APK edition with full accessibility automations and deep phone control."
    ),
    PLAY(
        id = "play",
        displayName = "Play Store Edition",
        description = "Google Play Store compliant edition with intent-first actions and standard disclosure dialogs."
    );

    companion object {
        fun fromId(id: String): BuildFlavor {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: DIRECT
        }
    }
}

object FlavorConfig {
    var activeFlavor: BuildFlavor = BuildFlavor.DIRECT
        private set

    fun setFlavor(flavor: BuildFlavor) {
        activeFlavor = flavor
    }

    /**
     * In Direct edition, deep screen touch gestures and system action automation are enabled.
     * In Play edition, touch gestures require prominent in-app disclosure.
     */
    val isDeepAutomationAllowed: Boolean
        get() = activeFlavor == BuildFlavor.DIRECT

    /**
     * Whether app requires Google Play policy prominent disclosure dialog.
     */
    val requiresProminentDisclosure: Boolean
        get() = activeFlavor == BuildFlavor.PLAY

    /**
     * Social media agents require explicit user preview and confirmation in all flavors.
     */
    val requiresSocialMediaConfirmation: Boolean
        get() = true

    /**
     * Sensitive phone actions (calling, SMS, WhatsApp) require explicit confirmation.
     */
    val requiresSensitiveActionConfirmation: Boolean
        get() = true
}
