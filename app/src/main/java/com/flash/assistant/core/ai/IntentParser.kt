package com.flash.assistant.core.ai

import com.flash.assistant.core.personality.Personality
import com.flash.assistant.core.phone.PhoneAction
import java.util.regex.Pattern

/**
 * Natural language intent parser for on-device voice and text commands.
 * Supports English, Hindi, and Hinglish command structures.
 */
object IntentParser {

    fun parse(input: String): PhoneAction? {
        val trimmed = input.trim()
        val text = trimmed.lowercase()

        // 1. Flashlight / Torch
        if (matches(text, ".*(turn on|switch on|enable|start|jalao|chalu karo)\\s+(flashlight|torch|light).*") ||
            matches(text, ".*(flashlight|torch)\\s+(on|chalu).*")
        ) {
            return PhoneAction.ToggleFlashlight(true)
        }
        if (matches(text, ".*(turn off|switch off|disable|stop|bujhao|band karo)\\s+(flashlight|torch|light).*") ||
            matches(text, ".*(flashlight|torch)\\s+(off|band).*")
        ) {
            return PhoneAction.ToggleFlashlight(false)
        }

        // 2. Navigation
        if (matches(text, ".*(go back|navigate back|back jao|piche jao|^back$).*")) {
            return PhoneAction.NavigateBack
        }
        if (matches(text, ".*(go home|home screen|ghar jao|^home$).*")) {
            return PhoneAction.NavigateHome
        }
        if (matches(text, ".*(recent apps|recents|switch apps|task manager|^recents$).*")) {
            return PhoneAction.NavigateRecents
        }

        // 3. Screen reading
        if (matches(text, ".*(read screen|what is on my screen|read content|screen padho|kya likha hai).*")) {
            return PhoneAction.ReadScreen
        }

        // 4. Tap / Click
        val tapMatcher = Pattern.compile("(?:tap|click|press|dabaao)\\s+(?:on\\s+)?(.+)", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (tapMatcher.matches()) {
            val query = tapMatcher.group(1)?.trim() ?: ""
            if (query.isNotEmpty() && !query.contains("flashlight") && !query.contains("torch")) {
                return PhoneAction.TapElement(query)
            }
        }

        // 5. Scroll
        if (matches(text, ".*(scroll down|swipe down|niche scroll|niche jao).*")) {
            return PhoneAction.Scroll("down")
        }
        if (matches(text, ".*(scroll up|swipe up|upar scroll|upar jao).*")) {
            return PhoneAction.Scroll("up")
        }

        // 6. Battery
        if (matches(text, ".*(battery|battery level|battery status|kitni battery|charge kitna).*")) {
            return PhoneAction.CheckBattery
        }

        // 7. Volume
        if (matches(text, ".*(volume up|increase volume|raise volume|awaz badhao|louder).*")) {
            return PhoneAction.AdjustVolume(delta = 1)
        }
        if (matches(text, ".*(volume down|decrease volume|lower volume|awaz kam|quieter).*")) {
            return PhoneAction.AdjustVolume(delta = -1)
        }
        val volPctMatcher = Pattern.compile(".*(?:volume|awaz)\\s+(?:to\\s+)?(\\d{1,3})\\s*%.*", Pattern.CASE_INSENSITIVE).matcher(text)
        if (volPctMatcher.matches()) {
            val pct = volPctMatcher.group(1)?.toIntOrNull()
            if (pct != null) return PhoneAction.AdjustVolume(levelPercent = pct)
        }

        // 8. Brightness
        if (matches(text, ".*(brightness up|increase brightness|roshni badhao).*")) {
            return PhoneAction.AdjustBrightness(delta = 1)
        }
        if (matches(text, ".*(brightness down|decrease brightness|roshni kam).*")) {
            return PhoneAction.AdjustBrightness(delta = -1)
        }
        val brightMatcher = Pattern.compile(".*(?:brightness|screen brightness)\\s+(?:to\\s+)?(\\d{1,3})\\s*%.*", Pattern.CASE_INSENSITIVE).matcher(text)
        if (brightMatcher.matches()) {
            val pct = brightMatcher.group(1)?.toIntOrNull()
            if (pct != null) return PhoneAction.AdjustBrightness(levelPercent = pct)
        }

        // 9. Settings
        if (matches(text, ".*(wifi|wi-fi).*settings.*") || matches(text, ".*open wifi.*")) {
            return PhoneAction.OpenSettings("wifi")
        }
        if (matches(text, ".*bluetooth.*settings.*") || matches(text, ".*open bluetooth.*")) {
            return PhoneAction.OpenSettings("bluetooth")
        }
        if (matches(text, ".*(location|gps).*settings.*") || matches(text, ".*open location.*")) {
            return PhoneAction.OpenSettings("location")
        }
        if (matches(text, ".*sound.*settings.*") || matches(text, ".*volume settings.*")) {
            return PhoneAction.OpenSettings("sound")
        }
        if (matches(text, ".*(display|brightness).*settings.*")) {
            return PhoneAction.OpenSettings("display")
        }
        if (matches(text, ".*(accessibility settings|open accessibility).*")) {
            return PhoneAction.OpenSettings("accessibility")
        }
        if (matches(text, ".*(open settings|settings kholo|^settings$).*")) {
            return PhoneAction.OpenSettings("all")
        }

        // 10. WhatsApp message: e.g. "send whatsapp to rahul hello there" or "whatsapp john meet me at 5"
        val waMatcher = Pattern.compile("(?:send\\s+)?whatsapp\\s+(?:to\\s+)?([a-zA-Z0-9_+]+)\\s+(.+)", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (waMatcher.matches()) {
            val recipient = waMatcher.group(1)?.trim() ?: ""
            val msg = waMatcher.group(2)?.trim() ?: ""
            if (recipient.isNotEmpty() && msg.isNotEmpty()) {
                return PhoneAction.PrepareWhatsApp(recipient, msg)
            }
        }

        // 11. SMS message: e.g. "send sms to 9876543210 I am coming" or "text rahul call me later"
        val smsMatcher = Pattern.compile("(?:send\\s+)?(?:sms|message|text)\\s+(?:to\\s+)?([a-zA-Z0-9_+]+)\\s+(.+)", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (smsMatcher.matches()) {
            val recipient = smsMatcher.group(1)?.trim() ?: ""
            val msg = smsMatcher.group(2)?.trim() ?: ""
            if (recipient.isNotEmpty() && msg.isNotEmpty() && !recipient.equals("whatsapp", ignoreCase = true)) {
                return PhoneAction.PrepareSms(recipient, msg)
            }
        }

        // 12. Phone Call: e.g. "call Rahul", "call 9876543210", "dial 100", "phone lagao mom ko"
        val callMatcher = Pattern.compile("(?:call|dial|phone lagao|phone karo)\\s+(?:to\\s+)?([a-zA-Z0-9_+ ]+)", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (callMatcher.matches()) {
            val target = callMatcher.group(1)?.trim() ?: ""
            if (target.isNotEmpty() && !target.contains("screen") && !target.contains("flashlight")) {
                return PhoneAction.InitiateCall(target, target)
            }
        }

        // 13. Open App: e.g. "open youtube", "launch camera", "kholo whatsapp", "start calculator"
        val openAppMatcher = Pattern.compile("(?:open|launch|start|kholo)\\s+([a-zA-Z0-9 ]+)", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (openAppMatcher.matches()) {
            val app = openAppMatcher.group(1)?.trim() ?: ""
            if (app.isNotEmpty() && !app.contains("setting") && !app.contains("flashlight") && !app.contains("torch") && !app.contains("camera light")) {
                return PhoneAction.OpenApp(app)
            }
        }

        // 14. Close App
        val closeAppMatcher = Pattern.compile("(?:close|exit|band karo)\\s+([a-zA-Z0-9 ]+)", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (closeAppMatcher.matches()) {
            val app = closeAppMatcher.group(1)?.trim() ?: ""
            if (app.isNotEmpty() && !app.contains("flashlight") && !app.contains("torch")) {
                return PhoneAction.CloseApp(app)
            }
        }

        // 15. Personality Switch
        for (personality in Personality.entries) {
            if (text.contains(personality.name.lowercase().replace("_", " ")) ||
                text.contains(personality.displayName.lowercase()) ||
                (personality == Personality.GF_MODE && (text.contains("supportive companion") || text.contains("friend mode") || text.contains("companion mode")))
            ) {
                if (text.contains("switch") || text.contains("mode") || text.contains("personality") || text.contains("change to")) {
                    return PhoneAction.SwitchPersonality(personality)
                }
            }
        }

        // 16. Website Forge: "create website ...", "build website ...", "website forge ..."
        val forgeMatcher = Pattern.compile("(?:create|build|generate|make)\\s+(?:a\\s+)?website\\s*(?:for|about)?\\s*(.*)", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (forgeMatcher.matches()) {
            val prompt = forgeMatcher.group(1)?.trim() ?: "Modern cyber portfolio website"
            return PhoneAction.LaunchWebsiteForge(if (prompt.isBlank()) "Modern cyber portfolio" else prompt)
        }

        return null
    }

    private fun matches(input: String, regex: String): Boolean {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(input).matches()
    }
}
