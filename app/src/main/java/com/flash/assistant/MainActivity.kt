package com.flash.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.flash.assistant.ui.components.ConfirmationDialog
import com.flash.assistant.ui.components.Splash3DView
import com.flash.assistant.ui.screens.ChatScreen
import com.flash.assistant.ui.screens.HomeScreen
import com.flash.assistant.ui.screens.PhoneControlScreen
import com.flash.assistant.ui.screens.SettingsScreen
import com.flash.assistant.ui.screens.WebsiteForgeScreen
import com.flash.assistant.ui.theme.ElectricPurple
import com.flash.assistant.ui.theme.FlashTheme
import com.flash.assistant.ui.theme.NeonCyan

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FlashApplication

        setContent {
            val settings by app.memoryRepository.settings.collectAsState()
            val pendingConfirmation by app.assistantEngine.pendingConfirmation.collectAsState()

            FlashTheme(
                darkTheme = settings.isDarkTheme,
                dynamicColor = settings.isDynamicColor
            ) {
                var showSplash by remember { mutableStateOf(true) }

                if (showSplash) {
                    Splash3DView(
                        onSplashFinished = { showSplash = false }
                    )
                } else {
                    MainAppScaffold(app = app)

                    // Global confirmation dialog for sensitive phone actions (calls, SMS, WhatsApp)
                    pendingConfirmation?.let { pending ->
                        ConfirmationDialog(
                            pending = pending,
                            onConfirm = { app.assistantEngine.confirmPendingAction() },
                            onDismiss = { app.assistantEngine.cancelPendingAction() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MainAppScaffold(app: FlashApplication) {
    val context = LocalContext.current
    var selectedScreenIndex by remember { mutableIntStateOf(0) }
    var forgePrompt by remember { mutableStateOf<String?>(null) }

    // Audio permission request for full-duplex Gemini Live voice
    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) {
                app.liveClient.startAudioInput()
            }
        }
    )

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF090715),
                tonalElevation = 8.dp,
                modifier = Modifier.testTag("main_bottom_nav")
            ) {
                NavigationBarItem(
                    selected = selectedScreenIndex == 0,
                    onClick = { selectedScreenIndex = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home", modifier = Modifier.size(22.dp)) },
                    label = { Text("Home", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFF05050A),
                        indicatorColor = NeonCyan,
                        unselectedIconColor = Color.LightGray,
                        unselectedTextColor = Color.LightGray
                    ),
                    modifier = Modifier.testTag("nav_item_home")
                )

                NavigationBarItem(
                    selected = selectedScreenIndex == 1,
                    onClick = { selectedScreenIndex = 1 },
                    icon = { Icon(Icons.Default.ChatBubble, contentDescription = "Chat", modifier = Modifier.size(22.dp)) },
                    label = { Text("Chat", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFF05050A),
                        indicatorColor = NeonCyan,
                        unselectedIconColor = Color.LightGray,
                        unselectedTextColor = Color.LightGray
                    ),
                    modifier = Modifier.testTag("nav_item_chat")
                )

                NavigationBarItem(
                    selected = selectedScreenIndex == 2,
                    onClick = { selectedScreenIndex = 2 },
                    icon = { Icon(Icons.Default.PhoneAndroid, contentDescription = "Device Control", modifier = Modifier.size(22.dp)) },
                    label = { Text("Phone", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFF05050A),
                        indicatorColor = NeonCyan,
                        unselectedIconColor = Color.LightGray,
                        unselectedTextColor = Color.LightGray
                    ),
                    modifier = Modifier.testTag("nav_item_phone")
                )

                NavigationBarItem(
                    selected = selectedScreenIndex == 3,
                    onClick = { selectedScreenIndex = 3 },
                    icon = { Icon(Icons.Default.Code, contentDescription = "Website Forge", modifier = Modifier.size(22.dp)) },
                    label = { Text("Forge", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        indicatorColor = ElectricPurple,
                        unselectedIconColor = Color.LightGray,
                        unselectedTextColor = Color.LightGray
                    ),
                    modifier = Modifier.testTag("nav_item_forge")
                )

                NavigationBarItem(
                    selected = selectedScreenIndex == 4,
                    onClick = { selectedScreenIndex = 4 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings", modifier = Modifier.size(22.dp)) },
                    label = { Text("Settings", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFF05050A),
                        indicatorColor = NeonCyan,
                        unselectedIconColor = Color.LightGray,
                        unselectedTextColor = Color.LightGray
                    ),
                    modifier = Modifier.testTag("nav_item_settings")
                )
            }
        }
    ) { innerPadding ->
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedScreenIndex) {
                0 -> HomeScreen(
                    engine = app.assistantEngine,
                    licenseManager = app.licenseManager,
                    onNavigateToForge = { prompt ->
                        forgePrompt = prompt
                        selectedScreenIndex = 3
                    },
                    onNavigateToPhoneControl = { selectedScreenIndex = 2 },
                    onNavigateToSettings = { selectedScreenIndex = 4 }
                )
                1 -> ChatScreen(
                    engine = app.assistantEngine,
                    onNavigateToForge = { prompt ->
                        forgePrompt = prompt
                        selectedScreenIndex = 3
                    }
                )
                2 -> PhoneControlScreen(
                    engine = app.assistantEngine
                )
                3 -> WebsiteForgeScreen(
                    initialPrompt = forgePrompt
                )
                4 -> SettingsScreen(
                    engine = app.assistantEngine,
                    licenseManager = app.licenseManager
                )
            }
        }
    }
}
