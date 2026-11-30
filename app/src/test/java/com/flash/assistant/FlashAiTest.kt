package com.flash.assistant

import com.flash.assistant.core.ai.IntentParser
import com.flash.assistant.core.brand.AssistantBrand
import com.flash.assistant.core.flavor.BuildFlavor
import com.flash.assistant.core.flavor.FlavorConfig
import com.flash.assistant.core.personality.Personality
import com.flash.assistant.core.phone.PhoneAction
import com.flash.assistant.core.voice.VoiceConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashAiTest {

    @Test
    fun testAssistantBrandConstants() {
        assertEquals("Flash", AssistantBrand.NAME)
        assertEquals("Flash AI", AssistantBrand.FULL_NAME)
        assertEquals("Your Intelligent AI Companion", AssistantBrand.TAGLINE)
        assertEquals("Charon", AssistantBrand.DEFAULT_VOICE)
        assertEquals("com.flash.assistant", AssistantBrand.APPLICATION_ID)
    }

    @Test
    fun testMaleVoiceConfiguration() {
        assertEquals("Charon", VoiceConfig.DEFAULT_VOICE_NAME)

        val charonValidation = VoiceConfig.validateVoice("Charon")
        assertTrue(charonValidation.isSuccess)
        assertEquals("Charon", charonValidation.getOrNull())

        val invalidValidation = VoiceConfig.validateVoice("NonExistentVoice")
        assertTrue(invalidValidation.isFailure)

        val charonOption = VoiceConfig.AVAILABLE_VOICES.find { it.id == "Charon" }
        assertNotNull(charonOption)
        assertEquals("Male", charonOption?.gender)
        assertTrue(charonOption?.isDefault == true)
    }

    @Test
    fun testAllTenPersonalitiesPresentAndSafe() {
        assertEquals(10, Personality.entries.size)

        // Verify GF_MODE is a friendly, supportive, non-romantic companion
        val gfMode = Personality.GF_MODE
        assertEquals("Supportive Companion", gfMode.displayName)
        assertTrue(gfMode.systemPrompt.contains("non-romantic", ignoreCase = true))
        assertTrue(gfMode.systemPrompt.contains("supportive", ignoreCase = true))

        // Verify default Flash personality
        assertEquals(Personality.FLASH, Personality.DEFAULT)
        assertTrue(Personality.FLASH.systemPrompt.contains("Charon", ignoreCase = true))
    }

    @Test
    fun testIntentParserPhoneActions() {
        // Flashlight
        val flashOn = IntentParser.parse("turn on flashlight")
        assertTrue(flashOn is PhoneAction.ToggleFlashlight && flashOn.enable)

        val flashOff = IntentParser.parse("turn off flashlight")
        assertTrue(flashOff is PhoneAction.ToggleFlashlight && !flashOff.enable)

        // Navigation
        val back = IntentParser.parse("go back")
        assertEquals(PhoneAction.NavigateBack, back)

        val home = IntentParser.parse("go home")
        assertEquals(PhoneAction.NavigateHome, home)

        val recents = IntentParser.parse("recent apps")
        assertEquals(PhoneAction.NavigateRecents, recents)

        // Screen Reading
        val readScreen = IntentParser.parse("read screen")
        assertEquals(PhoneAction.ReadScreen, readScreen)

        // Battery
        val battery = IntentParser.parse("check battery")
        assertEquals(PhoneAction.CheckBattery, battery)

        // Volume
        val volUp = IntentParser.parse("volume up")
        assertTrue(volUp is PhoneAction.AdjustVolume && volUp.delta == 1)

        // App Launch
        val openYt = IntentParser.parse("open youtube")
        assertTrue(openYt is PhoneAction.OpenApp && openYt.appName.equals("youtube", ignoreCase = true))

        // Call
        val callAction = IntentParser.parse("call Dad 9988776655")
        assertTrue(callAction is PhoneAction.InitiateCall)

        // SMS
        val smsAction = IntentParser.parse("send sms to 9876543210 Hello there")
        assertTrue(smsAction is PhoneAction.PrepareSms)

        // WhatsApp
        val waAction = IntentParser.parse("send whatsapp to Rahul See you tomorrow")
        assertTrue(waAction is PhoneAction.PrepareWhatsApp)

        // Website Forge
        val forgeAction = IntentParser.parse("create website for SaaS startup")
        assertTrue(forgeAction is PhoneAction.LaunchWebsiteForge)
    }

    @Test
    fun testFlavorConfiguration() {
        assertEquals(2, BuildFlavor.entries.size)
        assertTrue(FlavorConfig.requiresSensitiveActionConfirmation)
        assertTrue(FlavorConfig.requiresSocialMediaConfirmation)
    }
}
