package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.jarvis.ai.JarvisAiRepository
import com.example.jarvis.appcheck.configureAppCheck
import com.example.jarvis.data.LocalJarvisRepository
import com.example.jarvis.data.SettingsRepository
import com.example.jarvis.notifications.ReminderScheduler
import com.example.jarvis.service.EXTRA_WAKE_TRIGGERED
import com.example.jarvis.ui.screens.AuthScreen
import com.example.jarvis.ui.screens.CoreAssistantScreen
import com.example.jarvis.ui.screens.InstagramStudioScreen
import com.example.jarvis.ui.screens.TasksScreen
import com.example.jarvis.ui.screens.ToolsSettingsScreen
import com.example.jarvis.viewmodel.JarvisUiEvent
import com.example.jarvis.viewmodel.JarvisViewModel
import com.example.jarvis.voice.JarvisVoiceManager
import com.example.jarvis.vpn.SafeBrowsingVpnService
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepBlueContainer
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.SlateCyan
import com.example.ui.theme.VoidBlack

enum class JarvisTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    CORE("core", "Core", Icons.Rounded.RadioButtonChecked, Icons.Outlined.RadioButtonChecked, "nav_core"),
    TASKS("tasks", "Tasks", Icons.Rounded.TaskAlt, Icons.Outlined.TaskAlt, "nav_tasks"),
    STUDIO("studio", "Studio", Icons.Rounded.MovieCreation, Icons.Outlined.MovieCreation, "nav_studio"),
    TOOLS("tools", "Tools", Icons.Rounded.Build, Icons.Outlined.Build, "nav_tools")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI, ViewModels, or Firebase AI calls
        configureAppCheck(this, intent)

        // Create notification channel for reminders
        ReminderScheduler.ensureChannel(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val openedFromWake = intent?.getBooleanExtra(EXTRA_WAKE_TRIGGERED, false) == true

        setContent {
            JarvisTheme {
                JarvisAppRoot(openedFromWake = openedFromWake)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun JarvisAppRoot(openedFromWake: Boolean) {
    val context = LocalContext.current
    val settingsRepo = remember(context) { SettingsRepository(context.applicationContext) }
    var guestModeActive by remember {
        mutableStateOf(settingsRepo.isGuestModeStarted() || openedFromWake)
    }

    if (!guestModeActive) {
        AuthScreen(
            onStartJarvis = {
                settingsRepo.setGuestModeStarted(true)
                guestModeActive = true
            }
        )
    } else {
        JarvisMainShell(
            settingsRepo = settingsRepo,
            onReturnToWelcome = {
                settingsRepo.setGuestModeStarted(false)
                guestModeActive = false
            }
        )
    }
}

@Composable
private fun JarvisMainShell(
    settingsRepo: SettingsRepository,
    onReturnToWelcome: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: JarvisViewModel = viewModel(
        key = "local_guest",
        factory = viewModelFactory {
            initializer {
                JarvisViewModel(
                    appContext = appContext,
                    dataRepo = LocalJarvisRepository(appContext),
                    aiRepo = JarvisAiRepository(),
                    settingsRepo = settingsRepo,
                    voiceManager = JarvisVoiceManager(appContext)
                )
            }
        }
    )

    var selectedTab by remember { mutableStateOf(JarvisTab.CORE) }
    var pendingWakeStartAfterMic by remember { mutableStateOf(false) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            if (pendingWakeStartAfterMic) {
                pendingWakeStartAfterMic = false
                viewModel.setWakeWordEnabled(true)
            } else {
                viewModel.startVoiceCapture()
            }
        } else {
            pendingWakeStartAfterMic = false
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Optional runtime permission handled gracefully */ }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.onVpnPermissionGranted()
        }
    }

    val onToggleWakeWord: (Boolean) -> Unit = { enable ->
        if (!enable) {
            viewModel.setWakeWordEnabled(false)
        } else if (hasMicPermission) {
            viewModel.setWakeWordEnabled(true)
        } else {
            pendingWakeStartAfterMic = true
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val onToggleSafeBrowsing: (Boolean) -> Unit = { enable ->
        if (!enable) {
            viewModel.disableSafeBrowsing()
        } else {
            val prepareIntent = SafeBrowsingVpnService.prepare(context)
            if (prepareIntent != null) {
                vpnPermissionLauncher.launch(prepareIntent)
            } else {
                viewModel.onVpnPermissionGranted()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is JarvisUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                JarvisUiEvent.OpenStudioTab -> selectedTab = JarvisTab.STUDIO
                JarvisUiEvent.OpenCoreTab -> selectedTab = JarvisTab.CORE
            }
        }
    }

    if (selectedTab != JarvisTab.CORE) {
        BackHandler { selectedTab = JarvisTab.CORE }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Scaffold(
                containerColor = DeepNavy,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = PanelNavy,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        JarvisTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ArcCyan,
                                    selectedTextColor = ArcCyan,
                                    indicatorColor = DeepBlueContainer,
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = SlateCyan
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        JarvisTabContent(
                            tab = selectedTab,
                            viewModel = viewModel,
                            hasMicPermission = hasMicPermission,
                            onRequestMicPermission = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onToggleWakeWord = onToggleWakeWord,
                            onToggleSafeBrowsing = onToggleSafeBrowsing,
                            onReturnToWelcome = onReturnToWelcome
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = DeepNavy,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(
                        containerColor = PanelNavy,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        JarvisTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ArcCyan,
                                    selectedTextColor = ArcCyan,
                                    indicatorColor = DeepBlueContainer,
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = SlateCyan
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    JarvisTabContent(
                        tab = selectedTab,
                        viewModel = viewModel,
                        hasMicPermission = hasMicPermission,
                        onRequestMicPermission = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onToggleWakeWord = onToggleWakeWord,
                        onToggleSafeBrowsing = onToggleSafeBrowsing,
                        onReturnToWelcome = onReturnToWelcome
                    )
                }
            }
        }
    }
}

@Composable
private fun JarvisTabContent(
    tab: JarvisTab,
    viewModel: JarvisViewModel,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleSafeBrowsing: (Boolean) -> Unit,
    onReturnToWelcome: () -> Unit
) {
    when (tab) {
        JarvisTab.CORE -> CoreAssistantScreen(
            viewModel = viewModel,
            onRequestMicPermission = onRequestMicPermission,
            hasMicPermission = hasMicPermission,
            onToggleWakeWord = onToggleWakeWord
        )

        JarvisTab.TASKS -> TasksScreen(viewModel = viewModel)

        JarvisTab.STUDIO -> InstagramStudioScreen(viewModel = viewModel)

        JarvisTab.TOOLS -> ToolsSettingsScreen(
            viewModel = viewModel,
            hasMicPermission = hasMicPermission,
            onToggleWakeWord = onToggleWakeWord,
            onToggleSafeBrowsing = onToggleSafeBrowsing,
            onReturnToWelcome = onReturnToWelcome
        )
    }
}
