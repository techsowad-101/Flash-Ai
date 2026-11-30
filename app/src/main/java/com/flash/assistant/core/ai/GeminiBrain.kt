package com.flash.assistant.core.ai

import android.util.Log
import com.flash.assistant.core.data.AppLanguage
import com.flash.assistant.core.data.ChatTaskMode
import com.flash.assistant.core.data.UserSettings
import com.flash.assistant.core.memory.ChatMessage
import com.flash.assistant.core.memory.GroundingSource
import com.flash.assistant.core.memory.MemoryFact
import com.flash.assistant.core.memory.MessageSender
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

data class DiagnosticsResult(
    val success: Boolean,
    val latencyMs: Long,
    val message: String
)

data class StreamChunkResult(
    val text: String,
    val groundingSources: List<GroundingSource> = emptyList(),
    val searchEntryPointHtml: String? = null
)

/**
 * Gemini AI Brain backed by Firebase AI Logic (`Firebase.ai`).
 * - Supports task-based routing (`gemini-3.8-flash` for general/deep reasoning, `gemini-3.1-flash-lite` for fast tasks).
 * - Integrates Grounding with Google Search (`Tool.googleSearch()`) for up-to-date answers and verifiable citations.
 * - Maintains multi-turn conversation history, Bengali/Banglish/English fluency, memory, and device control.
 */
class GeminiBrain {

    companion object {
        private const val TAG = "GeminiBrain"
        const val GENERAL_MODEL = "gemini-3.8-flash"
        const val FAST_MODEL = "gemini-3.1-flash-lite"
        const val LIVE_API_MODEL = "gemini-3.1-flash-live-preview"
        private const val TIMEOUT_MS = 60_000L

        private val SEARCH_TRIGGER_PATTERNS = listOf(
            "latest", "news", "today", "yesterday", "tomorrow", "weather", "forecast",
            "score", "match", "price", "stock", "crypto", "bitcoin", "who won", "winner",
            "current", "trending", "release date", "update", "2025", "2026", "2027",
            "search", "google", "live", "schedule", "standings", "election",
            "আজকের", "খবর", "আবহাওয়া", "দাম", "সর্বশেষ", "খেলা", "স্কোর", "সার্চ"
        )
    }

    private val fastModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FAST_MODEL,
            generationConfig = generationConfig {
                temperature = 0.4f
                maxOutputTokens = 160
            }
        )
    }

    fun shouldUseWebSearch(
        prompt: String,
        forceSearch: Boolean,
        settings: UserSettings
    ): Boolean {
        if (forceSearch) return true
        if (!settings.enableWebSearchGrounding) return false
        val lower = prompt.lowercase()
        return SEARCH_TRIGGER_PATTERNS.any { lower.contains(it) }
    }

    fun buildSystemPrompt(
        settings: UserSettings,
        memories: List<MemoryFact>,
        includePhoneToolTags: Boolean = true
    ): String {
        val sb = StringBuilder()
        sb.appendLine(settings.personality.systemPrompt)
        sb.appendLine()
        sb.appendLine("Response Style: ${settings.responseStyle.instruction}")

        when (settings.appLanguage) {
            AppLanguage.BENGALI -> sb.appendLine("Language Rule: Always respond in natural, fluent Bengali (বাংলা script), unless code snippets or technical terms require English.")
            AppLanguage.ENGLISH -> sb.appendLine("Language Rule: Respond in clear, natural English.")
            AppLanguage.AUTO -> sb.appendLine("Language Rule: Understand English, Bengali (বাংলা), and Banglish (Bengali written in Latin script). Always reply in the same language the user used (use proper বাংলা script when the user writes or speaks in Bengali).")
        }

        if (settings.userName.isNotBlank() || settings.userBio.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("User Profile:")
            if (settings.userName.isNotBlank()) sb.appendLine("- Name: ${settings.userName}")
            if (settings.userBio.isNotBlank()) sb.appendLine("- Context: ${settings.userBio}")
        }

        if (settings.customInstructions.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("User Custom Instructions: ${settings.customInstructions}")
        }

        if (settings.memoryEnabled && memories.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Remembered Facts about the User (use naturally when relevant):")
            memories.take(20).forEach { fact ->
                sb.appendLine("- [${fact.category}] ${fact.content}")
            }
        }

        if (includePhoneToolTags) {
            sb.appendLine()
            sb.appendLine("""
                Android Device Control Capability:
                If the user asks to perform an Android device action (in English, Bengali, or Banglish), include EXACTLY ONE tool tag on its own line in this format:
                [[PHONE_ACTION:TYPE|arg1|arg2]]
                Supported TYPE values:
                - OPEN_APP|<appName>
                - SEARCH_APPS|<query>
                - SEARCH_CONTACTS|<query>
                - NAV_BACK
                - NAV_HOME
                - NAV_RECENTS
                - READ_SCREEN
                - TAP|<elementText>
                - TYPE|<textToType>
                - SCROLL|<up or down>
                - FLASHLIGHT_ON
                - FLASHLIGHT_OFF
                - VOLUME_PCT|<0-100>
                - VOLUME_UP
                - VOLUME_DOWN
                - BRIGHTNESS|<0-100>
                - BATTERY
                - SETTINGS|<wifi|bluetooth|location|sound|display|accessibility|all>
                - CALL|<contactNameOrNumber>
                - SMS|<contactNameOrNumber>|<messageBody>
                - WHATSAPP|<contactNameOrNumber>|<messageBody>
                Only emit a [[PHONE_ACTION:...]] tag when the user clearly requests an Android phone action. For normal questions, coding, math, web lookups, or conversation, answer normally with clean Markdown formatting.
            """.trimIndent())
        }

        return sb.toString()
    }

    private fun buildHistory(messages: List<ChatMessage>, limit: Int): List<Content> {
        return messages
            .filter { !it.isError && it.text.isNotBlank() && it.sender != MessageSender.SYSTEM }
            .takeLast(limit)
            .map { msg ->
                val role = if (msg.sender == MessageSender.USER) "user" else "model"
                content(role) { text(msg.text) }
            }
    }

    /**
     * Streams response chunks + Google Search Grounding metadata from Gemini using multi-turn conversation history.
     */
    fun streamResponse(
        userPrompt: String,
        historyMessages: List<ChatMessage>,
        settings: UserSettings,
        memories: List<MemoryFact>,
        forceWebSearch: Boolean = false
    ): Flow<StreamChunkResult> = flow {
        val useWebSearch = shouldUseWebSearch(userPrompt, forceWebSearch, settings)

        val selectedModel = when {
            useWebSearch -> GENERAL_MODEL
            else -> settings.chatTaskMode.modelName
        }

        val genConfig = generationConfig {
            temperature = if (settings.chatTaskMode == ChatTaskMode.DEEP_REASONING) 0.5f else 0.7f
            if (settings.chatTaskMode == ChatTaskMode.DEEP_REASONING && selectedModel == GENERAL_MODEL) {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        }

        val toolsList: List<Tool>? = if (useWebSearch) listOf(Tool.googleSearch()) else null

        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = selectedModel,
            generationConfig = genConfig,
            tools = toolsList,
            systemInstruction = content {
                text(buildSystemPrompt(settings, memories, includePhoneToolTags = !useWebSearch))
            }
        )

        val history = buildHistory(historyMessages, settings.contextWindowSize)
        val chat = model.startChat(history = history)

        val accumulated = StringBuilder()
        val collectedSources = LinkedHashMap<String, GroundingSource>()
        var searchEntryPointHtml: String? = null

        try {
            withTimeout(TIMEOUT_MS) {
                if (settings.streamResponses) {
                    chat.sendMessageStream(userPrompt).collect { chunk ->
                        val delta = chunk.text.orEmpty()
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                        }
                        val gm = chunk.candidates.firstOrNull()?.groundingMetadata
                        if (gm != null) {
                            gm.searchEntryPoint?.renderedContent?.takeIf { it.isNotBlank() }?.let {
                                searchEntryPointHtml = it
                            }
                            gm.groundingChunks.forEach { gc ->
                                gc.web?.let { web ->
                                    val uri = web.uri.orEmpty()
                                    if (uri.isNotBlank()) {
                                        val title = web.title?.takeIf { it.isNotBlank() }
                                            ?: web.domain?.takeIf { it.isNotBlank() }
                                            ?: uri
                                        collectedSources[uri] = GroundingSource(
                                            title = title,
                                            uri = uri,
                                            domain = web.domain.orEmpty()
                                        )
                                    }
                                }
                            }
                        }
                        if (accumulated.isNotEmpty() || collectedSources.isNotEmpty()) {
                            emit(
                                StreamChunkResult(
                                    text = accumulated.toString(),
                                    groundingSources = collectedSources.values.toList(),
                                    searchEntryPointHtml = searchEntryPointHtml
                                )
                            )
                        }
                    }
                } else {
                    val response = chat.sendMessage(userPrompt)
                    val fullText = response.text.orEmpty()
                    if (fullText.isNotEmpty()) {
                        accumulated.append(fullText)
                    }
                    val gm = response.candidates.firstOrNull()?.groundingMetadata
                    if (gm != null) {
                        searchEntryPointHtml = gm.searchEntryPoint?.renderedContent?.takeIf { it.isNotBlank() }
                        gm.groundingChunks.forEach { gc ->
                            gc.web?.let { web ->
                                val uri = web.uri.orEmpty()
                                if (uri.isNotBlank()) {
                                    val title = web.title?.takeIf { it.isNotBlank() }
                                        ?: web.domain?.takeIf { it.isNotBlank() }
                                        ?: uri
                                    collectedSources[uri] = GroundingSource(
                                        title = title,
                                        uri = uri,
                                        domain = web.domain.orEmpty()
                                    )
                                }
                            }
                        }
                    }
                    if (accumulated.isNotEmpty()) {
                        emit(
                            StreamChunkResult(
                                text = accumulated.toString(),
                                groundingSources = collectedSources.values.toList(),
                                searchEntryPointHtml = searchEntryPointHtml
                            )
                        )
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("AI returned an empty response. Please try again.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini generation timed out", e)
            throw IllegalStateException("Request timed out after 60 seconds. Check your connection and try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini inference failed", e)
            throw e
        }
    }

    /**
     * Transcribes and understands raw audio bytes via Gemini multimodal audio input
     * (used as fallback when SpeechRecognizer is unavailable on device/emulator).
     */
    suspend fun transcribeAudioBytes(
        wavBytes: ByteArray,
        language: AppLanguage
    ): String {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(modelName = GENERAL_MODEL)
        val langHint = when (language) {
            AppLanguage.BENGALI -> "The user is speaking in Bengali (বাংলা). Transcribe accurately in Bengali script."
            AppLanguage.ENGLISH -> "The user is speaking in English. Transcribe accurately."
            AppLanguage.AUTO -> "The user may be speaking in English, Bengali (বাংলা), or Banglish. Transcribe accurately in the spoken language."
        }
        return try {
            withTimeout(TIMEOUT_MS) {
                val response = model.generateContent(
                    content {
                        inlineData(wavBytes, "audio/wav")
                        text("Transcribe only the exact spoken words from this audio clip. $langHint Output ONLY the transcription text, nothing else. If silence or unintelligible, return EMPTY.")
                    }
                )
                val text = response.text?.trim().orEmpty()
                if (text.equals("EMPTY", ignoreCase = true)) "" else text
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Audio transcription failed", e)
            throw e
        }
    }

    /**
     * Generates a short 2-5 word title for a conversation using fast flash-lite model.
     */
    suspend fun generateTitle(firstUserMessage: String, firstResponse: String): String? {
        return try {
            withTimeout(15_000L) {
                val resp = fastModel.generateContent(
                    "Generate a short 2 to 5 word title (no quotes, no markdown) summarizing this user request: \"$firstUserMessage\""
                )
                resp.text?.trim()?.replace("\"", "")?.take(42)?.takeIf { it.isNotBlank() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Title generation skipped: ${e.message}")
            null
        }
    }

    /**
     * Extracts a concise personal memory fact using fast flash-lite model.
     */
    suspend fun extractMemoryCandidate(userMessage: String): Pair<String, String>? {
        if (userMessage.length < 12) return null
        return try {
            withTimeout(15_000L) {
                val resp = fastModel.generateContent(
                    """
                    Did the user state a lasting personal fact, preference, name, goal, or identity detail worth remembering across conversations?
                    User message: "$userMessage"
                    If YES, reply ONLY as: Category|Concise fact in one short sentence
                    If NO (e.g., it's a question, command, or temporary topic), reply ONLY: NONE
                    """.trimIndent()
                )
                val out = resp.text?.trim().orEmpty()
                if (out.equals("NONE", ignoreCase = true) || !out.contains("|")) {
                    null
                } else {
                    val idx = out.indexOf("|")
                    val cat = out.substring(0, idx).trim().take(24)
                    val fact = out.substring(idx + 1).trim().take(180)
                    if (cat.isNotBlank() && fact.isNotBlank()) cat to fact else null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Live diagnostics check for Settings > API & Service Status.
     */
    suspend fun runDiagnostics(): DiagnosticsResult {
        val start = System.currentTimeMillis()
        return try {
            withTimeout(20_000L) {
                val resp = fastModel.generateContent("Reply with OK.")
                val elapsed = System.currentTimeMillis() - start
                val reply = resp.text?.trim().orEmpty()
                if (reply.isNotEmpty()) {
                    DiagnosticsResult(true, elapsed, "Connected ($elapsed ms)")
                } else {
                    DiagnosticsResult(false, elapsed, "Connected, but received empty test output.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - start
            DiagnosticsResult(false, elapsed, e.localizedMessage ?: "Connection failed")
        }
    }
}
