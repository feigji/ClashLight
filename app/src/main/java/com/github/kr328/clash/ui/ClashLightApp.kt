package com.github.kr328.clash.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.github.kr328.clash.AccessControlActivity
import com.github.kr328.clash.FilesActivity
import com.github.kr328.clash.LogcatActivity
import com.github.kr328.clash.LogcatService
import com.github.kr328.clash.LogsActivity
import com.github.kr328.clash.MetaFeatureSettingsActivity
import com.github.kr328.clash.OverrideSettingsActivity
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.common.util.setUUID
import com.github.kr328.clash.ui.components.ClashFeedbackBanner
import com.github.kr328.clash.ui.components.FloatingCapsuleTabBar
import com.github.kr328.clash.ui.components.MainTab
import com.github.kr328.clash.ui.layout.ClashTabletSidebar
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.layout.SidebarDestination
import com.github.kr328.clash.ui.layout.computeClashAdaptiveLayout
import com.github.kr328.clash.ui.screens.AboutScreen
import com.github.kr328.clash.ui.screens.AppearanceScreen
import com.github.kr328.clash.ui.screens.ClientSettingsScreen
import com.github.kr328.clash.ui.screens.GeoResourcesScreen
import com.github.kr328.clash.ui.screens.HomeScreen
import com.github.kr328.clash.ui.screens.LanShareScreen
import com.github.kr328.clash.ui.screens.MoreScreen
import com.github.kr328.clash.ui.screens.ProfilesScreen
import com.github.kr328.clash.ui.screens.ProvidersScreen
import com.github.kr328.clash.ui.screens.ProxiesScreen
import com.github.kr328.clash.ui.screens.RulesScreen
import com.github.kr328.clash.ui.screens.RuntimeStatusScreen
import com.github.kr328.clash.ui.screens.StagePlaceholderScreen
import com.github.kr328.clash.ui.screens.StorageScreen
import com.github.kr328.clash.ui.screens.ToolsScreen
import com.github.kr328.clash.ui.screens.VpnSettingsScreen
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.ClashViewModel
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashLightTheme
import com.github.kr328.clash.ui.theme.LocalClashPalette

private object Routes {
    const val ROOT = "root"
    const val PROXIES = "proxies"
    const val RULES = "rules"
    const val PROFILES = "profiles"
    const val ACTIVITY = "activity"
    const val DNS_QUERY = "dns_query"
    const val LAN_SHARE = "lan_share"
    const val RUNTIME = "runtime"
    const val PROVIDERS = "providers"
    const val VPN_SETTINGS = "vpn_settings"
    const val CLIENT_SETTINGS = "client_settings"
    const val APPEARANCE = "appearance"
    const val GEO_RESOURCES = "geo_resources"
    const val STORAGE = "storage"
    const val ABOUT = "about"
}

private val IosPushEasing = CubicBezierEasing(0.28f, 0.11f, 0.25f, 1.0f)

@Composable
fun ClashLightApp(
    viewModel: ClashViewModel,
    onToggleClash: () -> Unit,
    onHideFromRecentsChanged: (Boolean) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val navController = rememberNavController()
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.Home) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.ROOT
    val isAtRoot = currentRoute == Routes.ROOT

    // Hoisted saveable scroll states survive portrait <-> tablet-landscape switches seamlessly.
    val homeListState = rememberLazyListState()
    val toolsListState = rememberLazyListState()
    val moreListState = rememberLazyListState()
    val proxiesListState = rememberLazyListState()
    val rulesListState = rememberLazyListState()
    val profilesListState = rememberLazyListState()

    val currentOnToggleClash by rememberUpdatedState(onToggleClash)
    val currentOnHideFromRecentsChanged by rememberUpdatedState(onHideFromRecentsChanged)

    fun openLogs() {
        val intent = if (LogcatService.running) {
            LogcatActivity::class.intent
        } else {
            LogsActivity::class.intent
        }
        context.startActivity(intent)
    }

    fun navigateSidebarRoot(route: String, tab: MainTab) {
        selectedTab = tab
        if (route == Routes.ROOT) {
            navController.popBackStack(Routes.ROOT, inclusive = false)
        } else if (navController.currentBackStackEntry?.destination?.route != route) {
            navController.navigate(route) {
                popUpTo(Routes.ROOT) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    val activeSidebarDestination = when (currentRoute) {
        Routes.PROXIES -> SidebarDestination.Proxies
        Routes.RULES -> SidebarDestination.Rules
        Routes.ACTIVITY -> SidebarDestination.Activity
        Routes.PROFILES -> SidebarDestination.Profiles
        Routes.ABOUT -> SidebarDestination.About
        Routes.LAN_SHARE, Routes.DNS_QUERY, Routes.RUNTIME, Routes.PROVIDERS -> SidebarDestination.Tools
        Routes.VPN_SETTINGS, Routes.CLIENT_SETTINGS, Routes.APPEARANCE,
        Routes.GEO_RESOURCES, Routes.STORAGE,
        -> SidebarDestination.More
        else -> when (selectedTab) {
            MainTab.Home -> SidebarDestination.Home
            MainTab.Tools -> SidebarDestination.Tools
            MainTab.More -> SidebarDestination.More
        }
    }

    // Single NavHost wrapped in movableContentOf so switching between compact and sidebar shells
    // on rotation moves the live composition tree without losing backstack, tab, or scroll state.
    val mainDetailContent = remember {
        movableContentOf<ClashUiState, Boolean> { currentState, atRoot ->
            val layout = LocalClashAdaptiveLayout.current
            val rootBackOrNull: (() -> Unit)? = if (layout.isTabletLandscape) {
                null
            } else {
                { navController.popBackStack() }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.ROOT,
                    enterTransition = {
                        slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = tween(260, easing = IosPushEasing),
                        ) + fadeIn(tween(220))
                    },
                    exitTransition = {
                        slideOutHorizontally(
                            targetOffsetX = { -it / 4 },
                            animationSpec = tween(260, easing = IosPushEasing),
                        ) + fadeOut(tween(220))
                    },
                    popEnterTransition = {
                        slideInHorizontally(
                            initialOffsetX = { -it / 4 },
                            animationSpec = tween(260, easing = IosPushEasing),
                        ) + fadeIn(tween(220))
                    },
                    popExitTransition = {
                        slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = tween(260, easing = IosPushEasing),
                        ) + fadeOut(tween(220))
                    },
                ) {
                    composable(Routes.ROOT) {
                        Crossfade(
                            targetState = selectedTab,
                            animationSpec = tween(180),
                            label = "rootTabCrossfade",
                        ) { tab ->
                            when (tab) {
                                MainTab.Home -> HomeScreen(
                                    state = currentState,
                                    listState = homeListState,
                                    onToggleClash = { currentOnToggleClash() },
                                    onSelectMode = viewModel::setOutboundMode,
                                    onSelectProfile = viewModel::selectProfile,
                                    onOpenProfiles = {
                                        if (layout.isTabletLandscape) {
                                            navigateSidebarRoot(Routes.PROFILES, MainTab.More)
                                        } else {
                                            navController.navigate(Routes.PROFILES)
                                        }
                                    },
                                    onOpenProxies = {
                                        if (layout.isTabletLandscape) {
                                            navigateSidebarRoot(Routes.PROXIES, MainTab.Home)
                                        } else {
                                            navController.navigate(Routes.PROXIES)
                                        }
                                    },
                                    onOpenRules = {
                                        if (layout.isTabletLandscape) {
                                            navigateSidebarRoot(Routes.RULES, MainTab.Home)
                                        } else {
                                            navController.navigate(Routes.RULES)
                                        }
                                    },
                                )
                                MainTab.Tools -> ToolsScreen(
                                    state = currentState,
                                    listState = toolsListState,
                                    onOpenActivity = {
                                        if (layout.isTabletLandscape) {
                                            navigateSidebarRoot(Routes.ACTIVITY, MainTab.Tools)
                                        } else {
                                            navController.navigate(Routes.ACTIVITY)
                                        }
                                    },
                                    onOpenDnsQuery = { navController.navigate(Routes.DNS_QUERY) },
                                    onOpenLanShare = { navController.navigate(Routes.LAN_SHARE) },
                                    onOpenRuntimeStatus = { navController.navigate(Routes.RUNTIME) },
                                    onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                                    onOpenLogs = ::openLogs,
                                )
                                MainTab.More -> MoreScreen(
                                    state = currentState,
                                    listState = moreListState,
                                    onOpenVpnSettings = { navController.navigate(Routes.VPN_SETTINGS) },
                                    onOpenAccessControl = {
                                        context.startActivity(AccessControlActivity::class.intent)
                                    },
                                    onOpenProfiles = {
                                        if (layout.isTabletLandscape) {
                                            navigateSidebarRoot(Routes.PROFILES, MainTab.More)
                                        } else {
                                            navController.navigate(Routes.PROFILES)
                                        }
                                    },
                                    onOpenOverrides = {
                                        context.startActivity(OverrideSettingsActivity::class.intent)
                                    },
                                    onOpenMetaFeatures = {
                                        context.startActivity(MetaFeatureSettingsActivity::class.intent)
                                    },
                                    onOpenClientSettings = { navController.navigate(Routes.CLIENT_SETTINGS) },
                                    onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
                                    onOpenGeoResources = { navController.navigate(Routes.GEO_RESOURCES) },
                                    onOpenStorage = { navController.navigate(Routes.STORAGE) },
                                    onOpenAbout = {
                                        if (layout.isTabletLandscape) {
                                            navigateSidebarRoot(Routes.ABOUT, MainTab.More)
                                        } else {
                                            navController.navigate(Routes.ABOUT)
                                        }
                                    },
                                )
                            }
                        }
                    }

                    composable(Routes.PROXIES) {
                        ProxiesScreen(
                            state = currentState,
                            listState = proxiesListState,
                            onBack = rootBackOrNull,
                            onSelectProxy = viewModel::selectProxy,
                            onTestGroup = viewModel::testGroupDelay,
                            onSetSort = viewModel::setProxySort,
                            onSetColumns = viewModel::setProxyColumns,
                            onSetExcludeNotSelectable = viewModel::setProxyExcludeNotSelectable,
                            onRefresh = viewModel::refreshClashState,
                        )
                    }

                    composable(Routes.RULES) {
                        RulesScreen(
                            state = currentState,
                            listState = rulesListState,
                            onBack = rootBackOrNull,
                        )
                    }

                    composable(Routes.PROFILES) {
                        ProfilesScreen(
                            state = currentState,
                            listState = profilesListState,
                            onBack = rootBackOrNull,
                            onRefresh = viewModel::refreshProfiles,
                            onSelectProfile = viewModel::selectProfile,
                            onUpdateProfile = viewModel::updateSingleProfile,
                            onUpdateAll = viewModel::updateAllProfiles,
                            onDeleteProfile = viewModel::deleteProfile,
                            onCloneProfile = viewModel::cloneProfile,
                            onBrowseFiles = { profile ->
                                context.startActivity(FilesActivity::class.intent.setUUID(profile.uuid))
                            },
                            onImportUrl = viewModel::importUrlProfile,
                            onImportFile = viewModel::importLocalFileProfile,
                            onEditProfile = viewModel::updateProfileProperties,
                            onShowMessage = { msg, err -> viewModel.showFeedback(msg, err) },
                        )
                    }

                    composable(Routes.ACTIVITY) {
                        StagePlaceholderScreen(
                            title = "活动",
                            stageBadge = "阶段 2 实现",
                            description = "活动连接列表、按目标/进程筛选及单个/全部断连将在阶段 2 通过内核薄桥接（不改 mihomo 子模块）接入。当前可直接打开实时与历史日志查看运行明细。",
                            icon = Icons.Rounded.MonitorHeart,
                            iconColor = ClashColors.BadgeCyan,
                            onBack = rootBackOrNull,
                            actionLabel = "打开实时与历史日志",
                            onAction = ::openLogs,
                        )
                    }

                    composable(Routes.DNS_QUERY) {
                        StagePlaceholderScreen(
                            title = "DNS 查询",
                            stageBadge = "阶段 2 实现",
                            description = "域名 A/AAAA/CNAME/TXT/MX 解析探测以及一键清除 DNS / Fake-IP 缓存将在阶段 2 接入 mihomo resolver 薄桥接后启用。",
                            icon = Icons.Rounded.Search,
                            iconColor = ClashColors.BadgeTeal,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(Routes.LAN_SHARE) {
                        LanShareScreen(
                            state = currentState,
                            onBack = { navController.popBackStack() },
                            onRefresh = viewModel::refreshLanShare,
                            onSave = viewModel::saveLanShare,
                            onCopied = { msg -> viewModel.showFeedback(msg) },
                        )
                    }

                    composable(Routes.RUNTIME) {
                        RuntimeStatusScreen(
                            state = currentState,
                            onBack = { navController.popBackStack() },
                            onForceGc = viewModel::requestCoreGc,
                            onRestartCore = viewModel::restartCoreIfRunning,
                            onRefresh = viewModel::refreshClashState,
                        )
                    }

                    composable(Routes.PROVIDERS) {
                        ProvidersScreen(
                            state = currentState,
                            onBack = { navController.popBackStack() },
                            onUpdateProvider = viewModel::updateProvider,
                            onUpdateAll = viewModel::updateAllProviders,
                            onRefresh = viewModel::refreshClashState,
                        )
                    }

                    composable(Routes.VPN_SETTINGS) {
                        VpnSettingsScreen(
                            state = currentState,
                            uiStore = viewModel.uiStore,
                            serviceStore = viewModel.serviceStore,
                            onBack = { navController.popBackStack() },
                            onOpenAccessControl = {
                                context.startActivity(AccessControlActivity::class.intent)
                            },
                        )
                    }

                    composable(Routes.CLIENT_SETTINGS) {
                        ClientSettingsScreen(
                            state = currentState,
                            uiStore = viewModel.uiStore,
                            serviceStore = viewModel.serviceStore,
                            onBack = { navController.popBackStack() },
                            onSetSpeedUnit = viewModel::setSpeedUnit,
                            onHideFromRecentsChanged = { currentOnHideFromRecentsChanged(it) },
                            onFeedback = { viewModel.showFeedback(it) },
                        )
                    }

                    composable(Routes.APPEARANCE) {
                        AppearanceScreen(
                            state = currentState,
                            onBack = { navController.popBackStack() },
                            onSelectAccent = viewModel::setAccent,
                        )
                    }

                    composable(Routes.GEO_RESOURCES) {
                        GeoResourcesScreen(
                            state = currentState,
                            onBack = { navController.popBackStack() },
                            onOpenLegacyGeoImport = {
                                context.startActivity(MetaFeatureSettingsActivity::class.intent)
                            },
                            onRefresh = viewModel::refreshStorageAndGeo,
                        )
                    }

                    composable(Routes.STORAGE) {
                        StorageScreen(
                            state = currentState,
                            onBack = { navController.popBackStack() },
                            onRefresh = viewModel::refreshStorageAndGeo,
                            onClearLogs = viewModel::clearLogsCache,
                            onClearPending = viewModel::clearPendingCache,
                            onOpenProfiles = {
                                if (layout.isTabletLandscape) {
                                    navigateSidebarRoot(Routes.PROFILES, MainTab.More)
                                } else {
                                    navController.navigate(Routes.PROFILES)
                                }
                            },
                        )
                    }

                    composable(Routes.ABOUT) {
                        AboutScreen(
                            state = currentState,
                            onBack = rootBackOrNull,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !layout.isTabletLandscape && atRoot,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(180)),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(140)),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    FloatingCapsuleTabBar(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it },
                    )
                }

                ClashFeedbackBanner(
                    message = currentState.feedbackMessage,
                    isError = currentState.feedbackIsError,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
    }

    ClashLightTheme(accent = state.accent) {
        val palette = LocalClashPalette.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas),
        ) {
            val adaptiveLayout = remember(maxWidth, maxHeight) {
                computeClashAdaptiveLayout(maxWidth = maxWidth, maxHeight = maxHeight)
            }

            CompositionLocalProvider(LocalClashAdaptiveLayout provides adaptiveLayout) {
                if (adaptiveLayout.isTabletLandscape) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        ClashTabletSidebar(
                            selected = activeSidebarDestination,
                            isRunning = state.isRunning,
                            activeProfileName = state.activeProfile?.name,
                            onSelect = { dest ->
                                when (dest) {
                                    SidebarDestination.Home -> navigateSidebarRoot(Routes.ROOT, MainTab.Home)
                                    SidebarDestination.Proxies -> navigateSidebarRoot(Routes.PROXIES, MainTab.Home)
                                    SidebarDestination.Rules -> navigateSidebarRoot(Routes.RULES, MainTab.Home)
                                    SidebarDestination.Activity -> navigateSidebarRoot(Routes.ACTIVITY, MainTab.Tools)
                                    SidebarDestination.Profiles -> navigateSidebarRoot(Routes.PROFILES, MainTab.More)
                                    SidebarDestination.Tools -> navigateSidebarRoot(Routes.ROOT, MainTab.Tools)
                                    SidebarDestination.More -> navigateSidebarRoot(Routes.ROOT, MainTab.More)
                                    SidebarDestination.About -> navigateSidebarRoot(Routes.ABOUT, MainTab.More)
                                }
                            },
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            mainDetailContent(state, isAtRoot)
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        mainDetailContent(state, isAtRoot)
                    }
                }
            }
        }
    }
}
