package com.flash.assistant.core.ai

import com.flash.assistant.core.personality.Personality
import com.flash.assistant.core.phone.PhoneAction
import java.util.regex.Pattern

/**
 * Fast local intent parser for unambiguous phone actions in English, Bengali, and Banglish.
 * Conversational queries or complex phrasing are delegated to GeminiBrain.
 */
object IntentParser {

    fun parse(input: String): PhoneAction? {
        val trimmed = input.trim()
        val text = trimmed.lowercase()

        // 1. Flashlight / Torch (English + Banglish + Bengali)
        if (matches(text, ".*(turn on|switch on|enable|start|on koro|chalu koro|jalao)\\s+(the\\s+)?(flashlight|torch|flash light).*") ||
            matches(text, ".*(flashlight|torch)\\s+(on|chalu|koro).*") ||
            text.contains("ফ্ল্যাশলাইট অন") || text.contains("টর্চ অন") || text.contains("লাইট জ্বালাও")
        ) {
            return PhoneAction.ToggleFlashlight(true)
        }
        if (matches(text, ".*(turn off|switch off|disable|stop|off koro|bandho koro|bujhao)\\s+(the\\s+)?(flashlight|torch|flash light).*") ||
            matches(text, ".*(flashlight|torch)\\s+(off|bandho).*") ||
            text.contains("ফ্ল্যাশলাইট অফ") || text.contains("ফ্ল্যাশলাইট বন্ধ") || text.contains("টর্চ বন্ধ")
        ) {
            return PhoneAction.ToggleFlashlight(false)
        }

        // 2. System Navigation
        if (matches(text, "^(go back|navigate back|back jao|piche jao|back)$") || text == "পিছনে যাও") {
            return PhoneAction.NavigateBack
        }
        if (matches(text, "^(go home|home screen|go to home|home)$") || text == "হোম স্ক্রিনে যাও") {
            return PhoneAction.NavigateHome
        }
        if (matches(text, "^(recent apps|recents|open recents|switch apps)$")) {
            return PhoneAction.NavigateRecents
        }

        // 3. Read Screen
        if (matches(text, ".*(read screen|read visible screen|what is on my screen|screen poro).*") ||
            text.contains("স্ক্রিন পড়ো") || text.contains("স্ক্রিনে কি আছে")
        ) {
            return PhoneAction.ReadScreen
        }

        // 4. Tap / Click / Type / Scroll
        val tapMatcher = Pattern.compile("^(?:tap|click|press)\\s+(?:on\\s+)?(.+)$", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (tapMatcher.matches()) {
            val query = tapMatcher.group(1)?.trim().orEmpty()
            if (query.isNotEmpty() && !query.contains("flashlight") && !query.contains("torch")) {
                return PhoneAction.TapElement(query)
            }
        }

        val typeMatcher = Pattern.compile("^(?:type|enter text)\\s+(.+)$", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (typeMatcher.matches()) {
            val content = typeMatcher.group(1)?.trim().orEmpty()
            if (content.isNotEmpty()) return PhoneAction.TypeText(content)
        }

        if (matches(text, "^(scroll down|swipe down)$")) return PhoneAction.Scroll("down")
        if (matches(text, "^(scroll up|swipe up)$")) return PhoneAction.Scroll("up")

        // 5. Battery
        if (matches(text, "^(check battery|battery level|battery status|what is my battery|battery koto).*") ||
            text.contains("ব্যাটারি কত") || text.contains("ব্যাটারি স্ট্যাটাস")
        ) {
            return PhoneAction.CheckBattery
        }

        // 6. Volume
        if (matches(text, "^(volume up|increase volume|raise volume|louder)$")) {
            return PhoneAction.AdjustVolume(delta = 1)
        }
        if (matches(text, "^(volume down|decrease volume|lower volume|quieter)$")) {
            return PhoneAction.AdjustVolume(delta = -1)
        }
        val volPctMatcher = Pattern.compile("^(?:set\\s+)?volume\\s+(?:to\\s+)?(\\d{1,3})\\s*(?:%|percent)?$", Pattern.CASE_INSENSITIVE).matcher(text)
        if (volPctMatcher.matches()) {
            val pct = volPctMatcher.group(1)?.toIntOrNull()
            if (pct != null) return PhoneAction.AdjustVolume(levelPercent = pct)
        }

        // 7. Brightness
        if (matches(text, ".*(brightness settings|adjust brightness|increase brightness|decrease brightness).*")) {
            return PhoneAction.AdjustBrightness()
        }

        // 8. Device Settings shortcuts
        if (matches(text, "^open\\s+(wifi|wi-fi)\\s*(settings)?$")) return PhoneAction.OpenSettings("wifi")
        if (matches(text, "^open\\s+bluetooth\\s*(settings)?$")) return PhoneAction.OpenSettings("bluetooth")
        if (matches(text, "^open\\s+(location|gps)\\s*(settings)?$")) return PhoneAction.OpenSettings("location")
        if (matches(text, "^open\\s+sound\\s*(settings)?$")) return PhoneAction.OpenSettings("sound")
        if (matches(text, "^open\\s+(display|brightness)\\s*(settings)?$")) return PhoneAction.OpenSettings("display")
        if (matches(text, "^open\\s+accessibility\\s*(settings)?$")) return PhoneAction.OpenSettings("accessibility")
        if (matches(text, "^open\\s+(device\\s+)?settings$")) return PhoneAction.OpenSettings("all")

        // 9. Search Apps / Search Contacts
        val searchAppMatcher = Pattern.compile("^(?:search|find)\\s+(?:installed\\s+)?apps?\\s+(?:named\\s+|for\\s+)?(.+)$", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (searchAppMatcher.matches()) {
            val query = searchAppMatcher.group(1)?.trim().orEmpty()
            if (query.isNotEmpty()) return PhoneAction.SearchApps(query)
        }

        val searchContactMatcher = Pattern.compile("^(?:search|find)\\s+contacts?\\s+(?:named\\s+|for\\s+)?(.+)$", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (searchContactMatcher.matches()) {
            val query = searchContactMatcher.group(1)?.trim().orEmpty()
            if (query.isNotEmpty()) return PhoneAction.SearchContacts(query)
        }

        // 10. WhatsApp / SMS / Call
        val waMatcher = Pattern.compile("^(?:send\\s+)?whatsapp\\s+(?:to\\s+)?([a-zA-Z0-9_+]+)\\s+(.+)$", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (waMatcher.matches()) {
            val recipient = waMatcher.group(1)?.trim().orEmpty()
            val msg = waMatcher.group(2)?.trim().orEmpty()
            if (recipient.isNotEmpty() && msg.isNotEmpty()) {
                return PhoneAction.PrepareWhatsApp(recipient, msg)
            }
        }

        val smsMatcher = Pattern.compile("^(?:send\\s+)?(?:sms|text)\\s+(?:to\\s+)?([a-zA-Z0-9_+]+)\\s+(.+)$", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (smsMatcher.matches()) {
            val recipient = smsMatcher.group(1)?.trim().orEmpty()
            val msg = smsMatcher.group(2)?.trim().orEmpty()
            if (recipient.isNotEmpty() && msg.isNotEmpty() && !recipient.equals("whatsapp", ignoreCase = true)) {
                return PhoneAction.PrepareSms(recipient, msg)
            }
        }

        val callMatcher = Pattern.compile("^(?:call|dial|phone)\\s+(?:to\\s+)?([a-zA-Z0-9_+ ]+)$", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (callMatcher.matches()) {
            val target = callMatcher.group(1)?.trim().orEmpty()
            if (target.isNotEmpty() && !target.contains("screen") && !target.contains("flashlight")) {
                return PhoneAction.InitiateCall(target, target)
            }
        }

        // 11. Open App (strictly simple "open <app>" command)
        val openAppMatcher = Pattern.compile("^(?:open|launch)\\s+([a-zA-Z0-9 ]{2,25})$", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (openAppMatcher.matches()) {
            val app = openAppMatcher.group(1)?.trim().orEmpty()
            if (app.isNotEmpty() &&
                !app.contains("setting") &&
                !app.contains("flashlight") &&
                !app.contains("torch")
            ) {
                return PhoneAction.OpenApp(app)
            }
        }

        // 12. Close App
        val closeAppMatcher = Pattern.compile("^(?:close|exit)\\s+([a-zA-Z0-9 ]{2,25})$", Pattern.CASE_INSENSITIVE).matcher(trimmed)
        if (closeAppMatcher.matches()) {
            val app = closeAppMatcher.group(1)?.trim().orEmpty()
            if (app.isNotEmpty()) return PhoneAction.CloseApp(app)
        }

        // 13. Personality switch
        if (text.contains("switch") || text.contains("change personality")) {
            for (personality in Personality.entries) {
                if (text.contains(personality.displayName.lowercase()) ||
                    text.contains(personality.name.lowercase().replace("_", " "))
                ) {
                    return PhoneAction.SwitchPersonality(personality)
                }
            }
        }

        return null
    }

    /**
     * Parses a Gemini tool command tag if emitted inside an AI response:
     * [[PHONE_ACTION:TYPE|arg1|arg2]]
     */
    fun parseToolTag(tagContent: String): PhoneAction? {
        val parts = tagContent.split("|").map { it.trim() }
        if (parts.isEmpty()) return null
        val type = parts[0].uppercase()
        val arg1 = parts.getOrNull(1).orEmpty()
        val arg2 = parts.getOrNull(2).orEmpty()

        return when (type) {
            "OPEN_APP" -> if (arg1.isNotBlank()) PhoneAction.OpenApp(arg1) else null
            "SEARCH_APPS" -> if (arg1.isNotBlank()) PhoneAction.SearchApps(arg1) else null
            "SEARCH_CONTACTS" -> if (arg1.isNotBlank()) PhoneAction.SearchContacts(arg1) else null
            "NAV_BACK" -> PhoneAction.NavigateBack
            "NAV_HOME" -> PhoneAction.NavigateHome
            "NAV_RECENTS" -> PhoneAction.NavigateRecents
            "READ_SCREEN" -> PhoneAction.ReadScreen
            "TAP" -> if (arg1.isNotBlank()) PhoneAction.TapElement(arg1) else null
            "TYPE" -> if (arg1.isNotBlank()) PhoneAction.TypeText(arg1) else null
            "SCROLL" -> PhoneAction.Scroll(if (arg1.equals("up", true)) "up" else "down")
            "FLASHLIGHT_ON" -> PhoneAction.ToggleFlashlight(true)
            "FLASHLIGHT_OFF" -> PhoneAction.ToggleFlashlight(false)
            "VOLUME_PCT" -> arg1.toIntOrNull()?.let { PhoneAction.AdjustVolume(levelPercent = it) }
            "VOLUME_UP" -> PhoneAction.AdjustVolume(delta = 1)
            "VOLUME_DOWN" -> PhoneAction.AdjustVolume(delta = -1)
            "BRIGHTNESS" -> PhoneAction.AdjustBrightness(arg1.toIntOrNull())
            "BATTERY" -> PhoneAction.CheckBattery
            "SETTINGS" -> PhoneAction.OpenSettings(arg1.ifBlank { "all" })
            "CALL" -> if (arg1.isNotBlank()) PhoneAction.InitiateCall(arg1, arg2.ifBlank { arg1 }) else null
            "SMS" -> if (arg1.isNotBlank() && arg2.isNotBlank()) PhoneAction.PrepareSms(arg1, arg2) else null
            "WHATSAPP" -> if (arg1.isNotBlank() && arg2.isNotBlank()) PhoneAction.PrepareWhatsApp(arg1, arg2) else null
            else -> null
        }
    }

    private fun matches(input: String, regex: String): Boolean {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(input).matches()
    }
}
