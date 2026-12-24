package com.github.kr328.clash.ui

import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
    val isAtRoot = backStackEntry?.destination?.route == Routes.ROOT

    fun openLogs() {
        val intent = if (LogcatService.running) {
            LogcatActivity::class.intent
        } else {
            LogsActivity::class.intent
        }
        context.startActivity(intent)
    }

    ClashLightTheme(accent = state.accent) {
        val palette = LocalClashPalette.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas),
        ) {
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
                                state = state,
                                onToggleClash = onToggleClash,
                                onSelectMode = viewModel::setOutboundMode,
                                onSelectProfile = viewModel::selectProfile,
                                onOpenProfiles = { navController.navigate(Routes.PROFILES) },
                                onOpenProxies = { navController.navigate(Routes.PROXIES) },
                                onOpenRules = { navController.navigate(Routes.RULES) },
                            )
                            MainTab.Tools -> ToolsScreen(
                                state = state,
                                onOpenActivity = { navController.navigate(Routes.ACTIVITY) },
                                onOpenDnsQuery = { navController.navigate(Routes.DNS_QUERY) },
                                onOpenLanShare = { navController.navigate(Routes.LAN_SHARE) },
                                onOpenRuntimeStatus = { navController.navigate(Routes.RUNTIME) },
                                onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                                onOpenLogs = ::openLogs,
                            )
                            MainTab.More -> MoreScreen(
                                state = state,
                                onOpenVpnSettings = { navController.navigate(Routes.VPN_SETTINGS) },
                                onOpenAccessControl = {
                                    context.startActivity(AccessControlActivity::class.intent)
                                },
                                onOpenProfiles = { navController.navigate(Routes.PROFILES) },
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
                                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                            )
                        }
                    }
                }

                composable(Routes.PROXIES) {
                    ProxiesScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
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
                        state = state,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.PROFILES) {
                    ProfilesScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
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
                        onBack = { navController.popBackStack() },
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
                        state = state,
                        onBack = { navController.popBackStack() },
                        onRefresh = viewModel::refreshLanShare,
                        onSave = viewModel::saveLanShare,
                        onCopied = { msg -> viewModel.showFeedback(msg) },
                    )
                }

                composable(Routes.RUNTIME) {
                    RuntimeStatusScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onForceGc = viewModel::requestCoreGc,
                        onRestartCore = viewModel::restartCoreIfRunning,
                        onRefresh = viewModel::refreshClashState,
                    )
                }

                composable(Routes.PROVIDERS) {
                    ProvidersScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onUpdateProvider = viewModel::updateProvider,
                        onUpdateAll = viewModel::updateAllProviders,
                        onRefresh = viewModel::refreshClashState,
                    )
                }

                composable(Routes.VPN_SETTINGS) {
                    VpnSettingsScreen(
                        state = state,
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
                        state = state,
                        uiStore = viewModel.uiStore,
                        serviceStore = viewModel.serviceStore,
                        onBack = { navController.popBackStack() },
                        onSetSpeedUnit = viewModel::setSpeedUnit,
                        onHideFromRecentsChanged = onHideFromRecentsChanged,
                        onFeedback = { viewModel.showFeedback(it) },
                    )
                }

                composable(Routes.APPEARANCE) {
                    AppearanceScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onSelectAccent = viewModel::setAccent,
                    )
                }

                composable(Routes.GEO_RESOURCES) {
                    GeoResourcesScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onOpenLegacyGeoImport = {
                            context.startActivity(MetaFeatureSettingsActivity::class.intent)
                        },
                        onRefresh = viewModel::refreshStorageAndGeo,
                    )
                }

                composable(Routes.STORAGE) {
                    StorageScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onRefresh = viewModel::refreshStorageAndGeo,
                        onClearLogs = viewModel::clearLogsCache,
                        onClearPending = viewModel::clearPendingCache,
                        onOpenProfiles = { navController.navigate(Routes.PROFILES) },
                    )
                }

                composable(Routes.ABOUT) {
                    AboutScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                    )
                }
            }

            AnimatedVisibility(
                visible = isAtRoot,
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
                message = state.feedbackMessage,
                isError = state.feedbackIsError,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}
