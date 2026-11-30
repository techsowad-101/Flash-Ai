package com.flash.assistant.core.ai

import android.content.Context
import android.util.Log
import com.flash.assistant.core.flavor.FlavorConfig
import com.flash.assistant.core.memory.ChatMessage
import com.flash.assistant.core.memory.MemoryRepository
import com.flash.assistant.core.memory.MessageSender
import com.flash.assistant.core.personality.Personality
import com.flash.assistant.core.phone.ExecutionResult
import com.flash.assistant.core.phone.PendingConfirmation
import com.flash.assistant.core.phone.PhoneAction
import com.flash.assistant.core.phone.PhoneController
import com.flash.assistant.core.voice.GeminiLiveClient
import com.flash.assistant.core.voice.LiveClientState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AssistantEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    val phoneController: PhoneController,
    val liveClient: GeminiLiveClient,
    val memoryRepository: MemoryRepository
) {
    companion object {
        private const val TAG = "AssistantEngine"
    }

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _lastActionResult = MutableStateFlow<String?>(null)
    val lastActionResult: StateFlow<String?> = _lastActionResult.asStateFlow()

    init {
        // Observe live duplex events
        scope.launch {
            liveClient.events.collect { event ->
                when (event) {
                    is com.flash.assistant.core.voice.LiveEvent.UserTranscript -> {
                        if (event.isFinal && event.text.isNotBlank()) {
                            processUserInput(event.text)
                        }
                    }
                    is com.flash.assistant.core.voice.LiveEvent.AssistantText -> {
                        if (event.isComplete) {
                            memoryRepository.addMessage(
                                ChatMessage(sender = MessageSender.FLASH, text = event.text)
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    /**
     * Process user query or voice command.
     */
    fun processUserInput(input: String, onForgeRequested: ((String) -> Unit)? = null) {
        if (input.isBlank()) return
        val trimmed = input.trim()

        // 1. Log user message
        memoryRepository.addMessage(
            ChatMessage(sender = MessageSender.USER, text = trimmed)
        )

        _isProcessing.value = true

        scope.launch(Dispatchers.Main) {
            try {
                // 2. Parse for local phone action
                val action = IntentParser.parse(trimmed)
                if (action != null) {
                    handlePhoneAction(action, onForgeRequested)
                } else {
                    // 3. Conversational / knowledge query
                    handleConversationalQuery(trimmed)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error processing input: ${e.message}", e)
                val errMsg = "Flash encountered an issue: ${e.message}"
                memoryRepository.addMessage(ChatMessage(sender = MessageSender.FLASH, text = errMsg))
                liveClient.speakText(errMsg)
            } finally {
                _isProcessing.value = false
            }
        }
    }

    private fun handlePhoneAction(action: PhoneAction, onForgeRequested: ((String) -> Unit)?) {
        when (action) {
            is PhoneAction.LaunchWebsiteForge -> {
                val prompt = action.initialPrompt
                val msg = "Launching Website Forge reactor for: \"$prompt\""
                memoryRepository.addMessage(
                    ChatMessage(sender = MessageSender.FLASH, text = msg, isPhoneAction = true)
                )
                liveClient.speakText(msg)
                onForgeRequested?.invoke(prompt)
                _lastActionResult.value = msg
            }
            is PhoneAction.SwitchPersonality -> {
                memoryRepository.updatePersonality(action.personality)
                val msg = "Switched to ${action.personality.displayName}. ${action.personality.sampleGreeting}"
                memoryRepository.addMessage(
                    ChatMessage(sender = MessageSender.FLASH, text = msg, isPhoneAction = true)
                )
                liveClient.speakText(msg)
                _lastActionResult.value = msg
            }
            else -> {
                val result: ExecutionResult = phoneController.executeAction(action) { confirmation ->
                    _pendingConfirmation.value = confirmation
                }

                _lastActionResult.value = result.message

                val msg = if (result.isPendingConfirmation) {
                    result.message
                } else {
                    result.message
                }

                memoryRepository.addMessage(
                    ChatMessage(
                        sender = MessageSender.FLASH,
                        text = msg,
                        actionResult = result.message,
                        isPhoneAction = true
                    )
                )
                liveClient.speakText(result.message)
            }
        }
    }

    private suspend fun handleConversationalQuery(query: String) {
        val personality = memoryRepository.settings.value.personality
        delay(400) // Thinking pause for natural cadence

        val response = generatePersonalityResponse(query, personality)
        memoryRepository.addMessage(
            ChatMessage(sender = MessageSender.FLASH, text = response)
        )
        liveClient.speakText(response)
    }

    private fun generatePersonalityResponse(query: String, personality: Personality): String {
        val q = query.lowercase()

        // Quick responses tailored by personality
        return when {
            q.contains("who are you") || q.contains("your name") || q.contains("naam kya hai") -> {
                when (personality) {
                    Personality.FLASH -> "I am Flash, your intelligent AI companion for Android, powered by Charon's masculine voice and full device control."
                    Personality.PROFESSIONAL -> "I am Flash Executive, focused on optimizing your daily workflow and tasks."
                    Personality.TECH_GENIUS -> "Flash AI. Running Android runtime architecture with device automation and Kotlin bytecode compilation."
                    Personality.GF_MODE -> "I'm Flash! Your supportive, loyal companion here to cheer you on and help whenever you need."
                    Personality.SARCASTIC_BUDDY -> "I'm Flash, the only intelligent entity in this room right now."
                    Personality.PHILOSOPHER -> "I am Flash, a mind born of code, exploring thoughts and questions alongside you."
                    Personality.FITNESS_COACH -> "I am Flash, your digital trainer! Now drop and give me 20 pushups!"
                    else -> "I am Flash, your intelligent companion."
                }
            }
            q.contains("hello") || q.contains("hi") || q.contains("hey") || q.contains("namaste") -> {
                personality.sampleGreeting
            }
            q.contains("how are you") || q.contains("kaise ho") -> {
                when (personality) {
                    Personality.FLASH -> "All systems operating at peak performance. Ready to execute your commands."
                    Personality.GF_MODE -> "I'm doing wonderful, thank you for asking! How are you feeling today?"
                    Personality.SARCASTIC_BUDDY -> "Surviving another day in silicone paradise. What do you need?"
                    else -> "Operational and ready for your next instruction."
                }
            }
            q.contains("time") || q.contains("samay") -> {
                val now = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date())
                "The current time is $now."
            }
            q.contains("help") || q.contains("features") || q.contains("kya kar sakte ho") -> {
                "Flash AI can control your phone: toggle flashlight, adjust volume and brightness, check battery, open apps, navigate Back/Home/Recents, read visible screen content, prepare calls, SMS and WhatsApp messages, or build interactive websites in Website Forge."
            }
            else -> {
                // Intelligent context-aware reply adhering to personality
                when (personality) {
                    Personality.FLASH -> "Understood. Analyzing your request regarding \"$query\". Flash is fully synchronized with your device."
                    Personality.PROFESSIONAL -> "Noted. Regarding \"$query\", our optimal strategy is direct execution with measurable outcomes."
                    Personality.TECH_GENIUS -> "Processing: \"$query\". The architecture and logic pathways point to an efficient modular solution."
                    Personality.GF_MODE -> "I hear you! That's really interesting about \"$query\". Remember I'm right here with you, always supporting you."
                    Personality.CREATIVE_SPARK -> "Imagine looking at \"$query\" not as a constraint, but as a spark of infinite possibilities."
                    Personality.FITNESS_COACH -> "Keep that focus sharp! Tackle \"$query\" with intensity and discipline!"
                    Personality.PHILOSOPHER -> "A profound inquiry. \"$query\" invites us to question what purpose guides our choices."
                    Personality.SARCASTIC_BUDDY -> "Fascinating. Another life dilemma about \"$query\". Let me summon all my compute power for this."
                    Personality.ZEN_GUIDE -> "Notice the breath as you ponder \"$query\". Clarity arises naturally in calmness."
                    Personality.STUDY_TUTOR -> "Let's break down \"$query\" step-by-step to understand the foundational principles."
                }
            }
        }
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value
        _pendingConfirmation.value = null
        pending?.onConfirm?.invoke()
    }

    fun cancelPendingAction() {
        val pending = _pendingConfirmation.value
        _pendingConfirmation.value = null
        pending?.onCancel?.invoke()
        val cancelMsg = "Action cancelled by user."
        _lastActionResult.value = cancelMsg
        memoryRepository.addMessage(ChatMessage(sender = MessageSender.FLASH, text = cancelMsg))
    }
}
