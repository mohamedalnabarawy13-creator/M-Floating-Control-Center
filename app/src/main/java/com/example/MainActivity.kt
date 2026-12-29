package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.MainTab
import com.example.ui.MainViewModel
import com.example.ui.screens.AppListsScreen
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingOverlay
import com.example.ui.screens.PermissionsReportScreen
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MFloatingTheme
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RecordingRedContainer
import com.example.ui.theme.SlateCard
import com.example.ui.theme.WarmIvory

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MFloatingTheme {
                MFloatingRoot(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemStatus()
    }
}

@Composable
private fun MFloatingRoot(viewModel: MainViewModel) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val runtime by viewModel.runtime.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val deviceReport by viewModel.deviceReport.collectAsStateWithLifecycle()
    val splitHelperConnected by viewModel.splitHelperConnected.collectAsStateWithLifecycle()
    val splitHelperReady = splitHelperConnected || permissions.splitHelperEnabled
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedListType by viewModel.selectedListType.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val showSystemApps by viewModel.showSystemApps.collectAsStateWithLifecycle()
    val showOnboarding by viewModel.showOnboarding.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var lastSnackbarIsError by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSystemStatus()
        viewModel.showFeedback(
            if (granted) "تم منح إذن الإشعارات بنجاح" else "لم يتم منح إذن الإشعارات",
            isError = !granted
        )
    }

    LaunchedEffect(feedback) {
        feedback?.let {
            lastSnackbarIsError = it.isError
            snackbarHostState.showSnackbar(it.message)
            viewModel.clearFeedback()
        }
    }

    // Back navigation returns to Home tab from secondary tabs or dismisses onboarding
    if (showOnboarding) {
        BackHandler { viewModel.dismissOnboarding() }
    } else if (selectedTab != MainTab.HOME) {
        BackHandler { viewModel.selectTab(MainTab.HOME) }
    }

    val navItems = remember {
        listOf(
            Triple(MainTab.HOME, Icons.Rounded.Home, Icons.Outlined.Home),
            Triple(MainTab.LISTS, Icons.Rounded.Apps, Icons.Outlined.Apps),
            Triple(MainTab.CUSTOMIZE, Icons.Rounded.Tune, Icons.Outlined.Tune),
            Triple(MainTab.SYSTEM, Icons.Rounded.Shield, Icons.Outlined.Shield)
        )
    }

    if (showOnboarding) {
        OnboardingOverlay(
            permissions = permissions,
            triggerCount = config.triggerApps.size,
            panelCount = config.panelApps.size,
            onGoPermissions = {
                viewModel.dismissOnboarding()
                viewModel.selectTab(MainTab.SYSTEM)
            },
            onGoList = { listType ->
                viewModel.dismissOnboarding()
                viewModel.selectListType(listType)
                viewModel.selectTab(MainTab.LISTS)
            },
            onComplete = { viewModel.dismissOnboarding() }
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (lastSnackbarIsError) RecordingRedContainer else SlateCard,
                        contentColor = WarmIvory
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = GraphiteSurface,
                        tonalElevation = 4.dp
                    ) {
                        navItems.forEach { (tab, selectedIcon, unselectedIcon) ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selectedIcon else unselectedIcon,
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.labelAr,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrightGold,
                                    selectedTextColor = BrightGold,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = MutedSlate
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = GraphiteSurface
                    ) {
                        navItems.forEach { (tab, selectedIcon, unselectedIcon) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selectedIcon else unselectedIcon,
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = BrightGold,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = MutedSlate
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                    ) {
                        AnimatedContent(
                            targetState = selectedTab,
                            label = "tab_content"
                        ) { tab ->
                            when (tab) {
                                MainTab.HOME -> HomeScreen(
                                    config = config,
                                    runtime = runtime,
                                    permissions = permissions,
                                    deviceReport = deviceReport,
                                    splitHelperReady = splitHelperReady,
                                    installedApps = installedApps,
                                    onToggleService = viewModel::toggleOverlayService,
                                    onOpenPanel = viewModel::openFloatingPanel,
                                    onOpenSplitHelperSettings = viewModel::openSplitHelperSettings,
                                    onToggleRecording = viewModel::toggleScreenRecording,
                                    onLockScreen = viewModel::lockScreen,
                                    onOpenList = { listType ->
                                        viewModel.selectListType(listType)
                                        viewModel.selectTab(MainTab.LISTS)
                                    },
                                    onOpenPermissions = { viewModel.selectTab(MainTab.SYSTEM) },
                                    onOpenOnboarding = viewModel::openOnboarding,
                                    onLaunchApp = { pkg, label -> viewModel.launchNativeApp(pkg, label) },
                                    onRemoveSession = viewModel::removeSession,
                                    onMinimizeAllSessions = viewModel::minimizeAllSessions,
                                    onClearAllSessions = viewModel::clearAllSessions
                                )

                                MainTab.LISTS -> AppListsScreen(
                                    config = config,
                                    selectedListType = selectedListType,
                                    installedApps = installedApps,
                                    isLoadingApps = isLoadingApps,
                                    searchQuery = searchQuery,
                                    showSystemApps = showSystemApps,
                                    onSelectListType = viewModel::selectListType,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onToggleSystemApps = viewModel::setShowSystemApps,
                                    onToggleApp = viewModel::toggleApp,
                                    onMoveApp = viewModel::moveApp,
                                    onMoveAppToTop = viewModel::moveAppToTop,
                                    onRemoveApp = viewModel::removeApp,
                                    onClearList = viewModel::clearList,
                                    onRefreshApps = viewModel::refreshApps
                                )

                                MainTab.CUSTOMIZE -> CustomizeScreen(
                                    config = config,
                                    isRecording = runtime.isRecording,
                                    onUpdateConfig = viewModel::updateConfig
                                )

                                MainTab.SYSTEM -> PermissionsReportScreen(
                                    permissions = permissions,
                                    deviceReport = deviceReport,
                                    splitHelperReady = splitHelperReady,
                                    onOpenSplitHelperSettings = viewModel::openSplitHelperSettings,
                                    onRequestNotificationRuntime = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.refreshSystemStatus()
                                        }
                                    },
                                    onRefreshStatus = viewModel::refreshSystemStatus,
                                    onTestLaunchApp = { pkg, label, preset ->
                                        viewModel.testTargetApp(pkg, label, preset)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
