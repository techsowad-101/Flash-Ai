package com.flash.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flash.assistant.core.ai.AssistantEngine
import com.flash.assistant.core.brand.AssistantBrand
import com.flash.assistant.core.flavor.FlavorConfig
import com.flash.assistant.core.license.LicenseManager
import com.flash.assistant.core.phone.PhoneAction
import com.flash.assistant.core.voice.LiveClientState
import com.flash.assistant.service.FlashAccessibilityService
import com.flash.assistant.ui.components.EdgeGlowEffect
import com.flash.assistant.ui.components.OrbVisualizer3D
import com.flash.assistant.ui.theme.DarkBg
import com.flash.assistant.ui.theme.ElectricPurple
import com.flash.assistant.ui.theme.NeonCyan

data class QuickActionItem(
    val title: String,
    val icon: ImageVector,
    val action: PhoneAction
)

@Composable
fun HomeScreen(
    engine: AssistantEngine,
    licenseManager: LicenseManager,
    onNavigateToForge: (String?) -> Unit,
    onNavigateToPhoneControl: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val liveState by engine.liveClient.state.collectAsState()
    val amplitude by engine.liveClient.amplitude.collectAsState()
    val settings by engine.memoryRepository.settings.collectAsState()
    val licenseState by licenseManager.licenseState.collectAsState()
    val isFlashlightOn by engine.phoneController.isFlashlightOn.collectAsState()
    val isAccessConnected by FlashAccessibilityService.isServiceActive.collectAsState()
    val lastResult by engine.lastActionResult.collectAsState()

    var textInput by remember { mutableStateOf("") }

    val quickActions = remember(isFlashlightOn) {
        listOf(
            QuickActionItem(
                title = if (isFlashlightOn) "Flashlight Off" else "Flashlight On",
                icon = Icons.Default.FlashlightOn,
                action = PhoneAction.ToggleFlashlight(!isFlashlightOn)
            ),
            QuickActionItem(
                title = "Read Screen",
                icon = Icons.Default.Visibility,
                action = PhoneAction.ReadScreen
            ),
            QuickActionItem(
                title = "Battery",
                icon = Icons.Default.BatteryChargingFull,
                action = PhoneAction.CheckBattery
            ),
            QuickActionItem(
                title = "Phone Pad",
                icon = Icons.Default.PhoneAndroid,
                action = PhoneAction.OpenSettings("all")
            ),
            QuickActionItem(
                title = "Forge Website",
                icon = Icons.Default.Code,
                action = PhoneAction.LaunchWebsiteForge("Neon Cyber Portfolio")
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DarkBg, Color(0xFF100D22), DarkBg)
                )
            )
            .testTag("home_screen")
    ) {
        // Ambient Edge Glow
        EdgeGlowEffect(
            state = liveState,
            isReducedMotion = settings.isReducedMotion
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Top Bar with Branding & Status Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = AssistantBrand.FULL_NAME,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = NeonCyan,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (licenseState.isPro) ElectricPurple.copy(alpha = 0.25f) else Color.DarkGray.copy(alpha = 0.4f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (licenseState.isPro) ElectricPurple else Color.Gray
                            )
                        ) {
                            Text(
                                text = if (licenseState.isPro) "PRO" else "FREE",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (licenseState.isPro) ElectricPurple else Color.LightGray
                            )
                        }
                    }
                    Text(
                        text = AssistantBrand.TAGLINE,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricPurple
                    )
                }

                // Personality badge (clickable to switch in settings)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.clickable { onNavigateToSettings() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = settings.personality.icon,
                            contentDescription = "Personality",
                            tint = NeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = settings.personality.displayName.take(14),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Status Notice / Accessibility Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Voice indicator
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF141028),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E2452))
                ) {
                    Text(
                        text = "Voice: ${settings.voiceName} (Mature Male)",
                        fontSize = 11.sp,
                        color = NeonCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Accessibility Status Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isAccessConnected) Color(0xFF00382E) else Color(0xFF381F00),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isAccessConnected) Color(0xFF00E5FF) else Color(0xFFFFB74D)
                    ),
                    modifier = Modifier.clickable { onNavigateToPhoneControl() }
                ) {
                    Text(
                        text = if (isAccessConnected) "Accessibility: Active" else "Phone Control: Tap to Enable",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAccessConnected) Color(0xFF67FFDE) else Color(0xFFFFD54F),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.1f))

            // 3. Central 3D Cybernetic Orb Visualizer
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                OrbVisualizer3D(
                    amplitude = amplitude,
                    state = liveState,
                    isReducedMotion = settings.isReducedMotion,
                    orbSize = 250.dp
                )
            }

            // Live state subtitle
            Text(
                text = when (liveState) {
                    LiveClientState.SPEAKING -> "Flash is speaking (Charon voice)..."
                    LiveClientState.THINKING -> "Flash is processing..."
                    LiveClientState.LISTENING -> "Flash is listening. Speak hands-free or tap mic."
                    LiveClientState.CONNECTING -> "Connecting Gemini Live duplex audio..."
                    LiveClientState.CONNECTED -> "Duplex audio online."
                    LiveClientState.ERROR -> "Connection error. Retrying fallback..."
                    LiveClientState.DISCONNECTED -> "Tap Mic to activate Gemini Live"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (liveState == LiveClientState.SPEAKING) NeonCyan else Color(0xFFB5B0CD),
                fontWeight = FontWeight.Medium
            )

            // Last action feedback notice
            if (!lastResult.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF17122C)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "⚡ $lastResult",
                        fontSize = 12.sp,
                        color = Color(0xFFE4D9FF),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.15f))

            // 4. Quick Action Chips
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(quickActions) { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF141029),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                        modifier = Modifier
                            .clickable {
                                if (item.action is PhoneAction.LaunchWebsiteForge) {
                                    onNavigateToForge("Neon Cyber Portfolio")
                                } else {
                                    engine.processUserInput(item.title)
                                }
                            }
                            .testTag("quick_action_${item.title.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5. Text Input & Mic Control Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = { Text("Ask Flash or command phone...", fontSize = 14.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color(0xFF332A5E),
                        focusedContainerColor = Color(0xFF120E26),
                        unfocusedContainerColor = Color(0xFF120E26)
                    ),
                    singleLine = true,
                    trailingIcon = {
                        if (textInput.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val query = textInput
                                    textInput = ""
                                    engine.processUserInput(query) { forgePrompt ->
                                        onNavigateToForge(forgePrompt)
                                    }
                                },
                                modifier = Modifier.testTag("send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = NeonCyan
                                )
                            }
                        }
                    }
                )

                // Large Glowing Mic Toggle Button
                val isMicActive = liveState == LiveClientState.LISTENING || liveState == LiveClientState.SPEAKING
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(
                            elevation = if (isMicActive) 16.dp else 4.dp,
                            shape = CircleShape,
                            ambientColor = NeonCyan,
                            spotColor = NeonCyan
                        )
                        .clip(CircleShape)
                        .background(
                            if (isMicActive) {
                                Brush.linearGradient(listOf(NeonCyan, ElectricPurple))
                            } else {
                                Brush.linearGradient(listOf(Color(0xFF211942), Color(0xFF15102C)))
                            }
                        )
                        .border(
                            width = 2.dp,
                            color = if (isMicActive) NeonCyan else Color(0xFF453877),
                            shape = CircleShape
                        )
                        .clickable {
                            if (isMicActive) {
                                engine.liveClient.disconnect()
                            } else {
                                engine.liveClient.connect(settings.voiceName)
                            }
                        }
                        .testTag("live_mic_toggle_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMicActive) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = "Gemini Live Mic",
                        tint = if (isMicActive) Color(0xFF070512) else NeonCyan,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}
