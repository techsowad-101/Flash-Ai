package com.flash.assistant.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flash.assistant.core.ai.AssistantEngine
import com.flash.assistant.core.attachments.AttachmentHelper
import com.flash.assistant.core.attachments.ChatAttachment
import com.flash.assistant.core.data.AppLanguage
import com.flash.assistant.core.data.ChatTaskMode
import com.flash.assistant.core.data.ConversationEntity
import com.flash.assistant.core.memory.ChatMessage
import com.flash.assistant.core.voice.LiveClientState
import com.flash.assistant.ui.components.AttachmentOptionsSheetContent
import com.flash.assistant.ui.components.ChatDrawerContent
import com.flash.assistant.ui.components.ChatMessageItem
import com.flash.assistant.ui.components.LiquidGlassBackdrop
import com.flash.assistant.ui.components.LiquidGlassOrb
import com.flash.assistant.ui.components.LiquidGlassPanel
import com.flash.assistant.ui.components.LiquidGlassPill
import com.flash.assistant.ui.components.OrbVisualState
import com.flash.assistant.ui.components.PendingAttachmentsStrip
import com.flash.assistant.ui.theme.HoloCyan
import com.flash.assistant.ui.theme.StatusError
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    engine: AssistantEngine
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val isImeVisible = WindowInsets.isImeVisible

    val messages by engine.memoryRepository.activeMessages.collectAsStateWithLifecycle()
    val streamingMessage by engine.streamingMessage.collectAsStateWithLifecycle()
    val conversations by engine.memoryRepository.conversations.collectAsStateWithLifecycle()
    val activeConvId by engine.memoryRepository.activeConversationId.collectAsStateWithLifecycle()
    val searchQuery by engine.memoryRepository.searchQuery.collectAsStateWithLifecycle()
    val selectedFolder by engine.memoryRepository.selectedFolder.collectAsStateWithLifecycle()
    val availableFolders by engine.memoryRepository.availableFolders.collectAsStateWithLifecycle()
    val isProcessing by engine.isProcessing.collectAsStateWithLifecycle()
    val liveState by engine.liveClient.state.collectAsStateWithLifecycle()
    val voiceError by engine.liveClient.lastError.collectAsStateWithLifecycle()
    val liveCaption by engine.liveClient.liveCaption.collectAsStateWithLifecycle()
    val settings by engine.memoryRepository.settings.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var forceWebSearch by remember { mutableStateOf(false) }
    var pendingAttachments by remember { mutableStateOf<List<ChatAttachment>>(emptyList()) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var folderTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var customFolderText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var editMessageTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editMessageText by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val activeConvTitle = conversations.find { it.id == activeConvId }?.title ?: "New Chat"

    // Permissions & Pickers (Zero-permission Photo Picker & Storage Access Framework)
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            engine.liveClient.connect(settings.voiceName)
        } else {
            Toast.makeText(context, "Microphone permission is required for voice", Toast.LENGTH_SHORT).show()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = AttachmentHelper.importFromUri(context, uri)
                if (res.isSuccess) {
                    pendingAttachments = pendingAttachments + res.getOrThrow()
                } else {
                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "Failed to attach image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = AttachmentHelper.importFromUri(context, uri)
                if (res.isSuccess) {
                    pendingAttachments = pendingAttachments + res.getOrThrow()
                } else {
                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "Failed to attach document", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedFile = pendingCameraFile
        pendingCameraFile = null
        if (success && capturedFile != null) {
            scope.launch {
                val res = AttachmentHelper.importCameraFile(context, capturedFile)
                if (res.isSuccess) {
                    pendingAttachments = pendingAttachments + res.getOrThrow()
                } else {
                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "Camera import failed", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            capturedFile?.delete()
        }
    }

    fun launchCameraCapture() {
        val (uri, file) = AttachmentHelper.createCameraOutputUri(context)
        pendingCameraFile = file
        cameraCaptureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(context, "Camera permission is required to take a photo", Toast.LENGTH_SHORT).show()
        }
    }

    // Auto-scroll to latest message on new messages, streaming chunks, AND keyboard opening
    LaunchedEffect(messages.size, streamingMessage?.text?.length, isImeVisible) {
        val total = messages.size + if (streamingMessage != null) 1 else 0
        if (total > 0) {
            if (isImeVisible) delay(90)
            listState.animateScrollToItem(total - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = if (settings.isDarkTheme) Color(0xFF0A0F1E) else MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(312.dp)
            ) {
                ChatDrawerContent(
                    conversations = conversations,
                    activeConvId = activeConvId,
                    searchQuery = searchQuery,
                    selectedFolder = selectedFolder,
                    availableFolders = availableFolders,
                    onSearchChange = { engine.memoryRepository.setSearchQuery(it) },
                    onSelectFolderFilter = { engine.memoryRepository.selectFolderFilter(it) },
                    onNewChat = {
                        scope.launch {
                            engine.memoryRepository.createNewConversation()
                            drawerState.close()
                        }
                    },
                    onSelectConversation = { id ->
                        engine.memoryRepository.selectConversation(id)
                        scope.launch { drawerState.close() }
                    },
                    onRenameConversation = { conv ->
                        renameTarget = conv
                        renameText = conv.title
                    },
                    onMoveFolder = { conv ->
                        folderTarget = conv
                        customFolderText = conv.folder
                    },
                    onTogglePin = { conv ->
                        scope.launch {
                            engine.memoryRepository.togglePinConversation(conv.id, conv.isPinned)
                        }
                    },
                    onDeleteConversation = { conv ->
                        deleteTarget = conv
                    }
                )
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
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_history_drawer")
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
                            .padding(horizontal = 6.dp)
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
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("new_chat_button")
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
                                orbSize = if (isImeVisible) 74.dp else 112.dp,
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
                                onRegenerate = { engine.regenerateResponse(msg) },
                                onEditUserMessage = { target ->
                                    editMessageTarget = target
                                    editMessageText = target.text
                                }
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

                // Voice Status / Error Banner inside Chat (with Retry when Live API fails)
                if (liveState == LiveClientState.CONNECTING ||
                    liveState == LiveClientState.LISTENING ||
                    (liveState == LiveClientState.ERROR && !voiceError.isNullOrBlank())
                ) {
                    LiquidGlassPanel(
                        shape = RoundedCornerShape(16.dp),
                        isDark = settings.isDarkTheme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = when (liveState) {
                                    LiveClientState.ERROR -> voiceError.orEmpty()
                                    LiveClientState.CONNECTING -> liveCaption.ifBlank { "Connecting Live Voice..." }
                                    else -> liveCaption.ifBlank { "Listening..." }
                                },
                                fontSize = 12.sp,
                                color = if (liveState == LiveClientState.ERROR) StatusError else HoloCyan,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (liveState == LiveClientState.ERROR) {
                                Button(
                                    onClick = { engine.retryVoiceConnection() },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("chat_voice_retry_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Retry", modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Retry", fontSize = 11.5.sp)
                                }
                                IconButton(
                                    onClick = { engine.liveClient.clearError() },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(15.dp))
                                }
                            } else {
                                TextButton(onClick = { engine.liveClient.disconnect() }) {
                                    Text("Stop", fontSize = 12.sp, color = HoloCyan)
                                }
                            }
                        }
                    }
                }

                // Pending Attachments Strip above Input Bar
                PendingAttachmentsStrip(
                    attachments = pendingAttachments,
                    isDark = settings.isDarkTheme,
                    onRemove = { removeId ->
                        pendingAttachments = pendingAttachments.filterNot { it.id == removeId }
                    }
                )

                // ChatGPT-Inspired Rounded Liquid Glass Chat Input (stays visible above keyboard via imePadding)
                LiquidGlassPanel(
                    shape = RoundedCornerShape(28.dp),
                    isDark = settings.isDarkTheme,
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .animateContentSize()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // + Attachment Button (Camera / Photos / Documents)
                        IconButton(
                            onClick = { showAttachmentSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_attach_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddCircleOutline,
                                contentDescription = "Attach image or document",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }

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
                            singleLine = false,
                            minLines = 1,
                            maxLines = 6,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Default
                            ),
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
                                .size(44.dp)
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
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { engine.cancelGeneration() }
                                    .testTag("chat_stop_button")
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
                            val canSend = inputText.isNotBlank() || pendingAttachments.isNotEmpty()
                            Surface(
                                shape = CircleShape,
                                color = if (canSend) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canSend) {
                                        val query = inputText
                                        val attached = pendingAttachments
                                        val searchActive = forceWebSearch
                                        inputText = ""
                                        pendingAttachments = emptyList()
                                        engine.processUserInput(
                                            input = query,
                                            attachments = attached,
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

    // Attachment Picker ModalBottomSheet
    if (showAttachmentSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachmentSheet = false },
            containerColor = if (settings.isDarkTheme) Color(0xFF0E1529) else MaterialTheme.colorScheme.surface
        ) {
            AttachmentOptionsSheetContent(
                onCameraClick = {
                    showAttachmentSheet = false
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        launchCameraCapture()
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onGalleryClick = {
                    showAttachmentSheet = false
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onDocumentClick = {
                    showAttachmentSheet = false
                    documentPickerLauncher.launch(
                        arrayOf("application/pdf", "text/*", "application/json", "application/xml")
                    )
                }
            )
        }
    }

    // Edit User Message & Regenerate Dialog
    editMessageTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { editMessageTarget = null },
            title = { Text("Edit Message") },
            text = {
                OutlinedTextField(
                    value = editMessageText,
                    onValueChange = { editMessageText = it },
                    minLines = 2,
                    maxLines = 6,
                    label = { Text("Message") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = editMessageText
                        editMessageTarget = null
                        engine.editUserMessageAndRegenerate(target, updated, forceWebSearch)
                    }
                ) { Text("Save & Regenerate") }
            },
            dismissButton = {
                TextButton(onClick = { editMessageTarget = null }) { Text("Cancel") }
            }
        )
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

    // Move to Folder Dialog
    folderTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { folderTarget = null },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val chipScroll = rememberScrollState()
                    Row(
                        modifier = Modifier.horizontalScroll(chipScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableFolders.forEach { folder ->
                            FilterChip(
                                selected = customFolderText.equals(folder, ignoreCase = true),
                                onClick = { customFolderText = folder },
                                label = { Text(folder, fontSize = 12.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customFolderText,
                        onValueChange = { customFolderText = it },
                        singleLine = true,
                        label = { Text("Folder name (or create new)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        engine.memoryRepository.moveConversationToFolder(target.id, customFolderText)
                        folderTarget = null
                    }
                }) { Text("Move") }
            },
            dismissButton = {
                TextButton(onClick = { folderTarget = null }) { Text("Cancel") }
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
