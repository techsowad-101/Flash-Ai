package com.flash.assistant.ui.screens

import android.content.Context
import android.media.AudioManager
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.Wifi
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
import com.flash.assistant.core.phone.PhoneAction
import com.flash.assistant.service.FlashAccessibilityService
import com.flash.assistant.ui.theme.DarkBg
import com.flash.assistant.ui.theme.ElectricPurple
import com.flash.assistant.ui.theme.NeonCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneControlScreen(
    engine: AssistantEngine
) {
    val context = LocalContext.current
    val isAccessActive by FlashAccessibilityService.isServiceActive.collectAsState()
    val isFlashlightOn by engine.phoneController.isFlashlightOn.collectAsState()
    val lastResult by engine.lastActionResult.collectAsState()

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxMediaVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
    val currentMediaVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8
    var volumeSlider by remember { mutableFloatStateOf(currentMediaVol.toFloat() / maxMediaVol.toFloat()) }

    var tapQuery by remember { mutableStateOf("") }
    var typeText by remember { mutableStateOf("") }
    var screenContentResult by remember { mutableStateOf<String?>(null) }

    // Communication forms
    var callNumber by remember { mutableStateOf("") }
    var callName by remember { mutableStateOf("") }
    var smsNumber by remember { mutableStateOf("") }
    var smsMsg by remember { mutableStateOf("") }
    var waNumber by remember { mutableStateOf("") }
    var waMsg by remember { mutableStateOf("") }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg)
            .testTag("phone_control_screen")
    ) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PhoneAndroid,
                        contentDescription = "Phone Control",
                        tint = NeonCyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Device Control Center",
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
            // 1. Accessibility Service Status Banner
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isAccessActive) Color(0xFF002E24) else Color(0xFF2E1C00)
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isAccessActive) Color(0xFF00E5FF) else Color(0xFFFFB74D)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("accessibility_status_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessibilityNew,
                            contentDescription = "Accessibility",
                            tint = if (isAccessActive) NeonCyan else Color(0xFFFFB74D),
                            modifier = Modifier.size(32.dp)
                        )
                        Column {
                            Text(
                                text = if (isAccessActive) "Accessibility Service Active" else "Accessibility Permission Required",
                                fontWeight = FontWeight.Bold,
                                color = if (isAccessActive) Color(0xFF67FFDE) else Color(0xFFFFD54F),
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (isAccessActive)
                                    "Flash can navigate, read screen & tap controls."
                                else
                                    "Required for Back, Home, Recents, and screen reading.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFC0BACF)
                            )
                        }
                    }

                    if (!isAccessActive) {
                        Button(
                            onClick = { engine.processUserInput("open accessibility settings") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB74D), contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("enable_accessibility_button")
                        ) {
                            Text("Enable", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            // 2. System Navigation Pad
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "System Navigation",
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { engine.processUserInput("go back") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nav_back_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NeonCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Back")
                        }

                        Button(
                            onClick = { engine.processUserInput("go home") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nav_home_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Home, contentDescription = "Home")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Home", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { engine.processUserInput("recent apps") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nav_recents_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "Recents", tint = ElectricPurple)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Recents")
                        }
                    }
                }
            }

            // 3. Hardware Toggles & Sliders
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Hardware Controls",
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan,
                        fontSize = 15.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Flashlight & Battery Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isFlashlightOn) NeonCyan.copy(alpha = 0.2f) else Color(0xFF1B1638),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isFlashlightOn) NeonCyan else Color(0xFF382F66)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { engine.phoneController.toggleFlashlight(!isFlashlightOn) }
                                .testTag("flashlight_toggle_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FlashlightOn,
                                    contentDescription = "Flashlight",
                                    tint = if (isFlashlightOn) NeonCyan else Color.Gray
                                )
                                Column {
                                    Text("Flashlight", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        text = if (isFlashlightOn) "ON" else "OFF",
                                        color = if (isFlashlightOn) NeonCyan else Color.Gray,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF1B1638),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF382F66)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { engine.processUserInput("check battery") }
                                .testTag("battery_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BatteryChargingFull,
                                    contentDescription = "Battery",
                                    tint = ElectricPurple
                                )
                                Column {
                                    Text("Battery", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Check Status", color = ElectricPurple, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Media Volume Slider
                    Text(
                        text = "Media Volume: ${(volumeSlider * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.LightGray
                    )
                    Slider(
                        value = volumeSlider,
                        onValueChange = {
                            volumeSlider = it
                            engine.phoneController.executeAction(
                                PhoneAction.AdjustVolume(levelPercent = (it * 100).toInt())
                            ) {}
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan,
                            inactiveTrackColor = Color(0xFF2E2452)
                        ),
                        modifier = Modifier.testTag("volume_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = {
                                engine.phoneController.executeAction(PhoneAction.AdjustVolume(delta = -1)) {}
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Volume Down")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Vol -")
                        }

                        OutlinedButton(
                            onClick = {
                                engine.phoneController.executeAction(PhoneAction.AdjustVolume(delta = 1)) {}
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume Up")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Vol +")
                        }
                    }
                }
            }

            // 4. Screen Inspector & Touch Automation
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Screen Reading & Touch Interaction",
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan,
                        fontSize = 15.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            val service = FlashAccessibilityService.getInstance()
                            screenContentResult = service?.readVisibleContent()
                                ?: "Accessibility permission not enabled. Tap Enable button at top."
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("read_screen_button")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = "Read")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Read Visible Screen Content")
                    }

                    if (screenContentResult != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1B1638),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF382F66)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = screenContentResult ?: "",
                                fontSize = 12.sp,
                                color = Color(0xFFE2DCF2),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Tap element test
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = tapQuery,
                            onValueChange = { tapQuery = it },
                            placeholder = { Text("Button text to tap...", fontSize = 13.sp) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tap_element_input"),
                            shape = RoundedCornerShape(16.dp),
                            singleLine = true
                        )

                        Button(
                            onClick = {
                                if (tapQuery.isNotBlank()) {
                                    engine.processUserInput("tap $tapQuery")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                            modifier = Modifier.testTag("tap_button_action")
                        ) {
                            Text("Tap", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Scroll controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { engine.processUserInput("scroll up") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Scroll Up")
                        }
                        OutlinedButton(
                            onClick = { engine.processUserInput("scroll down") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Scroll Down")
                        }
                    }
                }
            }

            // 5. Communications Test Center (with Confirmation Dialog)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Phone Calls, SMS & WhatsApp",
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Safety Guaranteed: Flash always requests your explicit confirmation before dialing or sending.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Call Composer
                    Text("Initiate Phone Call", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ElectricPurple)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = callName,
                            onValueChange = { callName = it },
                            placeholder = { Text("Contact Name", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = callNumber,
                            onValueChange = { callNumber = it },
                            placeholder = { Text("Phone Number", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = {
                                val name = if (callName.isBlank()) "Contact" else callName
                                engine.processUserInput("call $name $callNumber")
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                            modifier = Modifier.testTag("trigger_call_button")
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Call")
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // SMS Composer
                    Text("Prepare SMS", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ElectricPurple)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = smsNumber,
                            onValueChange = { smsNumber = it },
                            placeholder = { Text("Recipient", fontSize = 12.sp) },
                            modifier = Modifier.weight(0.45f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = smsMsg,
                            onValueChange = { smsMsg = it },
                            placeholder = { Text("Message text...", fontSize = 12.sp) },
                            modifier = Modifier.weight(0.55f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = {
                                engine.processUserInput("send sms to $smsNumber $smsMsg")
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                            modifier = Modifier.testTag("trigger_sms_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "SMS")
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // WhatsApp Composer
                    Text("Prepare WhatsApp", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ElectricPurple)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = waNumber,
                            onValueChange = { waNumber = it },
                            placeholder = { Text("Phone or Name", fontSize = 12.sp) },
                            modifier = Modifier.weight(0.45f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = waMsg,
                            onValueChange = { waMsg = it },
                            placeholder = { Text("WhatsApp message...", fontSize = 12.sp) },
                            modifier = Modifier.weight(0.55f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = {
                                engine.processUserInput("send whatsapp to $waNumber $waMsg")
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color.Black),
                            modifier = Modifier.testTag("trigger_whatsapp_button")
                        ) {
                            Text("WA", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 6. Quick Settings Shortcuts
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "System Settings Shortcuts",
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingShortcutChip(Icons.Default.Wifi, "Wi-Fi") { engine.processUserInput("open wifi settings") }
                        SettingShortcutChip(Icons.Default.Bluetooth, "BT") { engine.processUserInput("open bluetooth settings") }
                        SettingShortcutChip(Icons.Default.LocationOn, "GPS") { engine.processUserInput("open location settings") }
                        SettingShortcutChip(Icons.Default.Settings, "All") { engine.processUserInput("open settings") }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun SettingShortcutChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1B1638),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF32275E)),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = NeonCyan, modifier = Modifier.size(16.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.White)
        }
    }
}
