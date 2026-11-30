package com.flash.assistant.core.ai

import android.content.Context
import android.util.Log
import com.flash.assistant.core.attachments.ChatAttachment
import com.flash.assistant.core.firebase.FirebaseInitManager
import com.flash.assistant.core.memory.ChatMessage
import com.flash.assistant.core.memory.GroundingSource
import com.flash.assistant.core.memory.MemoryRepository
import com.flash.assistant.core.memory.MessageSender
import com.flash.assistant.core.phone.ExecutionResult
import com.flash.assistant.core.phone.PendingConfirmation
import com.flash.assistant.core.phone.PhoneAction
import com.flash.assistant.core.phone.PhoneController
import com.flash.assistant.core.voice.GeminiLiveClient
import com.flash.assistant.core.voice.LiveEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class AssistantEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    val phoneController: PhoneController,
    val liveClient: GeminiLiveClient,
    val memoryRepository: MemoryRepository,
    val geminiBrain: GeminiBrain
) {
    companion object {
        private const val TAG = "AssistantEngine"
        private val TOOL_TAG_REGEX = Regex("\\[\\[PHONE_ACTION:([^\\]]+)\\]\\]")
    }

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _streamingMessage = MutableStateFlow<ChatMessage?>(null)
    val streamingMessage: StateFlow<ChatMessage?> = _streamingMessage.asStateFlow()

    private val _lastAssistantReply = MutableStateFlow<String?>(null)
    val lastAssistantReply: StateFlow<String?> = _lastAssistantReply.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var activeGenerationJob: Job? = null

    init {
        scope.launch {
            memoryRepository.settings.collect { s ->
                liveClient.updatePreferences(s, memoryRepository.memories.value)
            }
        }
        scope.launch {
            memoryRepository.memories.collect { mems ->
                liveClient.updatePreferences(memoryRepository.settings.value, mems)
            }
        }

        scope.launch {
            liveClient.events.collect { event ->
                when (event) {
                    is LiveEvent.UserTranscript -> {
                        if (event.isFinal && event.text.isNotBlank()) {
                            processUserInput(event.text, isVoiceInput = true)
                        }
                    }
                    is LiveEvent.LiveExchange -> {
                        saveLiveVoiceExchange(event.userText, event.assistantText)
                    }
                    is LiveEvent.ErrorOccurred -> {
                        _lastError.value = event.message
                    }
                    else -> Unit
                }
            }
        }
    }

    private suspend fun saveLiveVoiceExchange(userText: String, assistantText: String) {
        val convId = memoryRepository.ensureActiveConversation()
        memoryRepository.addMessage(
            ChatMessage(
                conversationId = convId,
                sender = MessageSender.USER,
                text = userText,
                isVoice = true
            )
        )
        memoryRepository.addMessage(
            ChatMessage(
                conversationId = convId,
                sender = MessageSender.FLASH,
                text = assistantText,
                isVoice = true
            )
        )
        _lastAssistantReply.value = assistantText
    }

    fun clearError() {
        _lastError.value = null
        liveClient.clearError()
    }

    fun retryVoiceConnection() {
        _lastError.value = null
        FirebaseInitManager.ensureFirebaseInitialized(context)
        liveClient.retryConnect()
    }

    fun processUserInput(
        input: String,
        attachments: List<ChatAttachment> = emptyList(),
        isVoiceInput: Boolean = false,
        forceWebSearch: Boolean = false
    ) {
        val trimmed = input.trim()
        if (trimmed.isEmpty() && attachments.isEmpty()) return

        activeGenerationJob?.cancel()
        _lastError.value = null

        activeGenerationJob = scope.launch(Dispatchers.Main) {
            _isProcessing.value = true
            val settings = memoryRepository.settings.value
            val convId = memoryRepository.ensureActiveConversation()

            val userMsg = ChatMessage(
                conversationId = convId,
                sender = MessageSender.USER,
                text = trimmed,
                isVoice = isVoiceInput,
                attachments = attachments
            )
            memoryRepository.addMessage(userMsg)

            try {
                // Only run direct phone command fast-path if there are no attachments & no forced web search
                val directAction = if (!forceWebSearch && attachments.isEmpty() && trimmed.isNotEmpty()) {
                    IntentParser.parse(trimmed)
                } else null

                if (directAction != null) {
                    handleDirectPhoneAction(directAction, convId, isVoiceInput, settings.autoSpeakChatReplies)
                    return@launch
                }

                if (isVoiceInput) {
                    liveClient.setThinkingState()
                }
                streamGeminiResponse(
                    prompt = trimmed,
                    convId = convId,
                    isVoiceInput = isVoiceInput,
                    excludeMessageId = userMsg.id,
                    forceWebSearch = forceWebSearch,
                    attachments = attachments
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error processing input", e)
                val errMsg = e.localizedMessage ?: "An unexpected error occurred."
                _lastError.value = errMsg
                if (isVoiceInput) {
                    liveClient.setErrorState(errMsg)
                }
                memoryRepository.addMessage(
                    ChatMessage(
                        conversationId = convId,
                        sender = MessageSender.FLASH,
                        text = errMsg,
                        isError = true
                    )
                )
            } finally {
                _streamingMessage.value = null
                _isProcessing.value = false
            }
        }
    }

    fun editUserMessageAndRegenerate(
        userMessage: ChatMessage,
        newText: String,
        forceWebSearch: Boolean = false
    ) {
        val cleaned = newText.trim()
        if (cleaned.isEmpty() && userMessage.attachments.isEmpty()) return
        val convId = userMessage.conversationId.ifBlank { return }

        activeGenerationJob?.cancel()
        _lastError.value = null

        activeGenerationJob = scope.launch(Dispatchers.Main) {
            _isProcessing.value = true
            try {
                memoryRepository.editMessageText(userMessage.id, convId, cleaned)
                memoryRepository.deleteMessagesStrictlyAfter(convId, userMessage.timestamp)

                streamGeminiResponse(
                    prompt = cleaned,
                    convId = convId,
                    isVoiceInput = userMessage.isVoice,
                    excludeMessageId = userMessage.id,
                    forceWebSearch = forceWebSearch,
                    attachments = userMessage.attachments
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Edit & regenerate failed", e)
                val errMsg = e.localizedMessage ?: "Failed to regenerate after editing."
                _lastError.value = errMsg
                memoryRepository.addMessage(
                    ChatMessage(
                        conversationId = convId,
                        sender = MessageSender.FLASH,
                        text = errMsg,
                        isError = true
                    )
                )
            } finally {
                _streamingMessage.value = null
                _isProcessing.value = false
            }
        }
    }

    fun regenerateResponse(
        assistantMessage: ChatMessage,
        forceWebSearch: Boolean = false
    ) {
        if (_isProcessing.value) return
        val convId = assistantMessage.conversationId.ifBlank { return }

        activeGenerationJob?.cancel()
        _lastError.value = null

        activeGenerationJob = scope.launch(Dispatchers.Main) {
            _isProcessing.value = true
            try {
                val history = memoryRepository.getRecentMessages(convId, 50)
                val targetIndex = history.indexOfFirst { it.id == assistantMessage.id }
                val precedingUser = if (targetIndex > 0) {
                    history.subList(0, targetIndex).lastOrNull { it.sender == MessageSender.USER }
                } else {
                    history.lastOrNull { it.sender == MessageSender.USER }
                }

                if (precedingUser == null) {
                    _lastError.value = "Could not find the prompt for this response."
                    return@launch
                }

                memoryRepository.deleteMessageAndAfter(convId, assistantMessage.timestamp)

                streamGeminiResponse(
                    prompt = precedingUser.text,
                    convId = convId,
                    isVoiceInput = assistantMessage.isVoice,
                    excludeMessageId = precedingUser.id,
                    forceWebSearch = forceWebSearch || assistantMessage.groundingSources.isNotEmpty(),
                    attachments = precedingUser.attachments
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Regenerate failed", e)
                val errMsg = e.localizedMessage ?: "Failed to regenerate response."
                _lastError.value = errMsg
                memoryRepository.addMessage(
                    ChatMessage(
                        conversationId = convId,
                        sender = MessageSender.FLASH,
                        text = errMsg,
                        isError = true
                    )
                )
            } finally {
                _streamingMessage.value = null
                _isProcessing.value = false
            }
        }
    }

    fun cancelGeneration() {
        activeGenerationJob?.cancel()
        _streamingMessage.value = null
        _isProcessing.value = false
        liveClient.setIdleState()
    }

    private suspend fun streamGeminiResponse(
        prompt: String,
        convId: String,
        isVoiceInput: Boolean,
        excludeMessageId: String,
        forceWebSearch: Boolean = false,
        attachments: List<ChatAttachment> = emptyList()
    ) {
        val settings = memoryRepository.settings.value
        val recentHistory = memoryRepository
            .getRecentMessages(convId, settings.contextWindowSize + 2)
            .filter { it.id != excludeMessageId && !it.isError }
        val memories = if (settings.memoryEnabled) memoryRepository.getMemoriesOnce() else emptyList()

        val tempMsgId = UUID.randomUUID().toString()
        var latestText = ""
        var latestSources: List<GroundingSource> = emptyList()
        var latestSearchEntryPointHtml: String? = null

        geminiBrain.streamResponse(
            userPrompt = prompt,
            historyMessages = recentHistory,
            settings = settings,
            memories = memories,
            forceWebSearch = forceWebSearch,
            attachments = attachments
        ).collect { chunk ->
            latestText = chunk.text
            if (chunk.groundingSources.isNotEmpty()) {
                latestSources = chunk.groundingSources
            }
            if (!chunk.searchEntryPointHtml.isNullOrBlank()) {
                latestSearchEntryPointHtml = chunk.searchEntryPointHtml
            }
            val displayPreview = chunk.text.replace(TOOL_TAG_REGEX, "").trim()
            _streamingMessage.value = ChatMessage(
                id = tempMsgId,
                conversationId = convId,
                sender = MessageSender.FLASH,
                text = displayPreview.ifBlank { "..." },
                isVoice = isVoiceInput,
                groundingSources = latestSources,
                searchEntryPointHtml = latestSearchEntryPointHtml
            )
        }

        _streamingMessage.value = null

        val toolMatch = TOOL_TAG_REGEX.find(latestText)
        val cleanText = latestText.replace(TOOL_TAG_REGEX, "").trim()
        var actionBadge: String? = null
        var finalText = cleanText

        if (toolMatch != null) {
            val tagBody = toolMatch.groupValues.getOrNull(1).orEmpty()
            val parsedAction = IntentParser.parseToolTag(tagBody)
            if (parsedAction != null) {
                val execResult = executeAndHandleSpecial(parsedAction)
                actionBadge = execResult.message
                finalText = if (cleanText.isBlank()) {
                    execResult.message
                } else if (!execResult.success) {
                    "$cleanText\n\n⚠️ ${execResult.message}"
                } else {
                    "$cleanText\n\n⚡ ${execResult.message}"
                }
            }
        }

        val finalMsg = ChatMessage(
            id = tempMsgId,
            conversationId = convId,
            sender = MessageSender.FLASH,
            text = finalText,
            actionResult = actionBadge,
            isPhoneAction = actionBadge != null,
            isVoice = isVoiceInput,
            groundingSources = latestSources,
            searchEntryPointHtml = latestSearchEntryPointHtml
        )
        memoryRepository.addMessage(finalMsg)
        _lastAssistantReply.value = finalText

        if (isVoiceInput || settings.autoSpeakChatReplies) {
            liveClient.speakText(finalText)
        }

        scope.launch(Dispatchers.IO) {
            val titleSource = prompt.ifBlank { attachments.firstOrNull()?.name.orEmpty() }
            if (settings.autoGenerateTitles && recentHistory.isEmpty() && titleSource.isNotBlank()) {
                val conv = memoryRepository.conversations.value.find { it.id == convId }
                if (conv == null || conv.title == "New Chat") {
                    geminiBrain.generateTitle(titleSource, finalText)?.let { title ->
                        memoryRepository.renameConversation(convId, title)
                    }
                }
            }
            if (settings.memoryEnabled && settings.autoExtractMemory && prompt.isNotBlank()) {
                geminiBrain.extractMemoryCandidate(prompt)?.let { (category, fact) ->
                    memoryRepository.addMemory(category, fact)
                }
            }
        }
    }

    private suspend fun handleDirectPhoneAction(
        action: PhoneAction,
        convId: String,
        isVoiceInput: Boolean,
        autoSpeakChat: Boolean
    ) {
        if (action is PhoneAction.SwitchPersonality) {
            memoryRepository.updatePersonality(action.personality)
            val msg = "Switched to ${action.personality.displayName}. ${action.personality.sampleGreeting}"
            memoryRepository.addMessage(
                ChatMessage(
                    conversationId = convId,
                    sender = MessageSender.FLASH,
                    text = msg,
                    actionResult = "Personality Changed",
                    isPhoneAction = true,
                    isVoice = isVoiceInput
                )
            )
            _lastAssistantReply.value = msg
            if (isVoiceInput || autoSpeakChat) liveClient.speakText(msg)
            return
        }

        val result = executeAndHandleSpecial(action)
        memoryRepository.addMessage(
            ChatMessage(
                conversationId = convId,
                sender = MessageSender.FLASH,
                text = result.message,
                isError = !result.success && !result.isPendingConfirmation,
                actionResult = if (result.success) "Executed" else "Action Failed",
                isPhoneAction = true,
                isVoice = isVoiceInput
            )
        )
        _lastAssistantReply.value = result.message
        if (isVoiceInput || autoSpeakChat) {
            liveClient.speakText(result.message)
        }
    }

    private fun executeAndHandleSpecial(action: PhoneAction): ExecutionResult {
        val settings = memoryRepository.settings.value
        return phoneController.executeAction(action, settings) { confirmation ->
            _pendingConfirmation.value = confirmation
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
        scope.launch {
            val convId = memoryRepository.ensureActiveConversation()
            memoryRepository.addMessage(
                ChatMessage(
                    conversationId = convId,
                    sender = MessageSender.FLASH,
                    text = "Action cancelled."
                )
            )
        }
    }
}
