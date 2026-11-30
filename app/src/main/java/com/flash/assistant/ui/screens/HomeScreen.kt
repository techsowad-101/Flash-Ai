package com.flash.assistant.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flash.assistant.core.ai.AssistantEngine
import com.flash.assistant.core.brand.AssistantBrand
import com.flash.assistant.core.data.AppLanguage
import com.flash.assistant.core.firebase.FirebaseInitManager
import com.flash.assistant.core.voice.LiveClientState
import com.flash.assistant.ui.components.LiquidGlassBackdrop
import com.flash.assistant.ui.components.LiquidGlassOrb
import com.flash.assistant.ui.components.LiquidGlassPanel
import com.flash.assistant.ui.components.LiquidGlassPill
import com.flash.assistant.ui.components.toOrbState
import com.flash.assistant.ui.theme.HoloCyan
import com.flash.assistant.ui.theme.StatusError

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    engine: AssistantEngine,
    onOpenChat: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isImeVisible = WindowInsets.isImeVisible

    val liveState by engine.liveClient.state.collectAsStateWithLifecycle()
    val amplitude by engine.liveClient.amplitude.collectAsStateWithLifecycle()
    val liveCaption by engine.liveClient.liveCaption.collectAsStateWithLifecycle()
    val voiceError by engine.liveClient.lastError.collectAsStateWithLifecycle()
    val lastReply by engine.lastAssistantReply.collectAsStateWithLifecycle()
    val lastEngineError by engine.lastError.collectAsStateWithLifecycle()
    val isProcessing by engine.isProcessing.collectAsStateWithLifecycle()
    val settings by engine.memoryRepository.settings.collectAsStateWithLifecycle()
    val firebaseStatus by FirebaseInitManager.status.collectAsStateWithLifecycle()

    var quickInput by remember { mutableStateOf("") }
    var permissionDeniedPermanently by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedPermanently = false
            engine.liveClient.connect(settings.voiceName)
        } else {
            permissionDeniedPermanently = true
        }
    }

    fun triggerVoiceSession() {
        if (settings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        when (liveState) {
            LiveClientState.LISTENING, LiveClientState.CONNECTING -> {
                engine.liveClient.disconnect()
            }
            LiveClientState.SPEAKING -> {
                engine.liveClient.handleInterruption()
                engine.liveClient.connect(settings.voiceName)
            }
            else -> {
                if (engine.liveClient.hasMicPermission()) {
                    engine.liveClient.connect(settings.voiceName)
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    val isGeminiLiveActive by engine.liveClient.isGeminiLiveActive.collectAsStateWithLifecycle()

    val effectiveOrbState = if (isProcessing && liveState != LiveClientState.SPEAKING) {
        com.flash.assistant.ui.components.OrbVisualState.THINKING
    } else {
        liveState.toOrbState()
    }

    val stateLabel = when {
        isProcessing && liveState != LiveClientState.SPEAKING -> "Thinking..."
        liveState == LiveClientState.LISTENING && isGeminiLiveActive -> "Live voice listening..."
        liveState == LiveClientState.LISTENING -> "Listening..."
        liveState == LiveClientState.CONNECTING -> "Connecting voice..."
        liveState == LiveClientState.SPEAKING && isGeminiLiveActive -> "Live voice speaking..."
        liveState == LiveClientState.SPEAKING -> "Speaking..."
        liveState == LiveClientState.ERROR -> "Voice unavailable"
        else -> if (settings.appLanguage == AppLanguage.BENGALI) "কথা বলতে ট্যাপ করুন" else "Tap orb to speak"
    }

    val displayError = voiceError ?: lastEngineError ?: firebaseStatus.errorMessage

    LiquidGlassBackdrop(isDark = settings.isDarkTheme) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("home_screen"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal Liquid Glass Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = AssistantBrand.NAME,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = 0.5.sp
                )

                LiquidGlassPill(
                    isDark = settings.isDarkTheme,
                    modifier = Modifier.clickable {
                        val next = when (settings.appLanguage) {
                            AppLanguage.AUTO -> AppLanguage.BENGALI
                            AppLanguage.BENGALI -> AppLanguage.ENGLISH
                            AppLanguage.ENGLISH -> AppLanguage.AUTO
                        }
                        engine.memoryRepository.updateLanguage(next)
                    }
                ) {
                    Text(
                        text = when (settings.appLanguage) {
                            AppLanguage.AUTO -> "Auto • EN/বাং"
                            AppLanguage.ENGLISH -> "English"
                            AppLanguage.BENGALI -> "বাংলা"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Floating Live Transcript / Latest Response Glass Pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (isImeVisible) 0.45f else 0.28f),
                contentAlignment = Alignment.Center
            ) {
                val captionText = when {
                    liveState == LiveClientState.LISTENING && liveCaption.isNotBlank() -> liveCaption
                    !lastReply.isNullOrBlank() -> lastReply!!
                    else -> null
                }

                this@Column.AnimatedVisibility(
                    visible = captionText != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    captionText?.let { text ->
                        LiquidGlassPanel(
                            shape = RoundedCornerShape(22.dp),
                            isDark = settings.isDarkTheme,
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .clickable { onOpenChat() }
                        ) {
                            val scroll = rememberScrollState()
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = if (isImeVisible) 3 else 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 11.dp)
                                    .verticalScroll(scroll)
                            )
                        }
                    }
                }
            }

            // Centered AI Orb (scales cleanly when keyboard is open so input stays visible)
            Box(
                modifier = Modifier.weight(if (isImeVisible) 0.55f else 0.44f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LiquidGlassOrb(
                        orbState = effectiveOrbState,
                        amplitude = amplitude,
                        isReducedMotion = settings.isReducedMotion,
                        orbSize = if (isImeVisible) 118.dp else 236.dp,
                        onClick = { triggerVoiceSession() }
                    )

                    if (!isImeVisible) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stateLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (liveState == LiveClientState.ERROR) StatusError else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Error / Permission Prompt Area with Retry option (never silent)
            if (!displayError.isNullOrBlank() || permissionDeniedPermanently) {
                LiquidGlassPanel(
                    shape = RoundedCornerShape(16.dp),
                    isDark = settings.isDarkTheme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (permissionDeniedPermanently) {
                                "Microphone permission is required for voice."
                            } else {
                                displayError.orEmpty()
                            },
                            fontSize = 12.sp,
                            color = StatusError,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        if (permissionDeniedPermanently) {
                            Button(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    context.startActivity(intent)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Grant", fontSize = 12.sp)
                            }
                        } else {
                            Button(
                                onClick = { engine.retryVoiceConnection() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("voice_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Retry",
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Retry", fontSize = 12.sp)
                            }
                            IconButton(
                                onClick = { engine.clearError() },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss error",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            } else if (!isImeVisible) {
                Spacer(modifier = Modifier.weight(0.06f))
            }

            // Rounded Multiline Liquid Glass Input + Voice Button
            LiquidGlassPanel(
                shape = RoundedCornerShape(28.dp),
                isDark = settings.isDarkTheme,
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .animateContentSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    TextField(
                        value = quickInput,
                        onValueChange = { quickInput = it },
                        placeholder = {
                            Text(
                                text = if (settings.appLanguage == AppLanguage.BENGALI) "ফ্ল্যাশকে জিজ্ঞাসা করুন..." else "Ask Flash anything...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 15.sp
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        singleLine = false,
                        minLines = 1,
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_input_field")
                    )

                    if (quickInput.isNotBlank()) {
                        IconButton(
                            onClick = {
                                val text = quickInput
                                quickInput = ""
                                engine.processUserInput(text, isVoiceInput = false)
                                onOpenChat()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        val isActiveVoice = liveState == LiveClientState.LISTENING ||
                            liveState == LiveClientState.CONNECTING ||
                            liveState == LiveClientState.SPEAKING

                        Surface(
                            shape = CircleShape,
                            color = if (isActiveVoice) HoloCyan.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { triggerVoiceSession() }
                                .testTag("live_mic_toggle_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when (liveState) {
                                        LiveClientState.LISTENING -> Icons.Default.GraphicEq
                                        LiveClientState.SPEAKING -> Icons.Default.Stop
                                        else -> Icons.Default.Mic
                                    },
                                    contentDescription = "Voice toggle",
                                    tint = if (isActiveVoice) HoloCyan else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
