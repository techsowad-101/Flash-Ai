package com.flash.assistant.core.memory

import android.content.Context
import com.flash.assistant.core.personality.Personality
import com.flash.assistant.core.voice.VoiceConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class MessageSender {
    USER,
    FLASH,
    SYSTEM
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val actionResult: String? = null,
    val isPhoneAction: Boolean = false
)

data class MemoryFact(
    val id: String = UUID.randomUUID().toString(),
    val category: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class UserSettings(
    val voiceName: String = VoiceConfig.DEFAULT_VOICE_NAME,
    val personality: Personality = Personality.FLASH,
    val speechRate: Float = 1.0f,
    val pitch: Float = 0.92f,
    val isDarkTheme: Boolean = true,
    val isReducedMotion: Boolean = false,
    val isDynamicColor: Boolean = false
)

class MemoryRepository(context: Context) {

    companion object {
        private const val PREFS = "flash_user_prefs"
        private const val KEY_VOICE = "pref_voice"
        private const val KEY_PERSONALITY = "pref_personality"
        private const val KEY_SPEECH_RATE = "pref_speech_rate"
        private const val KEY_PITCH = "pref_pitch"
        private const val KEY_DARK = "pref_dark"
        private const val KEY_REDUCED_MOTION = "pref_reduced_motion"
        private const val KEY_DYNAMIC_COLOR = "pref_dynamic_color"
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _messages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                sender = MessageSender.FLASH,
                text = "Flash online. Charon voice initialized. How can I assist with your phone, tasks, or code today?"
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _memories = MutableStateFlow<List<MemoryFact>>(
        listOf(
            MemoryFact(category = "Device", content = "Primary Android device with Flash AI hands-free control"),
            MemoryFact(category = "Voice", content = "Configured masculine voice: Charon"),
            MemoryFact(category = "Preference", content = "Pixel-inspired purple & cyan neon interface")
        )
    )
    val memories: StateFlow<List<MemoryFact>> = _memories.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private fun loadSettings(): UserSettings {
        return UserSettings(
            voiceName = prefs.getString(KEY_VOICE, VoiceConfig.DEFAULT_VOICE_NAME) ?: VoiceConfig.DEFAULT_VOICE_NAME,
            personality = Personality.fromId(prefs.getString(KEY_PERSONALITY, Personality.FLASH.id) ?: Personality.FLASH.id),
            speechRate = prefs.getFloat(KEY_SPEECH_RATE, 1.0f),
            pitch = prefs.getFloat(KEY_PITCH, 0.92f),
            isDarkTheme = prefs.getBoolean(KEY_DARK, true),
            isReducedMotion = prefs.getBoolean(KEY_REDUCED_MOTION, false),
            isDynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false)
        )
    }

    fun addMessage(message: ChatMessage) {
        _messages.value = _messages.value + message
    }

    fun clearMessages() {
        _messages.value = listOf(
            ChatMessage(
                sender = MessageSender.FLASH,
                text = "Chat history cleared. Flash ready."
            )
        )
    }

    fun addMemory(category: String, content: String) {
        _memories.value = _memories.value + MemoryFact(category = category, content = content)
    }

    fun removeMemory(id: String) {
        _memories.value = _memories.value.filterNot { it.id == id }
    }

    fun updateVoice(voiceName: String) {
        val validated = VoiceConfig.validateVoice(voiceName).getOrDefault(VoiceConfig.DEFAULT_VOICE_NAME)
        prefs.edit().putString(KEY_VOICE, validated).apply()
        _settings.value = _settings.value.copy(voiceName = validated)
    }

    fun updatePersonality(personality: Personality) {
        prefs.edit().putString(KEY_PERSONALITY, personality.id).apply()
        _settings.value = _settings.value.copy(personality = personality)
    }

    fun updateTheme(isDark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK, isDark).apply()
        _settings.value = _settings.value.copy(isDarkTheme = isDark)
    }

    fun updateReducedMotion(reduced: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCED_MOTION, reduced).apply()
        _settings.value = _settings.value.copy(isReducedMotion = reduced)
    }

    fun updateDynamicColor(dynamic: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, dynamic).apply()
        _settings.value = _settings.value.copy(isDynamicColor = dynamic)
    }

    fun updateSpeechParams(rate: Float, pitch: Float) {
        prefs.edit()
            .putFloat(KEY_SPEECH_RATE, rate)
            .putFloat(KEY_PITCH, pitch)
            .apply()
        _settings.value = _settings.value.copy(speechRate = rate, pitch = pitch)
    }
}
