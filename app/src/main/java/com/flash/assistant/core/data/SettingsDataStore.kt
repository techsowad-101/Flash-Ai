package com.flash.assistant.core.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.flash.assistant.core.personality.Personality
import com.flash.assistant.core.voice.VoiceConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "flash_settings")

enum class AppLanguage(val code: String, val displayName: String, val speechLocale: String) {
    AUTO("auto", "Auto (English & বাংলা)", "en-IN"),
    ENGLISH("en", "English", "en-US"),
    BENGALI("bn", "বাংলা (Bengali)", "bn-BD");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return entries.find { it.code.equals(code, ignoreCase = true) } ?: AUTO
        }
    }
}

enum class ResponseStyle(val id: String, val label: String, val instruction: String) {
    CONCISE("concise", "Concise", "Keep answers brief, sharp, and to the point."),
    BALANCED("balanced", "Balanced", "Provide clear, helpful answers with balanced detail."),
    DETAILED("detailed", "Detailed", "Provide thorough explanations, examples, and step-by-step reasoning.");

    companion object {
        fun fromId(id: String?): ResponseStyle {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: BALANCED
        }
    }
}

/**
 * Task-based intelligence routing using supported Firebase AI Logic Gemini models.
 */
enum class ChatTaskMode(
    val id: String,
    val label: String,
    val description: String,
    val modelName: String
) {
    BALANCED(
        id = "balanced",
        label = "Smart",
        description = "General & interactive reasoning",
        modelName = "gemini-3.8-flash"
    ),
    FAST(
        id = "fast",
        label = "Fast",
        description = "Ultra-low latency quick answers",
        modelName = "gemini-3.1-flash-lite"
    ),
    DEEP_REASONING(
        id = "reasoning",
        label = "Deep Think",
        description = "Multi-step reasoning & complex tasks",
        modelName = "gemini-3.8-flash"
    );

    companion object {
        fun fromId(id: String?): ChatTaskMode {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: BALANCED
        }
    }
}

@Immutable
data class UserSettings(
    // 1. Account & Profile
    val userName: String = "",
    val userBio: String = "",
    // 2. Personalization
    val personality: Personality = Personality.FLASH,
    val responseStyle: ResponseStyle = ResponseStyle.BALANCED,
    val customInstructions: String = "",
    val chatTaskMode: ChatTaskMode = ChatTaskMode.BALANCED,
    // 3. Memory Management
    val memoryEnabled: Boolean = true,
    val autoExtractMemory: Boolean = true,
    // 4. Voice Settings
    val voiceName: String = VoiceConfig.DEFAULT_VOICE_NAME,
    val speechRate: Float = 1.0f,
    val pitch: Float = 0.90f,
    val autoSpeakChatReplies: Boolean = false,
    val continuousListening: Boolean = true,
    val enableGeminiLiveVoice: Boolean = true,
    // 5. Language Settings
    val appLanguage: AppLanguage = AppLanguage.AUTO,
    val speechLocale: String = "en-US",
    // 6. Appearance
    val isDarkTheme: Boolean = true,
    val isReducedMotion: Boolean = false,
    val isDynamicColor: Boolean = false,
    // 7. Notifications & Haptics
    val voiceStatusNotification: Boolean = false,
    val actionAlerts: Boolean = true,
    val hapticFeedback: Boolean = true,
    // 8. Privacy & Permissions
    val saveChatHistory: Boolean = true,
    val confirmSensitiveActions: Boolean = true,
    // 9. Connected Tools
    val toolAppLauncher: Boolean = true,
    val toolAccessibilityNav: Boolean = true,
    val toolHardwareControls: Boolean = true,
    val toolCommunications: Boolean = true,
    // 10. Conversation & Search Settings
    val autoGenerateTitles: Boolean = true,
    val contextWindowSize: Int = 16,
    val streamResponses: Boolean = true,
    val enableWebSearchGrounding: Boolean = true
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_BIO = stringPreferencesKey("user_bio")
        val PERSONALITY = stringPreferencesKey("personality")
        val RESPONSE_STYLE = stringPreferencesKey("response_style")
        val CUSTOM_INSTRUCTIONS = stringPreferencesKey("custom_instructions")
        val CHAT_TASK_MODE = stringPreferencesKey("chat_task_mode")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val AUTO_EXTRACT_MEMORY = booleanPreferencesKey("auto_extract_memory")
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val PITCH = floatPreferencesKey("pitch")
        val AUTO_SPEAK_CHAT = booleanPreferencesKey("auto_speak_chat")
        val CONTINUOUS_LISTENING = booleanPreferencesKey("continuous_listening")
        val ENABLE_GEMINI_LIVE_VOICE = booleanPreferencesKey("enable_gemini_live_voice")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SPEECH_LOCALE = stringPreferencesKey("speech_locale")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val VOICE_NOTIFICATION = booleanPreferencesKey("voice_notification")
        val ACTION_ALERTS = booleanPreferencesKey("action_alerts")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val SAVE_CHAT_HISTORY = booleanPreferencesKey("save_chat_history")
        val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive")
        val TOOL_APPS = booleanPreferencesKey("tool_apps")
        val TOOL_ACCESSIBILITY = booleanPreferencesKey("tool_accessibility")
        val TOOL_HARDWARE = booleanPreferencesKey("tool_hardware")
        val TOOL_COMMS = booleanPreferencesKey("tool_comms")
        val AUTO_TITLES = booleanPreferencesKey("auto_titles")
        val CONTEXT_WINDOW = intPreferencesKey("context_window")
        val STREAM_RESPONSES = booleanPreferencesKey("stream_responses")
        val ENABLE_WEB_SEARCH = booleanPreferencesKey("enable_web_search")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            userName = prefs[Keys.USER_NAME] ?: "",
            userBio = prefs[Keys.USER_BIO] ?: "",
            personality = Personality.fromId(prefs[Keys.PERSONALITY] ?: Personality.FLASH.id),
            responseStyle = ResponseStyle.fromId(prefs[Keys.RESPONSE_STYLE]),
            customInstructions = prefs[Keys.CUSTOM_INSTRUCTIONS] ?: "",
            chatTaskMode = ChatTaskMode.fromId(prefs[Keys.CHAT_TASK_MODE]),
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            autoExtractMemory = prefs[Keys.AUTO_EXTRACT_MEMORY] ?: true,
            voiceName = VoiceConfig.validateVoice(prefs[Keys.VOICE_NAME] ?: VoiceConfig.DEFAULT_VOICE_NAME)
                .getOrDefault(VoiceConfig.DEFAULT_VOICE_NAME),
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            pitch = prefs[Keys.PITCH] ?: 0.90f,
            autoSpeakChatReplies = prefs[Keys.AUTO_SPEAK_CHAT] ?: false,
            continuousListening = prefs[Keys.CONTINUOUS_LISTENING] ?: true,
            enableGeminiLiveVoice = prefs[Keys.ENABLE_GEMINI_LIVE_VOICE] ?: true,
            appLanguage = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]),
            speechLocale = prefs[Keys.SPEECH_LOCALE] ?: "en-US",
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            isReducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            isDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            voiceStatusNotification = prefs[Keys.VOICE_NOTIFICATION] ?: false,
            actionAlerts = prefs[Keys.ACTION_ALERTS] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            saveChatHistory = prefs[Keys.SAVE_CHAT_HISTORY] ?: true,
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE] ?: true,
            toolAppLauncher = prefs[Keys.TOOL_APPS] ?: true,
            toolAccessibilityNav = prefs[Keys.TOOL_ACCESSIBILITY] ?: true,
            toolHardwareControls = prefs[Keys.TOOL_HARDWARE] ?: true,
            toolCommunications = prefs[Keys.TOOL_COMMS] ?: true,
            autoGenerateTitles = prefs[Keys.AUTO_TITLES] ?: true,
            contextWindowSize = prefs[Keys.CONTEXT_WINDOW] ?: 16,
            streamResponses = prefs[Keys.STREAM_RESPONSES] ?: true,
            enableWebSearchGrounding = prefs[Keys.ENABLE_WEB_SEARCH] ?: true
        )
    }

    suspend fun updateProfile(name: String, bio: String) {
        context.dataStore.edit {
            it[Keys.USER_NAME] = name.trim()
            it[Keys.USER_BIO] = bio.trim()
        }
    }

    suspend fun updatePersonality(personality: Personality) {
        context.dataStore.edit { it[Keys.PERSONALITY] = personality.id }
    }

    suspend fun updateResponseStyle(style: ResponseStyle) {
        context.dataStore.edit { it[Keys.RESPONSE_STYLE] = style.id }
    }

    suspend fun updateCustomInstructions(instructions: String) {
        context.dataStore.edit { it[Keys.CUSTOM_INSTRUCTIONS] = instructions }
    }

    suspend fun updateChatTaskMode(mode: ChatTaskMode) {
        context.dataStore.edit { it[Keys.CHAT_TASK_MODE] = mode.id }
    }

    suspend fun updateMemorySettings(enabled: Boolean, autoExtract: Boolean) {
        context.dataStore.edit {
            it[Keys.MEMORY_ENABLED] = enabled
            it[Keys.AUTO_EXTRACT_MEMORY] = autoExtract
        }
    }

    suspend fun updateVoice(voiceName: String): Result<String> {
        val validation = VoiceConfig.validateVoice(voiceName)
        if (validation.isFailure) return validation
        val valid = validation.getOrThrow()
        context.dataStore.edit { it[Keys.VOICE_NAME] = valid }
        return Result.success(valid)
    }

    suspend fun updateSpeechParams(rate: Float, pitch: Float) {
        context.dataStore.edit {
            it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f)
            it[Keys.PITCH] = pitch.coerceIn(0.6f, 1.3f)
        }
    }

    suspend fun updateVoiceBehavior(
        autoSpeakChat: Boolean,
        continuous: Boolean,
        geminiLiveVoice: Boolean = true
    ) {
        context.dataStore.edit {
            it[Keys.AUTO_SPEAK_CHAT] = autoSpeakChat
            it[Keys.CONTINUOUS_LISTENING] = continuous
            it[Keys.ENABLE_GEMINI_LIVE_VOICE] = geminiLiveVoice
        }
    }

    suspend fun updateLanguage(language: AppLanguage, speechLocale: String = language.speechLocale) {
        context.dataStore.edit {
            it[Keys.APP_LANGUAGE] = language.code
            it[Keys.SPEECH_LOCALE] = speechLocale
        }
    }

    suspend fun updateAppearance(isDark: Boolean, isReducedMotion: Boolean, isDynamic: Boolean) {
        context.dataStore.edit {
            it[Keys.DARK_THEME] = isDark
            it[Keys.REDUCED_MOTION] = isReducedMotion
            it[Keys.DYNAMIC_COLOR] = isDynamic
        }
    }

    suspend fun updateNotifications(voiceNotif: Boolean, actionAlerts: Boolean, haptics: Boolean) {
        context.dataStore.edit {
            it[Keys.VOICE_NOTIFICATION] = voiceNotif
            it[Keys.ACTION_ALERTS] = actionAlerts
            it[Keys.HAPTIC_FEEDBACK] = haptics
        }
    }

    suspend fun updatePrivacy(saveHistory: Boolean, confirmSensitive: Boolean) {
        context.dataStore.edit {
            it[Keys.SAVE_CHAT_HISTORY] = saveHistory
            it[Keys.CONFIRM_SENSITIVE] = confirmSensitive
        }
    }

    suspend fun updateConnectedTools(
        apps: Boolean,
        accessibility: Boolean,
        hardware: Boolean,
        comms: Boolean
    ) {
        context.dataStore.edit {
            it[Keys.TOOL_APPS] = apps
            it[Keys.TOOL_ACCESSIBILITY] = accessibility
            it[Keys.TOOL_HARDWARE] = hardware
            it[Keys.TOOL_COMMS] = comms
        }
    }

    suspend fun updateConversationPrefs(
        autoTitles: Boolean,
        contextWindow: Int,
        stream: Boolean,
        webSearchGrounding: Boolean = true
    ) {
        context.dataStore.edit {
            it[Keys.AUTO_TITLES] = autoTitles
            it[Keys.CONTEXT_WINDOW] = contextWindow.coerceIn(4, 40)
            it[Keys.STREAM_RESPONSES] = stream
            it[Keys.ENABLE_WEB_SEARCH] = webSearchGrounding
        }
    }

    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }
}
