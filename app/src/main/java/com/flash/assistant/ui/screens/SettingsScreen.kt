package com.flash.assistant.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flash.assistant.core.ai.AssistantEngine
import com.flash.assistant.core.flavor.BuildFlavor
import com.flash.assistant.core.flavor.FlavorConfig
import com.flash.assistant.core.license.LicenseManager
import com.flash.assistant.core.personality.Personality
import com.flash.assistant.core.voice.VoiceConfig
import com.flash.assistant.ui.theme.DarkBg
import com.flash.assistant.ui.theme.ElectricPurple
import com.flash.assistant.ui.theme.NeonCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    engine: AssistantEngine,
    licenseManager: LicenseManager
) {
    val context = LocalContext.current
    val settings by engine.memoryRepository.settings.collectAsState()
    val licenseState by licenseManager.licenseState.collectAsState()
    val memories by engine.memoryRepository.memories.collectAsState()

    var keyInput by remember { mutableStateOf("") }
    var activeFlavor by remember { mutableStateOf(FlavorConfig.activeFlavor) }

    var speechRateSlider by remember(settings.speechRate) { mutableFloatStateOf(settings.speechRate) }
    var pitchSlider by remember(settings.pitch) { mutableFloatStateOf(settings.pitch) }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg)
            .testTag("settings_screen")
    ) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = NeonCyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Settings & Voice Engine",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0E0C1C))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Male Voice Configuration (Charon)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.RecordVoiceOver, contentDescription = "Voice", tint = NeonCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gemini Live Voice Configuration",
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Default voice: Charon (Natural, confident, mature masculine tone). Supports English, Hindi, and Hinglish pronunciation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Voice options list
                    VoiceConfig.AVAILABLE_VOICES.forEach { voice ->
                        val isSelected = settings.voiceName.equals(voice.id, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) NeonCyan.copy(alpha = 0.15f) else Color(0xFF191434),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) NeonCyan else Color(0xFF32285E)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    engine.memoryRepository.updateVoice(voice.id)
                                    engine.liveClient.connect(voice.id)
                                    Toast.makeText(context, "Voice set to ${voice.name}", Toast.LENGTH_SHORT).show()
                                }
                                .testTag("voice_option_${voice.id.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${voice.name} (${voice.gender})",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (isSelected) NeonCyan else Color.White
                                        )
                                        if (voice.isDefault) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = ElectricPurple.copy(alpha = 0.3f)
                                            ) {
                                                Text(
                                                    "DEFAULT",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ElectricPurple,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = voice.description,
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }

                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = NeonCyan)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Speech Rate Slider
                    Text(
                        text = "Speech Rate: ${String.format(java.util.Locale.US, "%.2fx", speechRateSlider)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                    Slider(
                        value = speechRateSlider,
                        onValueChange = {
                            speechRateSlider = it
                            engine.memoryRepository.updateSpeechParams(it, pitchSlider)
                        },
                        valueRange = 0.6f..1.6f,
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
                    )

                    // Pitch Slider
                    Text(
                        text = "Pitch: ${String.format(java.util.Locale.US, "%.2fx", pitchSlider)} (Lower for mature masculine)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                    Slider(
                        value = pitchSlider,
                        onValueChange = {
                            pitchSlider = it
                            engine.memoryRepository.updateSpeechParams(speechRateSlider, it)
                        },
                        valueRange = 0.6f..1.4f,
                        colors = SliderDefaults.colors(thumbColor = ElectricPurple, activeTrackColor = ElectricPurple)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            engine.liveClient.speakText("Flash online. Voice verified with masculine Charon tone. Hindi, Hinglish, and English ready.")
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_voice_button")
                    ) {
                        Text("Test Voice Synthesis", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 2. Personality Selection (All 10)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, contentDescription = "Personalities", tint = ElectricPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Assistant Personality",
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Select one of 10 distinct personality models. Supportive Companion (GF_MODE) provides friendly, non-romantic encouragement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Personality.entries.forEach { personality ->
                        val isSelected = settings.personality == personality
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) ElectricPurple.copy(alpha = 0.2f) else Color(0xFF191434),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) ElectricPurple else Color(0xFF32285E)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    engine.memoryRepository.updatePersonality(personality)
                                    engine.liveClient.speakText(personality.sampleGreeting)
                                    Toast.makeText(context, "Personality: ${personality.displayName}", Toast.LENGTH_SHORT).show()
                                }
                                .testTag("personality_${personality.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = personality.icon,
                                        contentDescription = personality.displayName,
                                        tint = if (isSelected) ElectricPurple else Color.LightGray,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = personality.displayName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (isSelected) ElectricPurple else Color.White
                                        )
                                        Text(
                                            text = personality.subtitle,
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = "Active", tint = ElectricPurple)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Build Flavor & Play Store Policy Compliance
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = "Flavor", tint = NeonCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Build Flavor & Restrictions",
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BuildFlavor.entries.forEach { flavor ->
                            val isSelected = activeFlavor == flavor
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) NeonCyan.copy(alpha = 0.15f) else Color(0xFF191434),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) NeonCyan else Color(0xFF32285E)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        activeFlavor = flavor
                                        FlavorConfig.setFlavor(flavor)
                                        Toast.makeText(context, "Switched to ${flavor.displayName}", Toast.LENGTH_SHORT).show()
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = flavor.displayName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (isSelected) NeonCyan else Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (flavor == BuildFlavor.DIRECT) "Deep automation enabled" else "Google Play compliant",
                                        fontSize = 10.sp,
                                        color = Color.LightGray
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Access-Key Licensing & Pro Activation
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Key, contentDescription = "License", tint = ElectricPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Access-Key Licensing",
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (licenseState.isPro) Color(0xFF00382E) else Color(0xFF201B3A),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (licenseState.isPro) Color(0xFF00E5FF) else Color(0xFF382E66)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Current Plan: ${licenseState.planName}",
                                fontWeight = FontWeight.Bold,
                                color = if (licenseState.isPro) Color(0xFF67FFDE) else Color.White,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            licenseState.features.forEach { feature ->
                                Text("• $feature", fontSize = 11.sp, color = Color.LightGray)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        placeholder = { Text("Enter Pro key (e.g. FLASH-PRO-2026)", fontSize = 12.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("license_key_input"),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val result = licenseManager.activateKey(keyInput)
                                if (result.isSuccess) {
                                    Toast.makeText(context, "Pro Activated Successfully!", Toast.LENGTH_SHORT).show()
                                    keyInput = ""
                                } else {
                                    Toast.makeText(context, result.exceptionOrNull()?.message ?: "Invalid Key", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("activate_key_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Activate Key", fontWeight = FontWeight.Bold)
                        }

                        if (licenseState.isPro) {
                            OutlinedButton(
                                onClick = {
                                    licenseManager.deactivate()
                                    Toast.makeText(context, "Deactivated Pro", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Deactivate")
                            }
                        }
                    }
                }
            }

            // 5. Visual Theme & Reduced Motion
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = "Theme", tint = NeonCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Display & Accessibility",
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dark Theme", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Pixel-inspired purple & cyan dark aesthetic", fontSize = 11.sp, color = Color.Gray)
                        }
                        Switch(
                            checked = settings.isDarkTheme,
                            onCheckedChange = { engine.memoryRepository.updateTheme(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan, checkedTrackColor = Color(0xFF004D56))
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Reduced Motion", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Disable heavy rotations and rapid orb animations", fontSize = 11.sp, color = Color.Gray)
                        }
                        Switch(
                            checked = settings.isReducedMotion,
                            onCheckedChange = { engine.memoryRepository.updateReducedMotion(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan, checkedTrackColor = Color(0xFF004D56))
                        )
                    }
                }
            }

            // 6. Memory Store
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storage, contentDescription = "Memory", tint = ElectricPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Stored Assistant Memories",
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    memories.forEach { fact ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF191434),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "[${fact.category}] ${fact.content}",
                                    fontSize = 11.sp,
                                    color = Color.LightGray
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
