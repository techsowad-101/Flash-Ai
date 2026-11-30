package com.flash.assistant

import com.flash.assistant.core.ai.GeminiBrain
import com.flash.assistant.core.ai.IntentParser
import com.flash.assistant.core.attachments.AttachmentHelper
import com.flash.assistant.core.brand.AssistantBrand
import com.flash.assistant.core.data.AppLanguage
import com.flash.assistant.core.data.ChatTaskMode
import com.flash.assistant.core.data.ResponseStyle
import com.flash.assistant.core.data.UserSettings
import com.flash.assistant.core.firebase.FirebaseInitStatus
import com.flash.assistant.core.flavor.BuildFlavor
import com.flash.assistant.core.flavor.FlavorConfig
import com.flash.assistant.core.memory.ConversationFolders
import com.flash.assistant.core.personality.Personality
import com.flash.assistant.core.phone.PhoneAction
import com.flash.assistant.core.voice.GeminiLiveClient
import com.flash.assistant.core.voice.VoiceConfig
import com.flash.assistant.ui.components.MarkdownBlock
import com.flash.assistant.ui.components.parseMarkdownBlocks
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

        val gfMode = Personality.GF_MODE
        assertEquals("Supportive Companion", gfMode.displayName)
        assertTrue(gfMode.systemPrompt.contains("non-romantic", ignoreCase = true))
        assertTrue(gfMode.systemPrompt.contains("supportive", ignoreCase = true))

        assertEquals(Personality.FLASH, Personality.DEFAULT)
        assertTrue(Personality.FLASH.systemPrompt.contains("Charon", ignoreCase = true))
    }

    @Test
    fun testIntentParserEnglishAndBengaliPhoneActions() {
        val flashOn = IntentParser.parse("turn on flashlight")
        assertTrue(flashOn is PhoneAction.ToggleFlashlight && flashOn.enable)

        val flashOnBn = IntentParser.parse("ফ্ল্যাশলাইট অন করো")
        assertTrue(flashOnBn is PhoneAction.ToggleFlashlight && flashOnBn.enable)

        val flashOff = IntentParser.parse("turn off flashlight")
        assertTrue(flashOff is PhoneAction.ToggleFlashlight && !flashOff.enable)

        assertEquals(PhoneAction.NavigateBack, IntentParser.parse("go back"))
        assertEquals(PhoneAction.NavigateHome, IntentParser.parse("go home"))
        assertEquals(PhoneAction.NavigateRecents, IntentParser.parse("recent apps"))

        assertEquals(PhoneAction.ReadScreen, IntentParser.parse("read screen"))
        assertEquals(PhoneAction.ReadScreen, IntentParser.parse("স্ক্রিন পড়ো"))

        assertEquals(PhoneAction.CheckBattery, IntentParser.parse("check battery"))
        assertEquals(PhoneAction.CheckBattery, IntentParser.parse("ব্যাটারি কত"))

        val volUp = IntentParser.parse("volume up")
        assertTrue(volUp is PhoneAction.AdjustVolume && volUp.delta == 1)

        val openYt = IntentParser.parse("open youtube")
        assertTrue(openYt is PhoneAction.OpenApp && openYt.appName.equals("youtube", ignoreCase = true))

        val searchApp = IntentParser.parse("search apps camera")
        assertTrue(searchApp is PhoneAction.SearchApps && searchApp.query.equals("camera", ignoreCase = true))

        val searchContacts = IntentParser.parse("find contact Rahim")
        assertTrue(searchContacts is PhoneAction.SearchContacts && searchContacts.query.equals("Rahim", ignoreCase = true))

        assertTrue(IntentParser.parse("call Dad 9988776655") is PhoneAction.InitiateCall)
        assertTrue(IntentParser.parse("send sms to 9876543210 Hello there") is PhoneAction.PrepareSms)
        assertTrue(IntentParser.parse("send whatsapp to Rahul See you tomorrow") is PhoneAction.PrepareWhatsApp)
    }

    @Test
    fun testGeminiToolTagParsing() {
        val flashTag = IntentParser.parseToolTag("FLASHLIGHT_ON")
        assertTrue(flashTag is PhoneAction.ToggleFlashlight && flashTag.enable)

        val openTag = IntentParser.parseToolTag("OPEN_APP|Settings")
        assertTrue(openTag is PhoneAction.OpenApp && openTag.appName == "Settings")

        val searchTag = IntentParser.parseToolTag("SEARCH_CONTACTS|Amma")
        assertTrue(searchTag is PhoneAction.SearchContacts && searchTag.query == "Amma")
    }

    @Test
    fun testLanguageAndResponseStyleEnums() {
        assertEquals(3, AppLanguage.entries.size)
        assertEquals("bn-BD", AppLanguage.BENGALI.speechLocale)
        assertEquals("en-US", AppLanguage.ENGLISH.speechLocale)
        assertEquals("auto", AppLanguage.AUTO.code)
        assertEquals(3, ResponseStyle.entries.size)
    }

    @Test
    fun testTaskRoutingAndSearchGroundingTriggers() {
        assertEquals("gemini-3.8-flash", ChatTaskMode.BALANCED.modelName)
        assertEquals("gemini-3.1-flash-lite", ChatTaskMode.FAST.modelName)
        assertEquals("gemini-3.8-flash", ChatTaskMode.DEEP_REASONING.modelName)
        assertEquals("gemini-3.1-flash-live-preview", GeminiBrain.LIVE_API_MODEL)

        val brain = GeminiBrain()
        val settings = UserSettings(enableWebSearchGrounding = true)
        assertTrue(brain.shouldUseWebSearch("What is the latest news today?", forceSearch = false, settings = settings))
        assertTrue(brain.shouldUseWebSearch("ঢাকার আজকের আবহাওয়া কেমন?", forceSearch = false, settings = settings))
        assertFalse(brain.shouldUseWebSearch("Write a Kotlin reverse list function", forceSearch = false, settings = settings))
        assertTrue(brain.shouldUseWebSearch("Write a Kotlin reverse list function", forceSearch = true, settings = settings))
    }

    @Test
    fun testFlavorConfiguration() {
        assertEquals(2, BuildFlavor.entries.size)
        assertTrue(FlavorConfig.requiresSensitiveActionConfirmation)
        assertTrue(FlavorConfig.requiresSocialMediaConfirmation)
    }

    @Test
    fun testMarkdownTableListAndQuoteParsing() {
        val sample = """
            # Comparison
            > Useful summary note
            1. First step
            2. Second step

            | Model | Speed | Notes |
            | :--- | :---: | ---: |
            | Flash | Fast | Great |
            | Lite | Ultra | Quick |

            ```kotlin
            val x = 1
            ```
        """.trimIndent()

        val blocks = parseMarkdownBlocks(sample)
        assertTrue(blocks.any { it is MarkdownBlock.Heading && it.level == 1 && it.text == "Comparison" })
        assertTrue(blocks.any { it is MarkdownBlock.Quote && it.text == "Useful summary note" })
        assertTrue(blocks.any { it is MarkdownBlock.NumberedItem && it.number == "1" && it.text == "First step" })

        val table = blocks.filterIsInstance<MarkdownBlock.TableBlock>().firstOrNull()
        assertNotNull(table)
        assertEquals(listOf("Model", "Speed", "Notes"), table?.headers)
        assertEquals(2, table?.rows?.size)
        assertEquals(listOf("Flash", "Fast", "Great"), table?.rows?.first())

        val code = blocks.filterIsInstance<MarkdownBlock.CodeBlock>().firstOrNull()
        assertNotNull(code)
        assertEquals("kotlin", code?.language)
        assertEquals("val x = 1", code?.code)
    }

    @Test
    fun testAttachmentHelperSupportAndFormatting() {
        assertTrue(AttachmentHelper.isSupportedDocument("application/pdf", "notes.pdf"))
        assertTrue(AttachmentHelper.isSupportedDocument("text/plain", "readme.txt"))
        assertTrue(AttachmentHelper.isSupportedDocument("application/octet-stream", "MainActivity.kt"))
        assertFalse(AttachmentHelper.isSupportedDocument("application/zip", "archive.zip"))

        assertEquals("application/pdf", AttachmentHelper.inferMimeType("report.pdf"))
        assertEquals("image/jpeg", AttachmentHelper.inferMimeType("photo.jpg"))
        assertEquals("512 B", AttachmentHelper.formatFileSize(512))
        assertEquals("2.0 KB", AttachmentHelper.formatFileSize(2048))
        assertEquals(18L * 1024L * 1024L, AttachmentHelper.MAX_ATTACHMENT_BYTES)
    }

    @Test
    fun testFirebaseInitStatusAndLiveErrorMapping() {
        assertFalse(FirebaseInitStatus().isReadyForAi)
        assertFalse(FirebaseInitStatus(isFirebaseInitialized = true, isAppCheckConfigured = false).isReadyForAi)
        assertTrue(FirebaseInitStatus(isFirebaseInitialized = true, isAppCheckConfigured = true).isReadyForAi)
        assertFalse(
            FirebaseInitStatus(
                isFirebaseInitialized = true,
                isAppCheckConfigured = true,
                errorMessage = "Init error"
            ).isReadyForAi
        )

        val fbMsg = GeminiLiveClient.mapLiveErrorMessage(
            IllegalStateException("Default FirebaseApp is not initialized in this process com.flash.assistant")
        )
        assertTrue(fbMsg.contains("Retry", ignoreCase = true))
        assertTrue(fbMsg.contains("Firebase", ignoreCase = true))

        val appCheckMsg = GeminiLiveClient.mapLiveErrorMessage(IllegalStateException("HTTP 403 App Check token rejected"))
        assertTrue(appCheckMsg.contains("App Check", ignoreCase = true))

        val netMsg = GeminiLiveClient.mapLiveErrorMessage(IllegalStateException("Unable to resolve host"))
        assertTrue(netMsg.contains("Network", ignoreCase = true))

        assertTrue(ConversationFolders.PRESET_FOLDERS.contains("Work"))
        assertTrue(ConversationFolders.PRESET_FOLDERS.contains("Coding"))
    }
}
