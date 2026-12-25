package com.github.kr328.clash.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.ui.components.ClashFeedbackBanner
import com.github.kr328.clash.ui.components.FloatingCapsuleTabBar
import com.github.kr328.clash.ui.components.IosMotion
import com.github.kr328.clash.ui.components.IosSheetOverlayController
import com.github.kr328.clash.ui.components.IosSheetOverlayHost
import com.github.kr328.clash.ui.components.LocalIosSheetController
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
import com.github.kr328.clash.ui.screens.OpenSourceLicensesScreen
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
    const val LICENSES = "licenses"
}

private val TOP_LEVEL_ROUTES = setOf(
    Routes.MAIN,
    Routes.PROXIES,
    Routes.RULES,
    Routes.ACTIVITY,
    Routes.PROFILES,
    Routes.ABOUT,
)

private enum class HomePageSheet {
    Profiles,
    Proxies,
    Rules,
}

private fun sidebarSelectionForRoute(
    route: String?,
    selectedTab: MainTab,
    sharedRouteOrigin: SidebarDestination,
): SidebarDestination = when (route) {
    Routes.PROXIES -> SidebarDestination.Proxies
    Routes.RULES -> SidebarDestination.Rules
    Routes.ACTIVITY -> SidebarDestination.Activity
    Routes.PROFILES, Routes.PROFILE_FILES -> SidebarDestination.Profiles
    Routes.LAN_SHARE, Routes.DNS_QUERY, Routes.RUNTIME, Routes.PROVIDERS -> SidebarDestination.Tools
    Routes.DNS_SETTINGS -> SidebarDestination.More
    Routes.OVERRIDE_SETTINGS -> if (sharedRouteOrigin == SidebarDestination.Profiles) SidebarDestination.Profiles else SidebarDestination.More
    Routes.VPN_SETTINGS, Routes.ACCESS_CONTROL,
    Routes.CLIENT_SETTINGS, Routes.APPEARANCE, Routes.GEO_RESOURCES, Routes.STORAGE, Routes.BACKUP -> SidebarDestination.More
    Routes.ABOUT, Routes.LICENSES -> SidebarDestination.About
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
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val sheetController = remember { IosSheetOverlayController() }

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var sharedRouteOrigin by rememberSaveable { mutableStateOf(SidebarDestination.Tools) }
    var activePageSheet by rememberSaveable { mutableStateOf<HomePageSheet?>(null) }
    var returnToProfileCenter by rememberSaveable { mutableStateOf(false) }
    var activityInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var proxyFocusGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var rulesSheetPushedProxyGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var filesTargetProfile by remember { mutableStateOf<Profile?>(null) }
    var pendingExternalImport by remember { mutableStateOf<DeepLinkAction.OpenProfileImport?>(null) }
    var sidebarTransitionTargetRoute by remember { mutableStateOf<String?>(null) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startAfterVpnPermissionGranted()
        } else {
            viewModel.showFeedback("未授予 VPN 权限", isError = true)
        }
    }

    val navigateTopLevelFromSidebar: (SidebarDestination) -> Unit = remember(navController) {
        { dest ->
            activePageSheet = null
            rulesSheetPushedProxyGroup = null
            returnToProfileCenter = false
            val targetRoute = when (dest) {
                SidebarDestination.Home,
                SidebarDestination.Tools,
                SidebarDestination.More,
                -> Routes.MAIN
                SidebarDestination.Proxies -> Routes.PROXIES
                SidebarDestination.Rules -> Routes.RULES
                SidebarDestination.Activity -> Routes.ACTIVITY
                SidebarDestination.Profiles -> Routes.PROFILES
                SidebarDestination.About -> Routes.ABOUT
            }
            val currentDestRoute = navController.currentDestination?.route
            if (currentDestRoute != targetRoute) {
                sidebarTransitionTargetRoute = targetRoute
            }
            when (dest) {
                SidebarDestination.Home -> {
                    selectedTab = MainTab.Home
                    sharedRouteOrigin = SidebarDestination.Home
                    if (currentDestRoute != Routes.MAIN) {
                        navController.popBackStack(Routes.MAIN, inclusive = false)
                    }
                }
                SidebarDestination.Tools -> {
                    selectedTab = MainTab.Tools
                    sharedRouteOrigin = SidebarDestination.Tools
                    if (currentDestRoute != Routes.MAIN) {
                        navController.popBackStack(Routes.MAIN, inclusive = false)
                    }
                }
                SidebarDestination.More -> {
                    selectedTab = MainTab.More
                    sharedRouteOrigin = SidebarDestination.More
                    if (currentDestRoute != Routes.MAIN) {
                        navController.popBackStack(Routes.MAIN, inclusive = false)
                    }
                }
                SidebarDestination.Proxies -> {
                    proxyFocusGroup = null
                    if (currentDestRoute != Routes.PROXIES) {
                        navController.navigate(Routes.PROXIES) {
                            popUpTo(Routes.MAIN) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
                SidebarDestination.Rules -> {
                    if (currentDestRoute != Routes.RULES) {
                        navController.navigate(Routes.RULES) {
                            popUpTo(Routes.MAIN) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
                SidebarDestination.Activity -> {
                    activityInitialTab = 0
                    if (currentDestRoute != Routes.ACTIVITY) {
                        navController.navigate(Routes.ACTIVITY) {
                            popUpTo(Routes.MAIN) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
                SidebarDestination.Profiles -> {
                    sharedRouteOrigin = SidebarDestination.Profiles
                    if (currentDestRoute != Routes.PROFILES) {
                        navController.navigate(Routes.PROFILES) {
                            popUpTo(Routes.MAIN) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
                SidebarDestination.About -> {
                    if (currentDestRoute != Routes.ABOUT) {
                        navController.navigate(Routes.ABOUT) {
                            popUpTo(Routes.MAIN) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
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

        LaunchedEffect(currentRoute) {
            sidebarTransitionTargetRoute = null
        }

        // Restore Configuration Center sheet when popping back from a route pushed out of it (Files / Overrides)
        LaunchedEffect(currentRoute, returnToProfileCenter) {
            if (currentRoute == Routes.MAIN && returnToProfileCenter) {
                returnToProfileCenter = false
                activePageSheet = HomePageSheet.Profiles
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

            // Dismiss compact page sheets automatically if resized into tablet landscape
            LaunchedEffect(adaptiveLayout.isTabletLandscape) {
                if (adaptiveLayout.isTabletLandscape && activePageSheet != null) {
                    val target = when (activePageSheet) {
                        HomePageSheet.Profiles -> SidebarDestination.Profiles
                        HomePageSheet.Proxies -> SidebarDestination.Proxies
                        HomePageSheet.Rules -> SidebarDestination.Rules
                        null -> null
                    }
                    activePageSheet = null
                    rulesSheetPushedProxyGroup = null
                    if (target != null) {
                        navigateTopLevelFromSidebar(target)
                    }
                }
            }

            LaunchedEffect(pendingDeepLink, adaptiveLayout.isTabletLandscape) {
                val action = pendingDeepLink ?: return@LaunchedEffect
                when (action) {
                    is DeepLinkAction.OpenProfileImport -> {
                        pendingExternalImport = action
                        if (adaptiveLayout.isTabletLandscape) {
                            navigateTopLevelFromSidebar(SidebarDestination.Profiles)
                        } else {
                            activePageSheet = HomePageSheet.Profiles
                        }
                    }
                    is DeepLinkAction.OpenProfiles -> {
                        if (adaptiveLayout.isTabletLandscape) {
                            navigateTopLevelFromSidebar(SidebarDestination.Profiles)
                        } else {
                            activePageSheet = HomePageSheet.Profiles
                        }
                    }
                    is DeepLinkAction.OpenActivity -> {
                        activePageSheet = null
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
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.canvas),
                ) {
                    // Tablet landscape sidebar: isolated from live ClashUiState & above main pane zIndex so push/sheet animations never flicker or overlap it
                    if (adaptiveLayout.isTabletLandscape) {
                        val sidebarSelection = sidebarSelectionForRoute(
                            route = currentRoute,
                            selectedTab = selectedTab,
                            sharedRouteOrigin = sharedRouteOrigin,
                        )
                        ClashTabletSidebar(
                            selected = sidebarSelection,
                            onSelect = navigateTopLevelFromSidebar,
                            modifier = Modifier.zIndex(1f),
                        )
                    }

                    // Main content pane: strictly clipToBounds() so all push transitions, page sheets, option/modal sheets, and banners stay inside this pane
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(palette.canvas)
                            .clipToBounds()
                            .zIndex(0f),
                    ) {
                        val latestIsTabletLandscape by rememberUpdatedState(adaptiveLayout.isTabletLandscape)
                        val isTopLevelCrossfade: (from: String?, to: String?) -> Boolean = { from, to ->
                            latestIsTabletLandscape && (
                                (from in TOP_LEVEL_ROUTES && to in TOP_LEVEL_ROUTES) ||
                                    (to != null && to == sidebarTransitionTargetRoute && to in TOP_LEVEL_ROUTES)
                                )
                        }

                        CompositionLocalProvider(LocalIosSheetController provides sheetController) {
                            NavHost(
                                navController = navController,
                                startDestination = Routes.MAIN,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = {
                                    if (isTopLevelCrossfade(initialState.destination.route, targetState.destination.route)) {
                                        fadeIn(animationSpec = IosMotion.topLevelCrossfadeTween())
                                    } else {
                                        slideInHorizontally(
                                            initialOffsetX = { it },
                                            animationSpec = IosMotion.navigationPushTween(),
                                        )
                                    }
                                },
                                exitTransition = {
                                    if (isTopLevelCrossfade(initialState.destination.route, targetState.destination.route)) {
                                        fadeOut(animationSpec = IosMotion.topLevelCrossfadeTween())
                                    } else {
                                        slideOutHorizontally(
                                            targetOffsetX = { -it / 4 },
                                            animationSpec = IosMotion.navigationPushTween(),
                                        ) + fadeOut(
                                            animationSpec = IosMotion.navigationPushTween(),
                                            targetAlpha = IosMotion.NavigationParallaxDimAlpha,
                                        )
                                    }
                                },
                                popEnterTransition = {
                                    if (isTopLevelCrossfade(initialState.destination.route, targetState.destination.route)) {
                                        fadeIn(animationSpec = IosMotion.topLevelCrossfadeTween())
                                    } else {
                                        slideInHorizontally(
                                            initialOffsetX = { -it / 4 },
                                            animationSpec = IosMotion.navigationPushTween(),
                                        ) + fadeIn(
                                            animationSpec = IosMotion.navigationPushTween(),
                                            initialAlpha = IosMotion.NavigationParallaxDimAlpha,
                                        )
                                    }
                                },
                                popExitTransition = {
                                    if (isTopLevelCrossfade(initialState.destination.route, targetState.destination.route)) {
                                        fadeOut(animationSpec = IosMotion.topLevelCrossfadeTween())
                                    } else {
                                        slideOutHorizontally(
                                            targetOffsetX = { it },
                                            animationSpec = IosMotion.navigationPushTween(),
                                        )
                                    }
                                },
                            ) {
                                composable(Routes.MAIN) {
                                    // Step back from Tools / More tab to Home before exiting the app
                                    BackHandler(enabled = activePageSheet == null && selectedTab != MainTab.Home) {
                                        selectedTab = MainTab.Home
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(palette.canvas),
                                    ) {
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
                                                            activePageSheet = HomePageSheet.Profiles
                                                        }
                                                    },
                                                    onOpenProxies = {
                                                        if (adaptiveLayout.isTabletLandscape) {
                                                            navigateTopLevelFromSidebar(SidebarDestination.Proxies)
                                                        } else {
                                                            activePageSheet = HomePageSheet.Proxies
                                                        }
                                                    },
                                                    onOpenRules = {
                                                        if (adaptiveLayout.isTabletLandscape) {
                                                            navigateTopLevelFromSidebar(SidebarDestination.Rules)
                                                        } else {
                                                            rulesSheetPushedProxyGroup = null
                                                            activePageSheet = HomePageSheet.Rules
                                                        }
                                                    },
                                                    onCheckEgressIp = viewModel::checkEgressIp,
                                                    onRefreshLanIp = viewModel::refreshLanIp,
                                                )
                                                MainTab.Tools -> ToolsScreen(
                                                    state = state,
                                                    onOpenActivity = {
                                                        activityInitialTab = 0
                                                        navController.navigate(Routes.ACTIVITY)
                                                    },
                                                    onOpenLanShare = {
                                                        sharedRouteOrigin = SidebarDestination.Tools
                                                        navController.navigate(Routes.LAN_SHARE)
                                                    },
                                                    onOpenDnsQuery = {
                                                        sharedRouteOrigin = SidebarDestination.Tools
                                                        navController.navigate(Routes.DNS_QUERY)
                                                    },
                                                    onOpenRuntime = {
                                                        sharedRouteOrigin = SidebarDestination.Tools
                                                        navController.navigate(Routes.RUNTIME)
                                                    },
                                                    onOpenProviders = {
                                                        sharedRouteOrigin = SidebarDestination.Tools
                                                        navController.navigate(Routes.PROVIDERS)
                                                    },
                                                )
                                                MainTab.More -> MoreScreen(
                                                    state = state,
                                                    serviceStore = viewModel.serviceStore,
                                                    onOpenVpnSettings = {
                                                        sharedRouteOrigin = SidebarDestination.More
                                                        navController.navigate(Routes.VPN_SETTINGS)
                                                    },
                                                    onOpenAccessControl = {
                                                        sharedRouteOrigin = SidebarDestination.More
                                                        navController.navigate(Routes.ACCESS_CONTROL)
                                                    },
                                                    onOpenDnsSettings = {
                                                        sharedRouteOrigin = SidebarDestination.More
                                                        navController.navigate(Routes.DNS_SETTINGS)
                                                    },
                                                    onOpenProfiles = {
                                                        if (adaptiveLayout.isTabletLandscape) {
                                                            navigateTopLevelFromSidebar(SidebarDestination.Profiles)
                                                        } else {
                                                            activePageSheet = HomePageSheet.Profiles
                                                        }
                                                    },
                                                    onOpenOverrides = {
                                                        sharedRouteOrigin = SidebarDestination.More
                                                        navController.navigate(Routes.OVERRIDE_SETTINGS)
                                                    },
                                                    onOpenClientSettings = {
                                                        sharedRouteOrigin = SidebarDestination.More
                                                        navController.navigate(Routes.CLIENT_SETTINGS)
                                                    },
                                                    onOpenAppearance = {
                                                        sharedRouteOrigin = SidebarDestination.More
                                                        navController.navigate(Routes.APPEARANCE)
                                                    },
                                                    onOpenGeoResources = {
                                                        sharedRouteOrigin = SidebarDestination.More
                                                        navController.navigate(Routes.GEO_RESOURCES)
                                                    },
                                                    onOpenStorage = {
                                                        sharedRouteOrigin = SidebarDestination.More
                                                        navController.navigate(Routes.STORAGE)
                                                    },
                                                    onOpenBackup = {
                                                        sharedRouteOrigin = SidebarDestination.More
                                                        navController.navigate(Routes.BACKUP)
                                                    },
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
                                        onFollowRefreshDelays = viewModel::followRefreshProxyDelays,
                                        onUpdateProvider = viewModel::updateProvider,
                                        onSortChange = viewModel::setProxySort,
                                        onDensityChange = viewModel::setProxyRowDensity,
                                        onExcludeNotSelectableChange = viewModel::setProxyExcludeNotSelectable,
                                        isScreenVisible = currentRoute == Routes.PROXIES && activePageSheet == null,
                                        initialFocusGroup = proxyFocusGroup,
                                    )
                                }

                                composable(Routes.RULES) {
                                    RulesScreen(
                                        state = state,
                                        onBack = if (adaptiveLayout.isTabletLandscape) null else ({ navController.popBackStack() }),
                                        onRefreshRules = viewModel::refreshRulesForActiveProfile,
                                        onOpenProxies = { target ->
                                            proxyFocusGroup = target
                                            navController.navigate(Routes.PROXIES)
                                        },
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
                                        onOpenOverrides = {
                                            sharedRouteOrigin = SidebarDestination.Profiles
                                            navController.navigate(Routes.OVERRIDE_SETTINGS)
                                        },
                                        onEnsureNodeCounts = viewModel::refreshProfileNodeCounts,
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
                                        liveLogsFlow = viewModel.liveLogs,
                                        initialTab = activityInitialTab,
                                        onBack = if (adaptiveLayout.isTabletLandscape) null else ({ navController.popBackStack() }),
                                        onRefreshConnections = viewModel::refreshConnections,
                                        onCloseConnection = viewModel::closeConnection,
                                        onCloseAllConnections = viewModel::closeAllConnections,
                                        onToggleRequestsPaused = viewModel::setRequestsPaused,
                                        onClearRequestHistory = viewModel::clearRequestHistory,
                                        onToggleLogRecording = { enabled ->
                                            viewModel.setLogRecordingEnabled(enabled)
                                        },
                                        onSelectLogRetention = { retention ->
                                            viewModel.setLogRetention(retention)
                                        },
                                        onSelectLogSeverityFilter = viewModel::setLogSeverityFilter,
                                        onSelectKernelLogLevel = viewModel::setKernelLogLevel,
                                        onEnsureLogsLoaded = viewModel::ensurePersistedLogsLoaded,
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
                                        isRunning = state.isRunning,
                                        onBack = { navController.popBackStack() },
                                        onApplyIfRunning = viewModel::applyAccessControlIfRunning,
                                        onFeedback = { msg -> viewModel.showFeedback(msg) },
                                    )
                                }

                                composable(Routes.OVERRIDE_SETTINGS) {
                                    OverrideSettingsScreen(
                                        state = state,
                                        onBack = { navController.popBackStack() },
                                        onSaveOverride = viewModel::savePersistOverride,
                                        onClearOverride = viewModel::clearPersistOverride,
                                        onFeedback = { msg, isErr -> viewModel.showFeedback(msg, isErr) },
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
                                        onOpenLicenses = { navController.navigate(Routes.LICENSES) },
                                        onFeedback = { msg, isErr -> viewModel.showFeedback(msg, isErr) },
                                    )
                                }

                                composable(Routes.LICENSES) {
                                    OpenSourceLicensesScreen(
                                        onBack = { navController.popBackStack() },
                                        onFeedback = { msg, isErr -> viewModel.showFeedback(msg, isErr) },
                                    )
                                }
                            }

                            // Unified near-full-height Apple bottom-up page sheet for Configuration Center, Proxies, and Rules (phone / portrait)
                            var renderedPageSheet by remember { mutableStateOf<HomePageSheet?>(null) }
                            LaunchedEffect(activePageSheet) {
                                if (activePageSheet != null) {
                                    renderedPageSheet = activePageSheet
                                }
                            }

                            IosPageSheetHost(
                                visible = activePageSheet != null && !adaptiveLayout.isTabletLandscape,
                                onDismiss = {
                                    activePageSheet = null
                                    rulesSheetPushedProxyGroup = null
                                },
                            ) { headerDragModifier, requestAnimatedDismiss ->
                                when (renderedPageSheet) {
                                    HomePageSheet.Profiles -> ProfilesScreen(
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
                                            activePageSheet = null
                                            filesTargetProfile = p
                                            navController.navigate(Routes.PROFILE_FILES)
                                        },
                                        onOpenOverrides = {
                                            returnToProfileCenter = true
                                            activePageSheet = null
                                            navController.navigate(Routes.OVERRIDE_SETTINGS)
                                        },
                                        onEnsureNodeCounts = viewModel::refreshProfileNodeCounts,
                                        pendingExternalImport = pendingExternalImport,
                                        onConsumeExternalImport = { pendingExternalImport = null },
                                        showSheetGrabber = true,
                                        headerDragModifier = headerDragModifier,
                                    )
                                    HomePageSheet.Proxies -> ProxiesScreen(
                                        state = state,
                                        onBack = requestAnimatedDismiss,
                                        onSelectProxy = viewModel::selectProxy,
                                        onTestGroup = viewModel::testGroupDelay,
                                        onTestSingleNode = viewModel::testSingleProxy,
                                        onSweepAll = viewModel::sweepAllProxies,
                                        onRefresh = viewModel::refreshClashState,
                                        onFollowRefreshDelays = viewModel::followRefreshProxyDelays,
                                        onUpdateProvider = viewModel::updateProvider,
                                        onSortChange = viewModel::setProxySort,
                                        onDensityChange = viewModel::setProxyRowDensity,
                                        onExcludeNotSelectableChange = viewModel::setProxyExcludeNotSelectable,
                                        isScreenVisible = activePageSheet == HomePageSheet.Proxies && !adaptiveLayout.isTabletLandscape,
                                        isSheetClose = true,
                                        showSheetGrabber = true,
                                        headerDragModifier = headerDragModifier,
                                    )
                                    HomePageSheet.Rules -> {
                                        // Inside Rules sheet, tapping "在代理中打开「xxx」" pushes Proxies right-to-left & steps back cleanly
                                        BackHandler(enabled = rulesSheetPushedProxyGroup != null) {
                                            rulesSheetPushedProxyGroup = null
                                        }
                                        AnimatedContent(
                                            targetState = rulesSheetPushedProxyGroup,
                                            modifier = Modifier.fillMaxSize(),
                                            transitionSpec = {
                                                if (targetState != null) {
                                                    ContentTransform(
                                                        targetContentEnter = slideInHorizontally(
                                                            initialOffsetX = { it },
                                                            animationSpec = IosMotion.navigationPushTween(),
                                                        ),
                                                        initialContentExit = slideOutHorizontally(
                                                            targetOffsetX = { -it / 4 },
                                                            animationSpec = IosMotion.navigationPushTween(),
                                                        ) + fadeOut(
                                                            animationSpec = IosMotion.navigationPushTween(),
                                                            targetAlpha = IosMotion.NavigationParallaxDimAlpha,
                                                        ),
                                                        targetContentZIndex = 1f,
                                                    )
                                                } else {
                                                    ContentTransform(
                                                        targetContentEnter = slideInHorizontally(
                                                            initialOffsetX = { -it / 4 },
                                                            animationSpec = IosMotion.navigationPushTween(),
                                                        ) + fadeIn(
                                                            animationSpec = IosMotion.navigationPushTween(),
                                                            initialAlpha = IosMotion.NavigationParallaxDimAlpha,
                                                        ),
                                                        initialContentExit = slideOutHorizontally(
                                                            targetOffsetX = { it },
                                                            animationSpec = IosMotion.navigationPushTween(),
                                                        ),
                                                        targetContentZIndex = 0f,
                                                    )
                                                }
                                            },
                                            label = "rulesSheetPushProxies",
                                        ) { pushedGroup ->
                                            if (pushedGroup != null) {
                                                ProxiesScreen(
                                                    state = state,
                                                    onBack = { rulesSheetPushedProxyGroup = null },
                                                    onSelectProxy = viewModel::selectProxy,
                                                    onTestGroup = viewModel::testGroupDelay,
                                                    onTestSingleNode = viewModel::testSingleProxy,
                                                    onSweepAll = viewModel::sweepAllProxies,
                                                    onRefresh = viewModel::refreshClashState,
                                                    onFollowRefreshDelays = viewModel::followRefreshProxyDelays,
                                                    onUpdateProvider = viewModel::updateProvider,
                                                    onSortChange = viewModel::setProxySort,
                                                    onDensityChange = viewModel::setProxyRowDensity,
                                                    onExcludeNotSelectableChange = viewModel::setProxyExcludeNotSelectable,
                                                    isScreenVisible = activePageSheet == HomePageSheet.Rules &&
                                                        rulesSheetPushedProxyGroup != null &&
                                                        !adaptiveLayout.isTabletLandscape,
                                                    isSheetClose = false,
                                                    showSheetGrabber = true,
                                                    headerDragModifier = headerDragModifier,
                                                    initialFocusGroup = pushedGroup,
                                                )
                                            } else {
                                                RulesScreen(
                                                    state = state,
                                                    onBack = requestAnimatedDismiss,
                                                    onRefreshRules = viewModel::refreshRulesForActiveProfile,
                                                    onOpenProxies = { target ->
                                                        rulesSheetPushedProxyGroup = target ?: ""
                                                    },
                                                    onUpdateProvider = viewModel::updateProvider,
                                                    isSheetClose = true,
                                                    showSheetGrabber = true,
                                                    headerDragModifier = headerDragModifier,
                                                )
                                            }
                                        }
                                    }
                                    null -> Unit
                                }
                            }

                            // Unified content-pane-scoped sheet overlay host (modal/option/confirm sheets)
                            IosSheetOverlayHost(controller = sheetController)

                            // Top feedback capsule banner scoped to main content pane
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
    }
}

/**
 * Unified iOS near-full-height bottom-up page sheet host (used by Configuration Center, Proxies, and Rules):
 * - Slides smoothly upward with [IosMotion.ProfileCenterSheetSpring] (response ≈ 0.48s, damping = 0.88)
 * - Dismisses smoothly with [IosMotion.ProfileCenterDismissTween] (360ms iOS deceleration curve)
 * - Synced dimmed scrim rendered in draw phase (zero per-frame recomposition)
 * - Interactive drag-to-dismiss on top grabber + header bar with distance/velocity threshold & rebound
 * - Scoped inside main content pane so tablet landscape sidebar is never covered or flickered
 */
@Composable
private fun IosPageSheetHost(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable (headerDragModifier: Modifier, requestAnimatedDismiss: () -> Unit) -> Unit,
) {
    val palette = LocalClashPalette.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val revealProgress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(with(density) { 780.dp.toPx() }) }
    var isMounted by remember { mutableStateOf(visible) }
    var isDismissing by remember { mutableStateOf(false) }

    val minDismissDragPx = with(density) { 140.dp.toPx() }
    val flingDismissVelocityPx = with(density) { 950.dp.toPx() }
    val maxUpwardOverdragPx = with(density) { 20.dp.toPx() }

    val imeInsets = WindowInsets.ime
    val isImeVisible by remember(imeInsets, density) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
    val latestIsImeVisible by rememberUpdatedState(isImeVisible)

    val hideKeyboard: () -> Unit = remember(focusManager, keyboardController) {
        {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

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
            hideKeyboard()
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
        hideKeyboard()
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

    // Stay enabled while mounted so back is consumed during the exit
    // animation (visible flips false first when dismissed externally);
    // requestAnimatedDismiss is guarded by !visible / isDismissing.
    BackHandler(enabled = visible || isMounted) {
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
                hideKeyboard()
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
                onClick = {
                    if (latestIsImeVisible) {
                        hideKeyboard()
                    } else {
                        requestAnimatedDismiss()
                    }
                },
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
