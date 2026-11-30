package com.flash.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flash.assistant.core.firebase.configureAppCheck
import com.flash.assistant.ui.components.ConfirmationDialog
import com.flash.assistant.ui.screens.ChatScreen
import com.flash.assistant.ui.screens.HomeScreen
import com.flash.assistant.ui.screens.SettingsScreen
import com.flash.assistant.ui.theme.FlashTheme
import com.flash.assistant.ui.theme.HoloBlue
import com.flash.assistant.ui.theme.HoloCyan

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Firebase & App Check immediately in MainActivity.onCreate() before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )

        val app = application as FlashApplication

        setContent {
            val settings by app.memoryRepository.settings.collectAsStateWithLifecycle()
            val pendingConfirmation by app.assistantEngine.pendingConfirmation.collectAsStateWithLifecycle()

            LaunchedEffect(settings.isDarkTheme) {
                if (settings.isDarkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
                        navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.Transparent.toArgb(), Color(0xFF0F172A).toArgb()),
                        navigationBarStyle = SystemBarStyle.light(Color.Transparent.toArgb(), Color(0xFF0F172A).toArgb())
                    )
                }
            }

            FlashTheme(
                darkTheme = settings.isDarkTheme,
                dynamicColor = settings.isDynamicColor
            ) {
                MainAppScaffold(
                    app = app,
                    isDarkTheme = settings.isDarkTheme
                )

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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainAppScaffold(
    app: FlashApplication,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    var selectedScreenIndex by rememberSaveable { mutableIntStateOf(0) }
    val isImeVisible = WindowInsets.isImeVisible

    BackHandler(enabled = selectedScreenIndex != 0) {
        selectedScreenIndex = 0
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Handled on mic tap */ }
    )

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val navContainerColor = if (isDarkTheme) Color(0xEB070B17) else Color(0xF0FFFFFF)
    val navBorderColor = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.08f)
    val indicatorColor = if (isDarkTheme) HoloBlue.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer
    val selectedColor = if (isDarkTheme) HoloCyan else MaterialTheme.colorScheme.primary
    val unselectedColor = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = selectedColor,
        selectedTextColor = selectedColor,
        indicatorColor = indicatorColor,
        unselectedIconColor = unselectedColor,
        unselectedTextColor = unselectedColor
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        bottomBar = {
            // Hide bottom navigation whenever soft keyboard is open so it never covers or crowds the input box
            if (!isImeVisible) {
                Column {
                    HorizontalDivider(thickness = 0.8.dp, color = navBorderColor)
                    NavigationBar(
                        containerColor = navContainerColor,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars,
                        modifier = Modifier.testTag("main_bottom_nav")
                    ) {
                        NavigationBarItem(
                            selected = selectedScreenIndex == 0,
                            onClick = { selectedScreenIndex = 0 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = "Assistant",
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "Flash",
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedScreenIndex == 0) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = itemColors,
                            modifier = Modifier.testTag("nav_item_home")
                        )

                        NavigationBarItem(
                            selected = selectedScreenIndex == 1,
                            onClick = { selectedScreenIndex = 1 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.ChatBubble,
                                    contentDescription = "Chat",
                                    modifier = Modifier.size(21.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "Chat",
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedScreenIndex == 1) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = itemColors,
                            modifier = Modifier.testTag("nav_item_chat")
                        )

                        NavigationBarItem(
                            selected = selectedScreenIndex == 2,
                            onClick = { selectedScreenIndex = 2 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    modifier = Modifier.size(21.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "Settings",
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedScreenIndex == 2) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = itemColors,
                            modifier = Modifier.testTag("nav_item_settings")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            when (selectedScreenIndex) {
                0 -> HomeScreen(
                    engine = app.assistantEngine,
                    onOpenChat = { selectedScreenIndex = 1 }
                )
                1 -> ChatScreen(
                    engine = app.assistantEngine
                )
                2 -> SettingsScreen(
                    engine = app.assistantEngine,
                    licenseManager = app.licenseManager
                )
            }
        }
    }
}
