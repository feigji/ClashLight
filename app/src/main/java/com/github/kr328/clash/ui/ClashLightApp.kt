package com.github.kr328.clash.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.ui.components.ClashFeedbackBanner
import com.github.kr328.clash.ui.components.FloatingCapsuleTabBar
import com.github.kr328.clash.ui.components.IosMotion
import com.github.kr328.clash.ui.components.MainTab
import com.github.kr328.clash.ui.layout.ClashTabletSidebar
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.layout.SidebarDestination
import com.github.kr328.clash.ui.layout.computeClashAdaptiveLayout
import com.github.kr328.clash.ui.screens.AboutScreen
import com.github.kr328.clash.ui.screens.AccessControlScreen
import com.github.kr328.clash.ui.screens.ActivityScreen
import com.github.kr328.clash.ui.screens.AppearanceScreen
import com.github.kr328.clash.ui.screens.BackupRestoreScreen
import com.github.kr328.clash.ui.screens.ClientSettingsScreen
import com.github.kr328.clash.ui.screens.DnsQueryScreen
import com.github.kr328.clash.ui.screens.DnsSettingsScreen
import com.github.kr328.clash.ui.screens.GeoResourcesScreen
import com.github.kr328.clash.ui.screens.HomeScreen
import com.github.kr328.clash.ui.screens.LanShareScreen
import com.github.kr328.clash.ui.screens.MoreScreen
import com.github.kr328.clash.ui.screens.OverrideSettingsScreen
import com.github.kr328.clash.ui.screens.ProfileFilesScreen
import com.github.kr328.clash.ui.screens.ProfilesScreen
import com.github.kr328.clash.ui.screens.ProvidersScreen
import com.github.kr328.clash.ui.screens.ProxiesScreen
import com.github.kr328.clash.ui.screens.RulesScreen
import com.github.kr328.clash.ui.screens.RuntimeStatusScreen
import com.github.kr328.clash.ui.screens.StorageScreen
import com.github.kr328.clash.ui.screens.ToolsScreen
import com.github.kr328.clash.ui.screens.VpnSettingsScreen
import com.github.kr328.clash.ui.state.ClashViewModel
import com.github.kr328.clash.ui.state.DeepLinkAction
import com.github.kr328.clash.ui.theme.ClashLightTheme
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.launch

private object Routes {
    const val MAIN = "main"
    const val PROXIES = "proxies"
    const val RULES = "rules"
    const val PROFILES = "profiles"
    const val PROFILE_FILES = "profile_files"
    const val ACTIVITY = "activity"
    const val LAN_SHARE = "lan_share"
    const val DNS_QUERY = "dns_query"
    const val DNS_SETTINGS = "dns_settings"
    const val RUNTIME = "runtime"
    const val PROVIDERS = "providers"
    const val VPN_SETTINGS = "vpn_settings"
    const val ACCESS_CONTROL = "access_control"
    const val OVERRIDE_SETTINGS = "override_settings"
    const val CLIENT_SETTINGS = "client_settings"
    const val APPEARANCE = "appearance"
    const val GEO_RESOURCES = "geo_resources"
    const val STORAGE = "storage"
    const val BACKUP = "backup"
    const val ABOUT = "about"
}

private fun sidebarSelectionForRoute(
    route: String?,
    selectedTab: MainTab,
): SidebarDestination = when (route) {
    Routes.PROXIES -> SidebarDestination.Proxies
    Routes.RULES -> SidebarDestination.Rules
    Routes.ACTIVITY -> SidebarDestination.Activity
    Routes.PROFILES -> SidebarDestination.Profiles
    Routes.LAN_SHARE, Routes.DNS_QUERY, Routes.RUNTIME, Routes.PROVIDERS -> SidebarDestination.Tools
    Routes.VPN_SETTINGS, Routes.ACCESS_CONTROL, Routes.DNS_SETTINGS, Routes.OVERRIDE_SETTINGS,
    Routes.CLIENT_SETTINGS, Routes.APPEARANCE, Routes.GEO_RESOURCES, Routes.STORAGE, Routes.BACKUP -> SidebarDestination.More
    Routes.ABOUT -> SidebarDestination.About
    else -> when (selectedTab) {
        MainTab.Home -> SidebarDestination.Home
        MainTab.Tools -> SidebarDestination.Tools
        MainTab.More -> SidebarDestination.More
    }
}

@Composable
fun ClashLightApp(
    viewModel: ClashViewModel = viewModel(),
    onToggleClash: (() -> Unit)? = null,
    onHideFromRecentsChanged: ((Boolean) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsState()
    val pendingDeepLink by viewModel.pendingDeepLink.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var showProfileCenter by rememberSaveable { mutableStateOf(false) }
    var returnToProfileCenter by rememberSaveable { mutableStateOf(false) }
    var activityInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var filesTargetProfile by remember { mutableStateOf<Profile?>(null) }
    var pendingExternalImport by remember { mutableStateOf<DeepLinkAction.OpenProfileImport?>(null) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startAfterVpnPermissionGranted()
        } else {
            viewModel.showFeedback("未授予 VPN 权限", isError = true)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onForeground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun navigateTopLevelFromSidebar(dest: SidebarDestination) {
        showProfileCenter = false
        returnToProfileCenter = false
        when (dest) {
            SidebarDestination.Home -> {
                selectedTab = MainTab.Home
                navController.popBackStack(Routes.MAIN, inclusive = false)
            }
            SidebarDestination.Tools -> {
                selectedTab = MainTab.Tools
                navController.popBackStack(Routes.MAIN, inclusive = false)
            }
            SidebarDestination.More -> {
                selectedTab = MainTab.More
                navController.popBackStack(Routes.MAIN, inclusive = false)
            }
            SidebarDestination.Proxies -> {
                navController.navigate(Routes.PROXIES) {
                    popUpTo(Routes.MAIN) { inclusive = false }
                    launchSingleTop = true
                }
            }
            SidebarDestination.Rules -> {
                navController.navigate(Routes.RULES) {
                    popUpTo(Routes.MAIN) { inclusive = false }
                    launchSingleTop = true
                }
            }
            SidebarDestination.Activity -> {
                activityInitialTab = 0
                navController.navigate(Routes.ACTIVITY) {
                    popUpTo(Routes.MAIN) { inclusive = false }
                    launchSingleTop = true
                }
            }
            SidebarDestination.Profiles -> {
                navController.navigate(Routes.PROFILES) {
                    popUpTo(Routes.MAIN) { inclusive = false }
                    launchSingleTop = true
                }
            }
            SidebarDestination.About -> {
                navController.navigate(Routes.ABOUT) {
                    popUpTo(Routes.MAIN) { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    }

    ClashLightTheme(
        accent = state.accent,
        themeMode = state.themeMode,
        pureBlackDark = state.pureBlackDark,
    ) {
        val palette = LocalClashPalette.current
        val view = LocalView.current

        // Keep status/navigation bar icon contrast in sync with Light / Dark / Pure Black theme
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !palette.isDark
            controller.isAppearanceLightNavigationBars = !palette.isDark
        }

        val currentBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = currentBackStackEntry?.destination?.route

        // Restore Configuration Center sheet when popping back from a route pushed out of it (Files / Overrides)
        LaunchedEffect(currentRoute, returnToProfileCenter) {
            if (currentRoute == Routes.MAIN && returnToProfileCenter) {
                returnToProfileCenter = false
                showProfileCenter = true
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas),
        ) {
            val adaptiveLayout = remember(maxWidth, maxHeight) {
                computeClashAdaptiveLayout(maxWidth, maxHeight)
            }

            LaunchedEffect(pendingDeepLink, adaptiveLayout.isTabletLandscape) {
                val action = pendingDeepLink ?: return@LaunchedEffect
                when (action) {
                    is DeepLinkAction.OpenProfileImport -> {
                        pendingExternalImport = action
                        if (adaptiveLayout.isTabletLandscape) {
                            showProfileCenter = false
                            navController.navigate(Routes.PROFILES) {
                                popUpTo(Routes.MAIN) { inclusive = false }
                                launchSingleTop = true
                            }
                        } else {
                            showProfileCenter = true
                        }
                    }
                    is DeepLinkAction.OpenProfiles -> {
                        if (adaptiveLayout.isTabletLandscape) {
                            showProfileCenter = false
                            navController.navigate(Routes.PROFILES) {
                                popUpTo(Routes.MAIN) { inclusive = false }
                                launchSingleTop = true
                            }
                        } else {
                            showProfileCenter = true
                        }
                    }
                    is DeepLinkAction.OpenActivity -> {
                        showProfileCenter = false
                        activityInitialTab = action.tabIndex
                        navController.navigate(Routes.ACTIVITY) {
                            popUpTo(Routes.MAIN) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
                viewModel.consumeDeepLink()
            }

            CompositionLocalProvider(LocalClashAdaptiveLayout provides adaptiveLayout) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.canvas),
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (adaptiveLayout.isTabletLandscape) {
                            ClashTabletSidebar(
                                selected = sidebarSelectionForRoute(currentRoute, selectedTab),
                                isRunning = state.isRunning,
                                activeProfileName = state.activeProfile?.name,
                                onSelect = ::navigateTopLevelFromSidebar,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = Routes.MAIN,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = {
                                    slideInHorizontally(
                                        initialOffsetX = { it },
                                        animationSpec = IosMotion.navigationPushTween(),
                                    )
                                },
                                exitTransition = {
                                    slideOutHorizontally(
                                        targetOffsetX = { -it / 4 },
                                        animationSpec = IosMotion.navigationPushTween(),
                                    ) + fadeOut(
                                        animationSpec = IosMotion.navigationPushTween(),
                                        targetAlpha = IosMotion.NavigationParallaxDimAlpha,
                                    )
                                },
                                popEnterTransition = {
                                    slideInHorizontally(
                                        initialOffsetX = { -it / 4 },
                                        animationSpec = IosMotion.navigationPushTween(),
                                    ) + fadeIn(
                                        animationSpec = IosMotion.navigationPushTween(),
                                        initialAlpha = IosMotion.NavigationParallaxDimAlpha,
                                    )
                                },
                                popExitTransition = {
                                    slideOutHorizontally(
                                        targetOffsetX = { it },
                                        animationSpec = IosMotion.navigationPushTween(),
                                    )
                                },
                            ) {
                                composable(Routes.MAIN) {
                                    // Step back from Tools / More tab to Home before exiting the app
                                    BackHandler(enabled = !showProfileCenter && selectedTab != MainTab.Home) {
                                        selectedTab = MainTab.Home
                                    }

                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Crossfade(
                                            targetState = selectedTab,
                                            animationSpec = IosMotion.tabCrossfadeTween(),
                                            label = "mainTabCrossfade",
                                        ) { tab ->
                                            when (tab) {
                                                MainTab.Home -> HomeScreen(
                                                    state = state,
                                                    trafficState = viewModel.trafficState,
                                                    lanRefreshing = viewModel.lanRefreshing,
                                                    onToggleClash = {
                                                        if (onToggleClash != null) {
                                                            onToggleClash()
                                                        } else {
                                                            scope.launch {
                                                                val req = viewModel.toggleClash()
                                                                if (req != null) {
                                                                    vpnPermissionLauncher.launch(req)
                                                                }
                                                            }
                                                        }
                                                    },
                                                    onSelectMode = viewModel::setOutboundMode,
                                                    onOpenProfileCenter = {
                                                        if (adaptiveLayout.isTabletLandscape) {
                                                            navigateTopLevelFromSidebar(SidebarDestination.Profiles)
                                                        } else {
                                                            showProfileCenter = true
                                                        }
                                                    },
                                                    onOpenProxies = { navController.navigate(Routes.PROXIES) },
                                                    onOpenRules = { navController.navigate(Routes.RULES) },
                                                    onCheckEgressIp = viewModel::checkEgressIp,
                                                    onRefreshLanIp = viewModel::refreshLanIp,
                                                )
                                                MainTab.Tools -> ToolsScreen(
                                                    state = state,
                                                    onOpenActivity = { tabIdx ->
                                                        activityInitialTab = tabIdx
                                                        navController.navigate(Routes.ACTIVITY)
                                                    },
                                                    onToggleActivityRecording = { enabled ->
                                                        viewModel.setActivityRecordingEnabled(enabled)
                                                    },
                                                    onSelectKernelLogLevel = viewModel::setKernelLogLevel,
                                                    onOpenLanShare = { navController.navigate(Routes.LAN_SHARE) },
                                                    onOpenDnsQuery = { navController.navigate(Routes.DNS_QUERY) },
                                                    onOpenDnsSettings = { navController.navigate(Routes.DNS_SETTINGS) },
                                                    onOpenRuntime = { navController.navigate(Routes.RUNTIME) },
                                                    onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                                                )
                                                MainTab.More -> MoreScreen(
                                                    state = state,
                                                    serviceStore = viewModel.serviceStore,
                                                    onOpenVpnSettings = { navController.navigate(Routes.VPN_SETTINGS) },
                                                    onOpenAccessControl = { navController.navigate(Routes.ACCESS_CONTROL) },
                                                    onOpenDnsSettings = { navController.navigate(Routes.DNS_SETTINGS) },
                                                    onOpenProfiles = {
                                                        if (adaptiveLayout.isTabletLandscape) {
                                                            navigateTopLevelFromSidebar(SidebarDestination.Profiles)
                                                        } else {
                                                            showProfileCenter = true
                                                        }
                                                    },
                                                    onOpenOverrides = { navController.navigate(Routes.OVERRIDE_SETTINGS) },
                                                    onOpenClientSettings = { navController.navigate(Routes.CLIENT_SETTINGS) },
                                                    onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
                                                    onOpenGeoResources = { navController.navigate(Routes.GEO_RESOURCES) },
                                                    onOpenStorage = { navController.navigate(Routes.STORAGE) },
                                                    onOpenBackup = { navController.navigate(Routes.BACKUP) },
                                                    onOpenAbout = { navController.navigate(Routes.ABOUT) },
                                                )
                                            }
                                        }

                                        if (!adaptiveLayout.isTabletLandscape) {
                                            FloatingCapsuleTabBar(
                                                selectedTab = selectedTab,
                                                onSelectTab = { selectedTab = it },
                                                modifier = Modifier.align(Alignment.BottomCenter),
                                            )
                                        }
                                    }
                                }

                                composable(Routes.PROXIES) {
                                    ProxiesScreen(
                                        state = state,
                                        onBack = if (adaptiveLayout.isTabletLandscape) null else ({ navController.popBackStack() }),
                                        onSelectProxy = viewModel::selectProxy,
                                        onTestGroup = viewModel::testGroupDelay,
                                        onTestSingleNode = viewModel::testSingleProxy,
                                        onSweepAll = viewModel::sweepAllProxies,
                                        onRefresh = viewModel::refreshClashState,
                                        onUpdateProvider = viewModel::updateProvider,
                                        onSortChange = viewModel::setProxySort,
                                        onDensityChange = viewModel::setProxyRowDensity,
                                        onExcludeNotSelectableChange = viewModel::setProxyExcludeNotSelectable,
                                    )
                                }

                                composable(Routes.RULES) {
                                    RulesScreen(
                                        state = state,
                                        onBack = if (adaptiveLayout.isTabletLandscape) null else ({ navController.popBackStack() }),
                                        onRefreshRules = viewModel::refreshRulesForActiveProfile,
                                        onOpenProxies = { navController.navigate(Routes.PROXIES) },
                                        onUpdateProvider = viewModel::updateProvider,
                                    )
                                }

                                composable(Routes.PROFILES) {
                                    ProfilesScreen(
                                        state = state,
                                        onClose = if (adaptiveLayout.isTabletLandscape) null else ({ navController.popBackStack() }),
                                        onSelectProfile = viewModel::selectProfile,
                                        onImportUrl = viewModel::importUrlProfile,
                                        onImportFile = viewModel::importLocalFileProfile,
                                        onUpdateProfile = viewModel::updateSingleProfile,
                                        onUpdateAll = viewModel::updateAllProfiles,
                                        onSaveProperties = viewModel::updateProfileProperties,
                                        onCloneProfile = viewModel::cloneProfile,
                                        onDeleteProfile = viewModel::deleteProfile,
                                        onOpenFiles = { p ->
                                            filesTargetProfile = p
                                            navController.navigate(Routes.PROFILE_FILES)
                                        },
                                        onOpenOverrides = { navController.navigate(Routes.OVERRIDE_SETTINGS) },
                                        pendingExternalImport = pendingExternalImport,
                                        onConsumeExternalImport = { pendingExternalImport = null },
                                    )
                                }

                                composable(Routes.PROFILE_FILES) {
                                    ProfileFilesScreen(
                                        profile = filesTargetProfile,
                                        onBack = { navController.popBackStack() },
                                        onFeedback = { msg, isErr -> viewModel.showFeedback(msg, isErr) },
                                    )
                                }

                                composable(Routes.ACTIVITY) {
                                    ActivityScreen(
                                        state = state,
                                        initialTab = activityInitialTab,
                                        onBack = if (adaptiveLayout.isTabletLandscape) null else ({ navController.popBackStack() }),
                                        onRefreshConnections = viewModel::refreshConnections,
                                        onCloseConnection = viewModel::closeConnection,
                                        onCloseAllConnections = viewModel::closeAllConnections,
                                        onClearRequestHistory = viewModel::clearRequestHistory,
                                        onToggleActivityRecording = { enabled ->
                                            viewModel.setActivityRecordingEnabled(enabled)
                                        },
                                        onStartLogs = viewModel::startLogSubscription,
                                        onStopLogs = viewModel::stopLogSubscription,
                                        onClearLogs = viewModel::clearLiveLogs,
                                        onExportLogsToUri = viewModel::exportRedactedLogsToUri,
                                        onShareLogs = {
                                            viewModel.prepareRedactedLogsShareFile { file ->
                                                runCatching {
                                                    val uri = FileProvider.getUriForFile(
                                                        context,
                                                        "${context.packageName}.fileprovider",
                                                        file,
                                                    )
                                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_STREAM, uri)
                                                        putExtra(Intent.EXTRA_SUBJECT, file.name)
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(
                                                        Intent.createChooser(sendIntent, "分享脱敏日志"),
                                                    )
                                                }.onFailure {
                                                    viewModel.showFeedback("打开分享面板失败：${it.message}", isError = true)
                                                }
                                            }
                                        },
                                    )
                                }

                                composable(Routes.LAN_SHARE) {
                                    LanShareScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onRefresh = viewModel::refreshLanShare,
                                        onSave = viewModel::saveLanShare,
                                        onCopied = { msg -> viewModel.showFeedback(msg) },
                                    )
                                }

                                composable(Routes.DNS_QUERY) {
                                    DnsQueryScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onQueryDns = viewModel::queryDns,
                                        onFlushCache = viewModel::flushDnsCache,
                                    )
                                }

                                composable(Routes.DNS_SETTINGS) {
                                    DnsSettingsScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onOpenDnsQuery = { navController.navigate(Routes.DNS_QUERY) },
                                        onSaveOverride = viewModel::savePersistOverride,
                                    )
                                }

                                composable(Routes.RUNTIME) {
                                    RuntimeStatusScreen(
                                        state = state,
                                        trafficState = viewModel.trafficState,
                                        onBack = { navController.popBackStack() },
                                        onRefresh = viewModel::refreshRuntimeStats,
                                        onForceGc = viewModel::requestCoreGc,
                                        onRestartCore = viewModel::restartCoreIfRunning,
                                    )
                                }

                                composable(Routes.PROVIDERS) {
                                    ProvidersScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onUpdateProvider = viewModel::updateProvider,
                                        onUpdateAll = viewModel::updateAllProviders,
                                    )
                                }

                                composable(Routes.VPN_SETTINGS) {
                                    VpnSettingsScreen(
                                        serviceStore = viewModel.serviceStore,
                                        onBack = { navController.popBackStack() },
                                        onSavedMessage = { msg -> viewModel.showFeedback(msg) },
                                    )
                                }

                                composable(Routes.ACCESS_CONTROL) {
                                    AccessControlScreen(
                                        serviceStore = viewModel.serviceStore,
                                        onBack = { navController.popBackStack() },
                                        onFeedback = { msg -> viewModel.showFeedback(msg) },
                                    )
                                }

                                composable(Routes.OVERRIDE_SETTINGS) {
                                    OverrideSettingsScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onSaveOverride = viewModel::savePersistOverride,
                                        onClearOverride = viewModel::clearPersistOverride,
                                    )
                                }

                                composable(Routes.CLIENT_SETTINGS) {
                                    ClientSettingsScreen(
                                        state = state,
                                        uiStore = viewModel.uiStore,
                                        onBack = { navController.popBackStack() },
                                        onSelectSpeedUnit = viewModel::setSpeedUnit,
                                        onCloseConnectionsOnSwitchChange = viewModel::setCloseConnectionsOnSwitch,
                                        onSaveDelayTestUrl = viewModel::setDelayTestUrl,
                                        onHideFromRecentsChanged = onHideFromRecentsChanged ?: {},
                                        onFeedback = { msg -> viewModel.showFeedback(msg) },
                                    )
                                }

                                composable(Routes.APPEARANCE) {
                                    AppearanceScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onSelectThemeMode = viewModel::setThemeMode,
                                        onPureBlackDarkChange = viewModel::setPureBlackDark,
                                        onSelectAccent = viewModel::setAccent,
                                    )
                                }

                                composable(Routes.GEO_RESOURCES) {
                                    GeoResourcesScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onRefresh = viewModel::refreshStorageAndGeo,
                                        onImportGeoFile = viewModel::importGeoFile,
                                    )
                                }

                                composable(Routes.STORAGE) {
                                    StorageScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onRefresh = viewModel::refreshStorageAndGeo,
                                        onClearLogs = viewModel::clearLogsCache,
                                        onClearPending = viewModel::clearPendingCache,
                                    )
                                }

                                composable(Routes.BACKUP) {
                                    BackupRestoreScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onExportBackup = viewModel::exportBackupToUri,
                                        onImportBackup = viewModel::importBackupFromUri,
                                    )
                                }

                                composable(Routes.ABOUT) {
                                    AboutScreen(
                                        state = state,
                                        onBack = if (adaptiveLayout.isTabletLandscape) null else ({ navController.popBackStack() }),
                                    )
                                }
                            }
                        }
                    }

                    // Near full-height iOS bottom-up page sheet for Configuration Center (phone / portrait)
                    ProfileCenterBottomSheetHost(
                        visible = showProfileCenter && !adaptiveLayout.isTabletLandscape,
                        onDismiss = { showProfileCenter = false },
                    ) { headerDragModifier, requestAnimatedDismiss ->
                        ProfilesScreen(
                            state = state,
                            onClose = requestAnimatedDismiss,
                            onSelectProfile = viewModel::selectProfile,
                            onImportUrl = viewModel::importUrlProfile,
                            onImportFile = viewModel::importLocalFileProfile,
                            onUpdateProfile = viewModel::updateSingleProfile,
                            onUpdateAll = viewModel::updateAllProfiles,
                            onSaveProperties = viewModel::updateProfileProperties,
                            onCloneProfile = viewModel::cloneProfile,
                            onDeleteProfile = viewModel::deleteProfile,
                            onOpenFiles = { p ->
                                returnToProfileCenter = true
                                showProfileCenter = false
                                filesTargetProfile = p
                                navController.navigate(Routes.PROFILE_FILES)
                            },
                            onOpenOverrides = {
                                returnToProfileCenter = true
                                showProfileCenter = false
                                navController.navigate(Routes.OVERRIDE_SETTINGS)
                            },
                            pendingExternalImport = pendingExternalImport,
                            onConsumeExternalImport = { pendingExternalImport = null },
                            showSheetGrabber = true,
                            headerDragModifier = headerDragModifier,
                        )
                    }

                    // Top feedback capsule banner
                    ClashFeedbackBanner(
                        message = state.feedbackMessage,
                        isError = state.feedbackIsError,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
            }
        }
    }
}

/**
 * iOS-style near full-height bottom-up page sheet host for Configuration Center:
 * - Slides smoothly upward with [IosMotion.ProfileCenterSheetSpring] (response ≈ 0.48s, damping = 0.88)
 * - Synced dimmed scrim rendered in draw phase (zero per-frame recomposition)
 * - Interactive drag-to-dismiss on top grabber + header bar with distance/velocity threshold & rebound
 * - Registered after NavHost so system Back smoothly dismisses sheet before NavHost pops
 */
@Composable
private fun ProfileCenterBottomSheetHost(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable (headerDragModifier: Modifier, requestAnimatedDismiss: () -> Unit) -> Unit,
) {
    val palette = LocalClashPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val revealProgress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(with(density) { 780.dp.toPx() }) }
    var isMounted by remember { mutableStateOf(visible) }
    var isDismissing by remember { mutableStateOf(false) }

    val minDismissDragPx = with(density) { 140.dp.toPx() }
    val flingDismissVelocityPx = with(density) { 950.dp.toPx() }
    val maxUpwardOverdragPx = with(density) { 20.dp.toPx() }

    LaunchedEffect(visible) {
        if (visible) {
            isMounted = true
            isDismissing = false
            dragOffsetPx.snapTo(0f)
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = IosMotion.ProfileCenterSheetSpring,
            )
        } else if (isMounted) {
            isDismissing = true
            revealProgress.animateTo(
                targetValue = 0f,
                animationSpec = IosMotion.ProfileCenterDismissTween(),
            )
            dragOffsetPx.snapTo(0f)
            isDismissing = false
            isMounted = false
        }
    }

    fun requestAnimatedDismiss() {
        if (!visible || isDismissing) return
        isDismissing = true
        scope.launch {
            revealProgress.animateTo(
                targetValue = 0f,
                animationSpec = IosMotion.ProfileCenterDismissTween(),
            )
            dragOffsetPx.snapTo(0f)
            isDismissing = false
            isMounted = false
            onDismiss()
        }
    }

    if (!isMounted && !visible) return

    // Registered after NavHost so system Back / edge swipe smoothly dismisses Configuration Center first
    BackHandler(enabled = visible) {
        requestAnimatedDismiss()
    }

    val dragState = rememberDraggableState { delta ->
        if (isDismissing) return@rememberDraggableState
        scope.launch {
            val current = dragOffsetPx.value
            val next = if (current + delta >= 0f) {
                current + delta
            } else {
                (current + delta * 0.18f).coerceAtLeast(-maxUpwardOverdragPx)
            }
            dragOffsetPx.snapTo(next)
        }
    }

    val headerDragModifier = Modifier.draggable(
        state = dragState,
        orientation = Orientation.Vertical,
        onDragStopped = { velocity ->
            if (isDismissing) return@draggable
            val threshold = minOf(sheetHeightPx * 0.22f, minDismissDragPx)
            if (dragOffsetPx.value > threshold || velocity > flingDismissVelocityPx) {
                isDismissing = true
                scope.launch {
                    dragOffsetPx.animateTo(
                        targetValue = sheetHeightPx,
                        initialVelocity = velocity.coerceAtLeast(0f),
                        animationSpec = IosMotion.ProfileCenterDismissTween(),
                    )
                    revealProgress.snapTo(0f)
                    dragOffsetPx.snapTo(0f)
                    isDismissing = false
                    isMounted = false
                    onDismiss()
                }
            } else {
                scope.launch {
                    dragOffsetPx.animateTo(
                        targetValue = 0f,
                        animationSpec = IosMotion.ProfileCenterSheetSpring,
                    )
                }
            }
        },
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val dragFraction = (dragOffsetPx.value / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val alpha = (0.42f * revealProgress.value * (1f - dragFraction)).coerceIn(0f, 0.42f)
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = ::requestAnimatedDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 12.dp)
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height.toFloat() }
                .graphicsLayer {
                    val baseSlide = (1f - revealProgress.value) * sheetHeightPx
                    translationY = (baseSlide + dragOffsetPx.value).coerceAtLeast(-maxUpwardOverdragPx)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = palette.canvas,
            border = BorderStroke(0.5.dp, palette.cardBorder),
        ) {
            content(headerDragModifier, ::requestAnimatedDismiss)
        }
    }
}
