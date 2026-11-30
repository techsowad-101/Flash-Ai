package com.flash.assistant.core.voice

/**
 * Voice settings and metadata for Flash AI.
 * The primary voice is Charon, a confident, mature masculine voice.
 */
data class VoiceOption(
    val id: String,
    val name: String,
    val gender: String,
    val description: String,
    val isDefault: Boolean = false
)

object VoiceConfig {
    const val DEFAULT_VOICE_NAME = "Charon"

    val AVAILABLE_VOICES = listOf(
        VoiceOption(
            id = "Charon",
            name = "Charon",
            gender = "Male",
            description = "Natural, confident, mature masculine voice (Default for Flash)",
            isDefault = true
        ),
        VoiceOption(
            id = "Fenrir",
            name = "Fenrir",
            gender = "Male",
            description = "Deep, resonant, commanding masculine voice"
        ),
        VoiceOption(
            id = "Puck",
            name = "Puck",
            gender = "Male",
            description = "Energetic, bright, youthful masculine voice"
        ),
        VoiceOption(
            id = "Aoede",
            name = "Aoede",
            gender = "Female",
            description = "Melodic, calm, expressive voice"
        ),
        VoiceOption(
            id = "Kore",
            name = "Kore",
            gender = "Female",
            description = "Gentle, soothing, warm voice"
        )
    )

    fun isVoiceAvailable(voiceName: String): Boolean {
        return AVAILABLE_VOICES.any { it.id.equals(voiceName, ignoreCase = true) }
    }

    /**
     * Strict voice validation: throws or returns error message if unavailable.
     * Never silently switch voice.
     */
    fun validateVoice(voiceName: String): Result<String> {
        val found = AVAILABLE_VOICES.find { it.id.equals(voiceName, ignoreCase = true) }
        return if (found != null) {
            Result.success(found.id)
        } else {
            Result.failure(
                IllegalArgumentException("Voice '$voiceName' is unavailable. Flash requires a configured valid voice (Default: $DEFAULT_VOICE_NAME).")
            )
        }
    }
}
