package com.flash.assistant.core.license

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LicenseState(
    val isPro: Boolean,
    val licenseKey: String,
    val planName: String,
    val features: List<String>
)

class LicenseManager(context: Context) {

    companion object {
        private const val PREFS_NAME = "flash_license_prefs"
        private const val KEY_LICENSE = "active_license_key"

        private val VALID_PRO_KEYS = setOf(
            "FLASH-PRO-2026",
            "FLASH-AI-VIP",
            "FLASH-DEV-ACCESS",
            "FLASH-SPEED-CORE"
        )
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _licenseState = MutableStateFlow(loadInitialState())
    val licenseState: StateFlow<LicenseState> = _licenseState.asStateFlow()

    private fun loadInitialState(): LicenseState {
        val savedKey = prefs.getString(KEY_LICENSE, "") ?: ""
        return evaluateKey(savedKey)
    }

    fun activateKey(key: String): Result<LicenseState> {
        val trimmed = key.trim().uppercase()
        val newState = evaluateKey(trimmed)
        return if (newState.isPro) {
            prefs.edit().putString(KEY_LICENSE, trimmed).apply()
            _licenseState.value = newState
            Result.success(newState)
        } else {
            Result.failure(IllegalArgumentException("Invalid access key. Please verify key format (e.g., FLASH-PRO-2026)."))
        }
    }

    fun deactivate() {
        prefs.edit().remove(KEY_LICENSE).apply()
        _licenseState.value = evaluateKey("")
    }

    fun evaluateKey(key: String): LicenseState {
        val isPro = VALID_PRO_KEYS.contains(key) || (key.startsWith("FLASH-") && key.length >= 12)
        return if (isPro) {
            LicenseState(
                isPro = true,
                licenseKey = key,
                planName = "Flash AI Pro",
                features = listOf(
                    "Full-Duplex Gemini Live Voice (Charon)",
                    "Deep Accessibility Phone Automations",
                    "Advanced Website Forge 3D Reactor",
                    "All 10 Specialized Personalities",
                    "Unlimited Memory & Local Device Control"
                )
            )
        } else {
            LicenseState(
                isPro = false,
                licenseKey = "",
                planName = "Flash Standard",
                features = listOf(
                    "Standard Voice Interaction",
                    "Basic Phone Control & Intents",
                    "Website Forge Preview",
                    "Core Personalities"
                )
            )
        }
    }
}
