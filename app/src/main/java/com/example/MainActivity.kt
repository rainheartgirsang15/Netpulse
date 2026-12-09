package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.ServerTargetEntity
import com.example.network.DeviceNetworkDiscovery
import com.example.ui.components.AddEditServerSheet
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DiscoveryScreen
import com.example.ui.screens.ServerDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NetPulseTheme
import com.example.ui.viewmodel.MonitorViewModel

object Routes {
    const val DASHBOARD = "dashboard"
    const val DISCOVERY = "discovery"
    const val ALERTS = "alerts"
    const val SETTINGS = "settings"
    const val DETAIL = "server_detail/{serverId}"

    fun detail(serverId: Long): String = "server_detail/$serverId"
}

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val topLevelTabs = listOf(
    TopLevelTab(
        route = Routes.DASHBOARD,
        labelRes = R.string.nav_monitor,
        selectedIcon = Icons.Filled.MonitorHeart,
        unselectedIcon = Icons.Outlined.MonitorHeart,
        tag = "nav_monitor"
    ),
    TopLevelTab(
        route = Routes.DISCOVERY,
        labelRes = R.string.nav_discovery,
        selectedIcon = Icons.Filled.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        tag = "nav_discovery"
    ),
    TopLevelTab(
        route = Routes.ALERTS,
        labelRes = R.string.nav_alerts,
        selectedIcon = Icons.Filled.Notifications,
        unselectedIcon = Icons.Outlined.Notifications,
        tag = "nav_alerts"
    ),
    TopLevelTab(
        route = Routes.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        tag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as NetPulseApplication
        val initialServerId = intent?.getLongExtra("server_id", -1L) ?: -1L
        val sharedUrl = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            DeviceNetworkDiscovery.extractFirstUrl(intent.getStringExtra(Intent.EXTRA_TEXT))
        } else {
            null
        }

        setContent {
            val viewModel: MonitorViewModel = viewModel(
                factory = MonitorViewModel.provideFactory(app.container)
            )
            NetPulseApp(
                viewModel = viewModel,
                initialServerId = initialServerId,
                initialSharedUrl = sharedUrl
            )
        }
    }
}

@Composable
fun NetPulseApp(
    viewModel: MonitorViewModel,
    initialServerId: Long,
    initialSharedUrl: String?
) {
    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val discoveryState by viewModel.discoveryState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    var showServerSheet by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<ServerTargetEntity?>(null) }
    var prefillName by remember { mutableStateOf("") }
    var prefillAddress by remember { mutableStateOf("") }

    LaunchedEffect(initialServerId) {
        if (initialServerId > 0L) {
            navController.navigate(Routes.detail(initialServerId))
        }
    }

    LaunchedEffect(initialSharedUrl) {
        if (!initialSharedUrl.isNullOrBlank()) {
            editingServer = null
            prefillName = ""
            prefillAddress = initialSharedUrl
            showServerSheet = true
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val monitoredAddresses = remember(state.allServers) {
        state.allServers.map { it.server.address.trim().lowercase() }.toSet()
    }

    val isTopLevel = currentRoute in setOf(
        Routes.DASHBOARD,
        Routes.DISCOVERY,
        Routes.ALERTS,
        Routes.SETTINGS
    )

    NetPulseTheme(themeMode = state.settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (currentRoute == Routes.DASHBOARD) {
                        FloatingActionButton(
                            onClick = {
                                editingServer = null
                                prefillName = ""
                                prefillAddress = ""
                                showServerSheet = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("add_server_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.action_add_server)
                            )
                        }
                    }
                },
                bottomBar = {
                    if (isTopLevel && !useRail) {
                        NavigationBar {
                            topLevelTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            downCount = state.downCount
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag)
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
                    if (isTopLevel && useRail) {
                        NavigationRail {
                            topLevelTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            downCount = state.downCount
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                state = state,
                                onCheckAll = viewModel::checkAllNow,
                                onCheckServer = viewModel::checkServerNow,
                                onTogglePause = viewModel::togglePause,
                                onServerClick = { id -> navController.navigate(Routes.detail(id)) },
                                onAddServerClick = {
                                    editingServer = null
                                    prefillName = ""
                                    prefillAddress = ""
                                    showServerSheet = true
                                },
                                onFilterChange = viewModel::setFilter,
                                onSearchChange = viewModel::setSearchQuery
                            )
                        }

                        composable(Routes.DISCOVERY) {
                            DiscoveryScreen(
                                discoveryState = discoveryState,
                                monitoredAddresses = monitoredAddresses,
                                onRescan = viewModel::refreshDeviceDiscovery,
                                onSearchChange = viewModel::setDiscoverySearchQuery,
                                onQuickAddTarget = viewModel::quickAddDiscoveredTarget,
                                onManualAddForApp = { suggestedName ->
                                    editingServer = null
                                    prefillName = suggestedName
                                    prefillAddress = ""
                                    showServerSheet = true
                                }
                            )
                        }

                        composable(Routes.ALERTS) {
                            AlertsScreen(
                                incidents = state.incidents,
                                onClearAll = viewModel::clearIncidents
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                settings = state.settings,
                                onToggleBackground = { enabled ->
                                    viewModel.updateBackgroundMonitoring(
                                        enabled = enabled,
                                        intervalMinutes = state.settings.backgroundIntervalMinutes
                                    )
                                },
                                onChangeBackgroundInterval = { minutes ->
                                    viewModel.updateBackgroundMonitoring(
                                        enabled = state.settings.backgroundMonitoringEnabled,
                                        intervalMinutes = minutes
                                    )
                                },
                                onChangeLiveRefresh = viewModel::updateLiveRefresh,
                                onToggleRecoveryAlert = viewModel::updateNotifyOnRecovery,
                                onToggleSoundVibrate = viewModel::updateSoundAndVibrate,
                                onChangeThemeMode = viewModel::updateThemeMode,
                                onSendTestNotification = viewModel::sendTestNotification,
                                onTriggerBackgroundCheck = viewModel::triggerBackgroundCheckNow
                            )
                        }

                        composable(
                            route = Routes.DETAIL,
                            arguments = listOf(navArgument("serverId") { type = NavType.LongType })
                        ) { entry ->
                            val serverId = entry.arguments?.getLong("serverId") ?: 0L
                            val detailFlow = remember(serverId) { viewModel.observeServerDetail(serverId) }
                            val detail by detailFlow.collectAsStateWithLifecycle(initialValue = null)

                            ServerDetailScreen(
                                serverWithHistory = detail,
                                isChecking = state.checkingServerIds.contains(serverId) || state.isCheckingAll,
                                onBack = { navController.popBackStack() },
                                onCheckNow = { viewModel.checkServerNow(serverId) },
                                onEdit = { server ->
                                    editingServer = server
                                    prefillName = ""
                                    prefillAddress = ""
                                    showServerSheet = true
                                },
                                onTogglePause = viewModel::togglePause,
                                onDelete = viewModel::deleteServer
                            )
                        }
                    }
                }
            }

            if (showServerSheet) {
                AddEditServerSheet(
                    initialServer = editingServer,
                    prefillName = prefillName,
                    prefillAddress = prefillAddress,
                    onDismiss = {
                        showServerSheet = false
                        editingServer = null
                        prefillName = ""
                        prefillAddress = ""
                    },
                    onSave = { id, name, address, method, port, timeoutMs, threshold, notifyOnDown ->
                        viewModel.saveServer(
                            id = id,
                            name = name,
                            address = address,
                            checkMethod = method,
                            port = port,
                            timeoutMs = timeoutMs,
                            failureThreshold = threshold,
                            notifyOnDown = notifyOnDown
                        )
                        showServerSheet = false
                        editingServer = null
                        prefillName = ""
                        prefillAddress = ""
                    }
                )
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: TopLevelTab,
    selected: Boolean,
    downCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab.route == Routes.ALERTS && downCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(downCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
    }
}
