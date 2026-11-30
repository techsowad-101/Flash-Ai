package com.flash.assistant.core.memory

import android.content.Context
import androidx.compose.runtime.Immutable
import com.flash.assistant.core.data.AppLanguage
import com.flash.assistant.core.data.ChatTaskMode
import com.flash.assistant.core.data.ConversationEntity
import com.flash.assistant.core.data.FlashDatabase
import com.flash.assistant.core.data.MemoryEntity
import com.flash.assistant.core.data.MessageEntity
import com.flash.assistant.core.data.ResponseStyle
import com.flash.assistant.core.data.SettingsDataStore
import com.flash.assistant.core.data.UserSettings
import com.flash.assistant.core.personality.Personality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class MessageSender {
    USER,
    FLASH,
    SYSTEM
}

@Immutable
data class GroundingSource(
    val title: String,
    val uri: String,
    val domain: String = ""
)

@Immutable
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val conversationId: String = "",
    val sender: MessageSender,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isError: Boolean = false,
    val actionResult: String? = null,
    val isPhoneAction: Boolean = false,
    val isVoice: Boolean = false,
    val groundingSources: List<GroundingSource> = emptyList(),
    val searchEntryPointHtml: String? = null
)

@Immutable
data class MemoryFact(
    val id: String = UUID.randomUUID().toString(),
    val category: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

class MemoryRepository(
    context: Context,
    private val scope: CoroutineScope
) {
    private val db = FlashDatabase.getInstance(context)
    private val conversationDao = db.conversationDao()
    private val messageDao = db.messageDao()
    private val memoryDao = db.memoryDao()
    val settingsStore = SettingsDataStore(context)

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val conversations: StateFlow<List<ConversationEntity>> = _searchQuery
        .flatMapLatest { q ->
            if (q.isBlank()) conversationDao.observeConversations()
            else conversationDao.searchConversations(q.trim())
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId == null) flowOf(emptyList())
            else messageDao.observeMessages(convId).let { flow ->
                kotlinx.coroutines.flow.flow {
                    flow.collect { list ->
                        emit(list.map { it.toChatMessage() })
                    }
                }
            }
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryFact>> = kotlinx.coroutines.flow.flow {
        memoryDao.observeMemories().collect { list ->
            emit(list.map { MemoryFact(it.id, it.category, it.content, it.createdAt) })
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversationCount: Flow<Int> = conversationDao.observeCount()
    val messageCount: Flow<Int> = messageDao.observeCount()
    val memoryCount: Flow<Int> = memoryDao.observeCount()

    init {
        scope.launch(Dispatchers.IO) {
            val existing = conversationDao.getAllOnce()
            if (existing.isEmpty()) {
                val id = UUID.randomUUID().toString()
                conversationDao.upsert(ConversationEntity(id = id, title = "New Chat"))
                _activeConversationId.value = id
            } else {
                _activeConversationId.value = existing.first().id
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    suspend fun ensureActiveConversation(): String = withContext(Dispatchers.IO) {
        val current = _activeConversationId.value
        if (current != null && conversationDao.getById(current) != null) {
            return@withContext current
        }
        val id = UUID.randomUUID().toString()
        conversationDao.upsert(ConversationEntity(id = id, title = "New Chat"))
        _activeConversationId.value = id
        id
    }

    suspend fun createNewConversation(title: String = "New Chat"): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        conversationDao.upsert(ConversationEntity(id = id, title = title, createdAt = now, updatedAt = now))
        _activeConversationId.value = id
        id
    }

    fun selectConversation(conversationId: String) {
        _activeConversationId.value = conversationId
    }

    suspend fun renameConversation(conversationId: String, newTitle: String) = withContext(Dispatchers.IO) {
        if (newTitle.isNotBlank()) {
            conversationDao.rename(conversationId, newTitle.trim(), System.currentTimeMillis())
        }
    }

    suspend fun deleteConversation(conversationId: String) = withContext(Dispatchers.IO) {
        conversationDao.deleteById(conversationId)
        if (_activeConversationId.value == conversationId) {
            val remaining = conversationDao.getAllOnce()
            if (remaining.isNotEmpty()) {
                _activeConversationId.value = remaining.first().id
            } else {
                createNewConversation()
            }
        }
    }

    suspend fun clearAllConversations() = withContext(Dispatchers.IO) {
        conversationDao.deleteAll()
        createNewConversation()
    }

    suspend fun addMessage(message: ChatMessage): String = withContext(Dispatchers.IO) {
        val convId = message.conversationId.ifBlank { ensureActiveConversation() }
        if (settings.value.saveChatHistory) {
            messageDao.insert(message.toEntity(convId))
            conversationDao.touch(convId, System.currentTimeMillis())
        }
        convId
    }

    suspend fun updateMessage(message: ChatMessage) = withContext(Dispatchers.IO) {
        if (settings.value.saveChatHistory && message.conversationId.isNotBlank()) {
            messageDao.update(message.toEntity(message.conversationId))
            conversationDao.touch(message.conversationId, System.currentTimeMillis())
        }
    }

    suspend fun deleteMessageAndAfter(conversationId: String, fromTimestamp: Long) = withContext(Dispatchers.IO) {
        messageDao.deleteFromTimestamp(conversationId, fromTimestamp)
    }

    suspend fun deleteMessageById(id: String) = withContext(Dispatchers.IO) {
        messageDao.deleteById(id)
    }

    suspend fun getRecentMessages(conversationId: String, limit: Int): List<ChatMessage> = withContext(Dispatchers.IO) {
        messageDao.getRecentMessages(conversationId, limit).reversed().map { it.toChatMessage() }
    }

    suspend fun addMemory(category: String, content: String) = withContext(Dispatchers.IO) {
        if (content.isNotBlank()) {
            memoryDao.insert(
                MemoryEntity(
                    id = UUID.randomUUID().toString(),
                    category = category.ifBlank { "General" },
                    content = content.trim()
                )
            )
        }
    }

    suspend fun getMemoriesOnce(): List<MemoryFact> = withContext(Dispatchers.IO) {
        memoryDao.getAllOnce().map { MemoryFact(it.id, it.category, it.content, it.createdAt) }
    }

    suspend fun removeMemory(id: String) = withContext(Dispatchers.IO) {
        memoryDao.deleteById(id)
    }

    suspend fun clearAllMemories() = withContext(Dispatchers.IO) {
        memoryDao.deleteAll()
    }

    suspend fun exportConversationsJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        val convArray = JSONArray()
        val convs = conversationDao.getAllOnce()
        for (conv in convs) {
            val convObj = JSONObject().apply {
                put("id", conv.id)
                put("title", conv.title)
                put("createdAt", conv.createdAt)
                put("updatedAt", conv.updatedAt)
            }
            val msgArray = JSONArray()
            val msgs = messageDao.getMessagesOnce(conv.id)
            for (m in msgs) {
                msgArray.put(JSONObject().apply {
                    put("sender", m.sender)
                    put("text", m.text)
                    put("timestamp", m.timestamp)
                    put("isVoice", m.isVoice)
                })
            }
            convObj.put("messages", msgArray)
            convArray.put(convObj)
        }
        root.put("exportedAt", System.currentTimeMillis())
        root.put("conversations", convArray)
        root.toString(2)
    }

    // Convenience setting updaters
    fun updatePersonality(personality: Personality) {
        scope.launch { settingsStore.updatePersonality(personality) }
    }

    fun updateVoice(voiceName: String) {
        scope.launch { settingsStore.updateVoice(voiceName) }
    }

    fun updateLanguage(language: AppLanguage, speechLocale: String = language.speechLocale) {
        scope.launch { settingsStore.updateLanguage(language, speechLocale) }
    }

    fun updateTheme(isDark: Boolean) {
        scope.launch {
            val s = settings.value
            settingsStore.updateAppearance(isDark, s.isReducedMotion, s.isDynamicColor)
        }
    }

    fun updateReducedMotion(reduced: Boolean) {
        scope.launch {
            val s = settings.value
            settingsStore.updateAppearance(s.isDarkTheme, reduced, s.isDynamicColor)
        }
    }

    fun updateResponseStyle(style: ResponseStyle) {
        scope.launch { settingsStore.updateResponseStyle(style) }
    }

    fun updateChatTaskMode(mode: ChatTaskMode) {
        scope.launch { settingsStore.updateChatTaskMode(mode) }
    }

    private fun ChatMessage.toEntity(convId: String): MessageEntity {
        val sourcesJson = if (groundingSources.isEmpty()) null else {
            JSONArray().apply {
                groundingSources.forEach { s ->
                    put(JSONObject().apply {
                        put("title", s.title)
                        put("uri", s.uri)
                        put("domain", s.domain)
                    })
                }
            }.toString()
        }
        return MessageEntity(
            id = id,
            conversationId = convId,
            sender = sender.name,
            text = text,
            timestamp = timestamp,
            isError = isError,
            actionBadge = actionResult,
            isVoice = isVoice,
            groundingSourcesJson = sourcesJson,
            searchEntryPointHtml = searchEntryPointHtml
        )
    }

    private fun MessageEntity.toChatMessage(): ChatMessage {
        val senderEnum = runCatching { MessageSender.valueOf(sender) }.getOrDefault(MessageSender.FLASH)
        val sources = parseSourcesJson(groundingSourcesJson)
        return ChatMessage(
            id = id,
            conversationId = conversationId,
            sender = senderEnum,
            text = text,
            timestamp = timestamp,
            isError = isError,
            actionResult = actionBadge,
            isPhoneAction = !actionBadge.isNullOrBlank(),
            isVoice = isVoice,
            groundingSources = sources,
            searchEntryPointHtml = searchEntryPointHtml
        )
    }

    private fun parseSourcesJson(raw: String?): List<GroundingSource> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val uri = obj.optString("uri")
                if (uri.isBlank()) null else GroundingSource(
                    title = obj.optString("title").ifBlank { obj.optString("domain").ifBlank { uri } },
                    uri = uri,
                    domain = obj.optString("domain")
                )
            }
        }.getOrDefault(emptyList())
    }
}
