package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.OpenSourceInfoDialog
import com.example.ui.components.PrivilegeStatusChip
import com.example.ui.screens.AdbShellScreen
import com.example.ui.screens.BoostScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DebloatScreen
import com.example.ui.screens.HistoryRestoreScreen
import com.example.ui.screens.ThermalScreen
import com.example.viewmodel.OptimizerUiState
import com.example.viewmodel.OptimizerViewModel

object AppRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_DEBLOAT = "debloat"
    const val ROUTE_BOOST = "boost"
    const val ROUTE_THERMAL = "thermal"
    const val ROUTE_ADB_SHELL = "adb_shell"
    const val ROUTE_HISTORY = "history"
}

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val phoneBottomNavItems = listOf(
    NavDestinationItem(AppRoutes.ROUTE_DASHBOARD, R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavDestinationItem(AppRoutes.ROUTE_DEBLOAT, R.string.nav_debloat, Icons.Filled.DeleteSweep, Icons.Outlined.DeleteSweep),
    NavDestinationItem(AppRoutes.ROUTE_BOOST, R.string.nav_boost, Icons.Filled.RocketLaunch, Icons.Outlined.RocketLaunch),
    NavDestinationItem(AppRoutes.ROUTE_THERMAL, R.string.nav_thermal, Icons.Filled.DeviceThermostat, Icons.Outlined.DeviceThermostat),
    NavDestinationItem(AppRoutes.ROUTE_ADB_SHELL, R.string.nav_adb_shell, Icons.Filled.Terminal, Icons.Outlined.Terminal)
)

private val railNavItems = phoneBottomNavItems + NavDestinationItem(
    AppRoutes.ROUTE_HISTORY,
    R.string.nav_history,
    Icons.Filled.History,
    Icons.Outlined.History
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToiUuMayApp(
    state: OptimizerUiState,
    viewModel: OptimizerViewModel,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.ROUTE_DASHBOARD
    var showOpenSourceDialog by remember { mutableStateOf(false) }

    if (showOpenSourceDialog) {
        OpenSourceInfoDialog(
            onDismiss = { showOpenSourceDialog = false },
            onCopyLicense = { licenseText ->
                showOpenSourceDialog = false
                viewModel.copyText("MIT License", licenseText, "Đã sao chép giấy phép mã nguồn mở MIT!")
            }
        )
    }

    val navigateTo: (String) -> Unit = { route ->
        if (route != currentRoute) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        PrivilegeStatusChip(
                            mode = state.adbEnv.activeMode,
                            onClick = { navigateTo(AppRoutes.ROUTE_ADB_SHELL) },
                            modifier = Modifier.testTag("top_privilege_chip")
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        IconButton(
                            onClick = { navigateTo(AppRoutes.ROUTE_HISTORY) },
                            modifier = Modifier.testTag("top_history_button")
                        ) {
                            if (state.activeDebloatedCount > 0) {
                                BadgedBox(badge = { Badge { Text("${state.activeDebloatedCount}") } }) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = stringResource(R.string.nav_history)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = stringResource(R.string.nav_history)
                                )
                            }
                        }
                        IconButton(
                            onClick = { showOpenSourceDialog = true },
                            modifier = Modifier.testTag("open_source_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Code,
                                contentDescription = stringResource(R.string.cd_open_source)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.refreshAllStatus() },
                            modifier = Modifier.testTag("top_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        phoneBottomNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                modifier = Modifier.testTag("nav_${item.route}"),
                                icon = {
                                    NavItemIconWithBadge(
                                        item = item,
                                        selected = selected,
                                        debloatedCount = state.activeDebloatedCount,
                                        isThermalAlert = state.isThermalAlertActive,
                                        isAdbConnected = state.adbEnv.isAdbWifiConnected
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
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
                if (useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        railNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                modifier = Modifier.testTag("rail_${item.route}"),
                                icon = {
                                    NavItemIconWithBadge(
                                        item = item,
                                        selected = selected,
                                        debloatedCount = state.activeDebloatedCount,
                                        isThermalAlert = state.isThermalAlertActive,
                                        isAdbConnected = state.adbEnv.isAdbWifiConnected
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    AppNavHost(
                        navController = navController,
                        state = state,
                        viewModel = viewModel,
                        onNavigate = navigateTo,
                        onOpenSourceInfo = { showOpenSourceDialog = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 780.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItemIconWithBadge(
    item: NavDestinationItem,
    selected: Boolean,
    debloatedCount: Int,
    isThermalAlert: Boolean,
    isAdbConnected: Boolean
) {
    val icon = if (selected) item.selectedIcon else item.unselectedIcon
    when (item.route) {
        AppRoutes.ROUTE_HISTORY -> if (debloatedCount > 0) {
            BadgedBox(badge = { Badge { Text("$debloatedCount") } }) {
                Icon(imageVector = icon, contentDescription = null)
            }
        } else {
            Icon(imageVector = icon, contentDescription = null)
        }

        AppRoutes.ROUTE_THERMAL -> if (isThermalAlert) {
            BadgedBox(badge = { Badge() }) {
                Icon(imageVector = icon, contentDescription = null)
            }
        } else {
            Icon(imageVector = icon, contentDescription = null)
        }

        AppRoutes.ROUTE_ADB_SHELL -> if (isAdbConnected) {
            BadgedBox(
                badge = {
                    Badge(containerColor = MaterialTheme.colorScheme.secondary)
                }
            ) {
                Icon(imageVector = icon, contentDescription = null)
            }
        } else {
            Icon(imageVector = icon, contentDescription = null)
        }

        else -> Icon(imageVector = icon, contentDescription = null)
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    state: OptimizerUiState,
    viewModel: OptimizerViewModel,
    onNavigate: (String) -> Unit,
    onOpenSourceInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = AppRoutes.ROUTE_DASHBOARD,
        modifier = modifier
    ) {
        composable(AppRoutes.ROUTE_DASHBOARD) {
            DashboardScreen(
                state = state,
                onCleanRam = viewModel::cleanRamNow,
                onNavigateToDebloat = { onNavigate(AppRoutes.ROUTE_DEBLOAT) },
                onNavigateToBoost = { onNavigate(AppRoutes.ROUTE_BOOST) },
                onNavigateToThermal = { onNavigate(AppRoutes.ROUTE_THERMAL) },
                onNavigateToAdbShell = { onNavigate(AppRoutes.ROUTE_ADB_SHELL) },
                onNavigateToHistory = { onNavigate(AppRoutes.ROUTE_HISTORY) },
                onOpenStorageSettings = viewModel::requestStorageSettings
            )
        }
        composable(AppRoutes.ROUTE_DEBLOAT) {
            DebloatScreen(
                state = state,
                onSearchChange = viewModel::setSearchQuery,
                onFilterChange = viewModel::setDebloatFilter,
                onDebloatApp = viewModel::debloatApp,
                onRunAutoDebloat = viewModel::runAutoDebloat,
                onCopyAdbCommand = viewModel::copyAdbDebloatCommand,
                onCopyBatchSafeScript = viewModel::copyBatchSafeDebloatScript,
                onRequestUsageAccess = viewModel::requestUsageAccessSettings,
                onNavigateToAdbShell = { onNavigate(AppRoutes.ROUTE_ADB_SHELL) },
                onNavigateToHistory = { onNavigate(AppRoutes.ROUTE_HISTORY) }
            )
        }
        composable(AppRoutes.ROUTE_BOOST) {
            BoostScreen(
                state = state,
                onSelectProfile = viewModel::selectPerformanceProfile,
                onUpdateCpuBoostPercent = viewModel::updateCpuBoostPercent,
                onToggleSustainedPerf = viewModel::toggleSustainedPerformance,
                onSelectRenderer = viewModel::selectRendererMode,
                onCopyPerformanceAdb = viewModel::copyPerformanceAdbCommand,
                onCopyRendererAdb = viewModel::copyCurrentRendererAdbCommand,
                onOpenDeveloperOptions = viewModel::requestDeveloperOptions
            )
        }
        composable(AppRoutes.ROUTE_THERMAL) {
            ThermalScreen(
                state = state,
                onThermalLimitChange = viewModel::setThermalLimit,
                onAutoProtectToggle = viewModel::setAutoThermalProtect
            )
        }
        composable(AppRoutes.ROUTE_ADB_SHELL) {
            AdbShellScreen(
                state = state,
                onConnectAdbWifi = viewModel::connectAdbWifi,
                onDisconnectAdbWifi = viewModel::disconnectAdbWifi,
                onRunShellCommand = viewModel::runInteractiveShellCommand,
                onClearShellLogs = viewModel::clearShellLogs,
                onGrantAdvancedPermissions = viewModel::grantAdvancedPermissionsNow,
                onCopyGrantScript = viewModel::copyGrantPermissionsScript,
                onEnableTcp5555Root = viewModel::enableAdbTcp5555ViaRoot,
                onOpenWirelessDebugging = viewModel::requestWirelessDebuggingSettings,
                onOpenDeveloperOptions = viewModel::requestDeveloperOptions,
                onOpenShizuku = viewModel::requestOpenShizuku,
                onOpenSourceInfo = onOpenSourceInfo
            )
        }
        composable(AppRoutes.ROUTE_HISTORY) {
            HistoryRestoreScreen(
                state = state,
                onRestoreApp = viewModel::restoreApp,
                onRestoreAllActive = viewModel::restoreAllActiveApps,
                onCopyRestoreCommand = viewModel::copyAdbRestoreCommand,
                onToggleRestoredFlag = viewModel::toggleRestoredFlag,
                onRemoveEntry = viewModel::removeFromHistory,
                onClearRestored = viewModel::clearRestoredHistory
            )
        }
    }
}
