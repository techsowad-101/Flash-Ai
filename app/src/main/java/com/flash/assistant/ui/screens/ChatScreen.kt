package com.flash.assistant.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flash.assistant.core.ai.AssistantEngine
import com.flash.assistant.core.data.AppLanguage
import com.flash.assistant.core.data.ChatTaskMode
import com.flash.assistant.core.data.ConversationEntity
import com.flash.assistant.core.memory.ChatMessage
import com.flash.assistant.core.memory.MessageSender
import com.flash.assistant.core.voice.LiveClientState
import com.flash.assistant.ui.components.GroundingSourcesSection
import com.flash.assistant.ui.components.LiquidGlassBackdrop
import com.flash.assistant.ui.components.LiquidGlassOrb
import com.flash.assistant.ui.components.LiquidGlassPanel
import com.flash.assistant.ui.components.LiquidGlassPill
import com.flash.assistant.ui.components.MarkdownText
import com.flash.assistant.ui.components.OrbVisualState
import com.flash.assistant.ui.theme.HoloCyan
import com.flash.assistant.ui.theme.ObsidianBg
import com.flash.assistant.ui.theme.StatusError
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    engine: AssistantEngine
) {
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val messages by engine.memoryRepository.activeMessages.collectAsStateWithLifecycle()
    val streamingMessage by engine.streamingMessage.collectAsStateWithLifecycle()
    val conversations by engine.memoryRepository.conversations.collectAsStateWithLifecycle()
    val activeConvId by engine.memoryRepository.activeConversationId.collectAsStateWithLifecycle()
    val searchQuery by engine.memoryRepository.searchQuery.collectAsStateWithLifecycle()
    val isProcessing by engine.isProcessing.collectAsStateWithLifecycle()
    val liveState by engine.liveClient.state.collectAsStateWithLifecycle()
    val settings by engine.memoryRepository.settings.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var forceWebSearch by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ConversationEntity?>(null) }

    val listState = rememberLazyListState()
    val activeConvTitle = conversations.find { it.id == activeConvId }?.title ?: "New Chat"

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            engine.liveClient.connect(settings.voiceName)
        }
    }

    LaunchedEffect(messages.size, streamingMessage?.text?.length) {
        val total = messages.size + if (streamingMessage != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = if (settings.isDarkTheme) Color(0xFF0A0F1E) else MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(304.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Conversations",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = {
                                scope.launch {
                                    engine.memoryRepository.createNewConversation()
                                    drawerState.close()
                                }
                            },
                            modifier = Modifier.testTag("drawer_new_chat_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "New Chat", tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Search conversations
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { engine.memoryRepository.setSearchQuery(it) },
                        placeholder = { Text("Search chats...", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_conversations_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(conversations, key = { it.id }) { conv ->
                            val isSelected = conv.id == activeConvId
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        engine.memoryRepository.selectConversation(conv.id)
                                        scope.launch { drawerState.close() }
                                    }
                                    .testTag("conversation_item_${conv.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = conv.title,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            renameTarget = conv
                                            renameText = conv.title
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Rename",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = conv },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        LiquidGlassBackdrop(isDark = settings.isDarkTheme) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("chat_screen")
            ) {
                // Liquid Glass Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier.testTag("open_history_drawer")
                    ) {
                        Icon(Icons.Default.Menu, contentDescription = "Chat History", tint = MaterialTheme.colorScheme.onSurface)
                    }

                    Text(
                        text = activeConvTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .clickable {
                                conversations.find { it.id == activeConvId }?.let { conv ->
                                    renameTarget = conv
                                    renameText = conv.title
                                }
                            }
                    )

                    LiquidGlassPill(
                        isDark = settings.isDarkTheme,
                        accentHighlight = settings.chatTaskMode != ChatTaskMode.BALANCED,
                        modifier = Modifier
                            .clickable {
                                val nextMode = when (settings.chatTaskMode) {
                                    ChatTaskMode.BALANCED -> ChatTaskMode.FAST
                                    ChatTaskMode.FAST -> ChatTaskMode.DEEP_REASONING
                                    ChatTaskMode.DEEP_REASONING -> ChatTaskMode.BALANCED
                                }
                                engine.memoryRepository.updateChatTaskMode(nextMode)
                            }
                            .testTag("chat_task_mode_pill")
                    ) {
                        Text(
                            text = settings.chatTaskMode.label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            scope.launch { engine.memoryRepository.createNewConversation() }
                        },
                        modifier = Modifier.testTag("new_chat_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "New Chat", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }

                // Messages Area or Empty State
                if (messages.isEmpty() && streamingMessage == null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        ) {
                            LiquidGlassOrb(
                                orbState = OrbVisualState.IDLE,
                                isReducedMotion = settings.isReducedMotion,
                                orbSize = 112.dp,
                                onClick = {
                                    if (engine.liveClient.hasMicPermission()) {
                                        engine.liveClient.connect(settings.voiceName)
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (settings.appLanguage == AppLanguage.BENGALI) {
                                    "আজ আমি আপনাকে কীভাবে সাহায্য করতে পারি?"
                                } else {
                                    "How can I help you today?"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            ChatMessageItem(
                                message = msg,
                                isDark = settings.isDarkTheme,
                                isSpeaking = liveState == LiveClientState.SPEAKING,
                                onSpeak = {
                                    if (liveState == LiveClientState.SPEAKING) {
                                        engine.liveClient.stopAudioOutput()
                                    } else {
                                        engine.liveClient.speakText(msg.text)
                                    }
                                },
                                onRegenerate = { engine.regenerateResponse(msg) }
                            )
                        }

                        streamingMessage?.let { liveMsg ->
                            item(key = "streaming_bubble") {
                                ChatMessageItem(
                                    message = liveMsg,
                                    isDark = settings.isDarkTheme,
                                    isStreaming = true,
                                    isSpeaking = false,
                                    onSpeak = {},
                                    onRegenerate = {}
                                )
                            }
                        }
                    }
                }

                // Modern Rounded Liquid Glass Chat Input
                LiquidGlassPanel(
                    shape = RoundedCornerShape(28.dp),
                    isDark = settings.isDarkTheme,
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    text = if (settings.appLanguage == AppLanguage.BENGALI) "ফ্ল্যাশকে লিখুন..." else "Message Flash...",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 15.sp
                                )
                            },
                            maxLines = 4,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_screen_input")
                        )

                        // Web Search Grounding toggle
                        IconButton(
                            onClick = { forceWebSearch = !forceWebSearch },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("chat_web_search_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = if (forceWebSearch) "Web search active" else "Enable web search",
                                tint = if (forceWebSearch) HoloCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Voice mic toggle inside chat
                        val isListening = liveState == LiveClientState.LISTENING || liveState == LiveClientState.CONNECTING
                        IconButton(
                            onClick = {
                                if (isListening) {
                                    engine.liveClient.disconnect()
                                } else if (engine.liveClient.hasMicPermission()) {
                                    engine.liveClient.connect(settings.voiceName)
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("chat_mic_button")
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                                contentDescription = "Voice input",
                                tint = if (isListening) HoloCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isProcessing) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { engine.cancelGeneration() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Stop,
                                        contentDescription = "Stop generating",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        } else {
                            val canSend = inputText.isNotBlank()
                            Surface(
                                shape = CircleShape,
                                color = if (canSend) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canSend) {
                                        val query = inputText
                                        val searchActive = forceWebSearch
                                        inputText = ""
                                        engine.processUserInput(
                                            input = query,
                                            isVoiceInput = false,
                                            forceWebSearch = searchActive
                                        )
                                    }
                                    .testTag("chat_screen_send")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send",
                                        tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Rename Conversation Dialog
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Title") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        engine.memoryRepository.renameConversation(target.id, renameText)
                        renameTarget = null
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Delete Conversation Dialog
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Conversation") },
            text = { Text("Delete \"${target.title}\"? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            engine.memoryRepository.deleteConversation(target.id)
                            deleteTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChatMessageItem(
    message: ChatMessage,
    isDark: Boolean,
    isStreaming: Boolean = false,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
    onRegenerate: () -> Unit
) {
    val isUser = message.sender == MessageSender.USER
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Surface(
                shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                )
            }
        } else {
            LiquidGlassPanel(
                shape = RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp),
                isDark = isDark,
                modifier = Modifier.fillMaxWidth(0.94f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (message.isError) {
                        Text(
                            text = "Error: ${message.text}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusError
                        )
                    } else {
                        MarkdownText(
                            markdown = message.text,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            isDark = isDark
                        )
                        GroundingSourcesSection(
                            sources = message.groundingSources,
                            searchEntryPointHtml = message.searchEntryPointHtml,
                            isDark = isDark
                        )
                    }

                    if (!isStreaming) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(message.text))
                                    copied = true
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = "Copy response",
                                    tint = if (copied) Color(0xFF4ADE80) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            if (!message.isError) {
                                IconButton(
                                    onClick = onSpeak,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Read aloud",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onRegenerate,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Regenerate response",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
