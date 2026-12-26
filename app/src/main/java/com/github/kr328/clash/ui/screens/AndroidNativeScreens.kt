package com.github.kr328.clash.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.common.util.grantPermissions
import com.github.kr328.clash.core.model.ConfigurationOverride
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.design.model.File as ProfileDocFile
import com.github.kr328.clash.remote.FilesClient
import com.github.kr328.clash.service.model.AccessControlMode
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashSegmentedControl
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.ClashWarningBannerCard
import com.github.kr328.clash.ui.components.IosBorderlessTextField
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosBounceLazyColumn
import com.github.kr328.clash.ui.components.IosConfirmSheet
import com.github.kr328.clash.ui.components.IosMotion
import com.github.kr328.clash.ui.components.IosToggleRow
import com.github.kr328.clash.ui.components.IosOptionItem
import com.github.kr328.clash.ui.components.IosOptionSheet
import com.github.kr328.clash.ui.components.IosPrimaryButton
import com.github.kr328.clash.ui.components.IosSwitch
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.components.iosPressScaleClickable
import com.github.kr328.clash.ui.components.iosRowClickable
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.ClashViewModel
import com.github.kr328.clash.ui.state.Ipv6CombinationAdvisor
import com.github.kr328.clash.ui.state.Ipv6MisconfigKind
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val OEM_GET_INSTALLED_APPS_PERMISSION = "com.android.permission.GET_INSTALLED_APPS"

private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
)

private fun isOemInstalledAppsPermissionDefined(pm: PackageManager): Boolean =
    runCatching { pm.getPermissionInfo(OEM_GET_INSTALLED_APPS_PERMISSION, 0) != null }.getOrDefault(false)

private fun enumerateInstalledApps(
    pm: PackageManager,
    selfPkg: String,
    selectedPackages: Set<String>,
): List<InstalledAppEntry> {
    val discovered = LinkedHashMap<String, ApplicationInfo>(128)

    // Source 1: getInstalledApplications(0) — avoid GET_META_DATA which can hit Binder 1MB TransactionTooLargeException
    runCatching {
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
        list.forEach { info ->
            if (info.packageName != selfPkg) {
                discovered[info.packageName] = info
            }
        }
    }

    // Source 2: fallback getInstalledPackages(0) if source 1 returned empty
    if (discovered.isEmpty()) {
        runCatching {
            val pkgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
            pkgs.forEach { pkg ->
                val info = pkg.applicationInfo
                if (info != null && pkg.packageName != selfPkg) {
                    discovered[pkg.packageName] = info
                }
            }
        }
    }

    // Source 3: queryIntentActivities(ACTION_MAIN + CATEGORY_LAUNCHER) — works via <queries> even on OEMs restricting getInstalledApplications
    runCatching {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        }
        activities.forEach { ri ->
            val info = ri.activityInfo?.applicationInfo
            if (info != null && info.packageName != selfPkg) {
                discovered.putIfAbsent(info.packageName, info)
            }
        }
    }

    return discovered.values
        .map { info ->
            val label = runCatching { pm.getApplicationLabel(info).toString() }
                .getOrDefault(info.packageName)
                .ifBlank { info.packageName }
            val isPureSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            InstalledAppEntry(
                packageName = info.packageName,
                label = label,
                isSystem = isPureSystem,
            )
        }
        .sortedWith(
            compareByDescending<InstalledAppEntry> { it.packageName in selectedPackages }
                .thenBy { it.label.lowercase() }
        )
}

/**
 * Android-only Per-App Split Tunneling screen in iOS design language.
 * Preserves 100% of ServiceStore.accessControlMode / accessControlPackages and applies changes to TunService.
 */
@Composable
fun AccessControlScreen(
    serviceStore: ServiceStore,
    isRunning: Boolean,
    onBack: () -> Unit,
    onApplyIfRunning: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val modes = listOf(
        AccessControlMode.AcceptAll,
        AccessControlMode.AcceptSelected,
        AccessControlMode.DenySelected,
    )
    val initialMode = remember { serviceStore.accessControlMode }
    val initialPackages = remember { serviceStore.accessControlPackages.toSet() }

    var selectedMode by remember { mutableStateOf(initialMode) }
    var selectedPackages by remember { mutableStateOf(initialPackages) }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var oemPermissionNeeded by remember { mutableStateOf(false) }
    val iconCache = remember {
        object : LruCache<String, ImageBitmap>(APP_ICON_CACHE_MAX_BYTES) {
            override fun sizeOf(key: String, value: ImageBitmap): Int {
                return (value.width * value.height * 4).coerceAtLeast(1)
            }
        }
    }

    val latestIsRunning by rememberUpdatedState(isRunning)
    val latestMode by rememberUpdatedState(selectedMode)
    val latestPackages by rememberUpdatedState(selectedPackages)
    val latestOnApply by rememberUpdatedState(onApplyIfRunning)

    // Auto-apply split-tunneling changes to running VPN when leaving screen (matches CMFA AccessControlActivity)
    DisposableEffect(Unit) {
        onDispose {
            val changed = latestMode != initialMode || latestPackages != initialPackages
            if (changed && latestIsRunning) {
                latestOnApply()
            }
        }
    }

    val oemPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        oemPermissionNeeded = !granted
        reloadNonce++
    }

    // Auto-reload when returning from System App Settings (e.g., after granting OEM GET_INSTALLED_APPS)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && apps.isEmpty()) {
                reloadNonce++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Request OEM GET_INSTALLED_APPS runtime permission (HyperOS / MIUI) if defined on device & not granted
    LaunchedEffect(Unit) {
        val pm = context.packageManager
        if (isOemInstalledAppsPermissionDefined(pm)) {
            val granted = ContextCompat.checkSelfPermission(context, OEM_GET_INSTALLED_APPS_PERMISSION) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                oemPermissionNeeded = true
                runCatching { oemPermissionLauncher.launch(OEM_GET_INSTALLED_APPS_PERMISSION) }
            }
        }
    }

    LaunchedEffect(reloadNonce) {
        isLoading = true
        val loaded = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            enumerateInstalledApps(pm, context.packageName, selectedPackages)
        }
        apps = loaded
        isLoading = false
        if (loaded.isNotEmpty()) {
            oemPermissionNeeded = false
        }
    }

    val visibleApps = remember(apps, showSystemApps, searchQuery, selectedPackages) {
        val q = searchQuery.trim()
        apps.filter { app ->
            (showSystemApps || !app.isSystem || app.packageName in selectedPackages) &&
                (q.isEmpty() || app.label.contains(q, ignoreCase = true) || app.packageName.contains(q, ignoreCase = true))
        }
    }

    val modeDescription = when (selectedMode) {
        AccessControlMode.AcceptAll -> "全部本机应用流量均经过代理。"
        AccessControlMode.AcceptSelected -> "仅下方勾选的应用经过代理，未勾选应用直接连接网络。"
        AccessControlMode.DenySelected -> "下方勾选的应用绕过代理直接连接网络，其余应用经过代理。"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        ClashTopBar(
            title = "按应用分流",
            onBack = onBack,
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
        )

        ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layout.horizontalPadding, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ClashSegmentedControl(
                    options = listOf("全部应用", "仅允许选中", "排除选中"),
                    selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0),
                    onSelect = { idx ->
                        selectedMode = modes[idx]
                        serviceStore.accessControlMode = selectedMode
                        onFeedback(
                            if (isRunning) "已切换分流模式，返回后自动重连生效"
                            else "已切换分流模式，下次启动连接生效"
                        )
                    },
                )

                Text(
                    text = modeDescription,
                    color = palette.textSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )

                if (selectedMode != AccessControlMode.AcceptAll) {
                    ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Search, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text("搜索应用名称或包名", color = palette.textSecondary, fontSize = 15.sp)
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 15.sp),
                                        cursorBrush = SolidColor(palette.accent),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "清除",
                                        tint = palette.textSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .iosPressScaleClickable(pressedScale = 0.85f) { searchQuery = "" },
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 0.5.dp, color = palette.divider)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "显示系统应用（已选 ${selectedPackages.size} 个 · 共 ${visibleApps.size} 个）",
                                    color = palette.textSecondary,
                                    fontSize = 13.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                IosSwitch(
                                    checked = showSystemApps,
                                    onCheckedChange = { showSystemApps = it },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedMode == AccessControlMode.AcceptAll) {
            IosBounceColumn(modifier = Modifier.weight(1f)) {
                ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                    Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding, vertical = 10.dp)) {
                        ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("所有应用均经过代理", color = palette.textPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "如需仅让部分应用走 VPN，或排除网银、局域网工具等应用直连，请在上方切换为「仅允许选中」或「排除选中」。",
                                    color = palette.textSecondary,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                )
                            }
                        }
                    }
                }
            }
        } else if (isLoading) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LatencySpinningArc(size = 24.dp, color = palette.accent)
                    Text("正在读取已安装应用…", color = palette.textSecondary, fontSize = 14.sp)
                }
            }
        } else if (visibleApps.isEmpty()) {
            IosBounceColumn(modifier = Modifier.weight(1f)) {
                ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                    Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding, vertical = 12.dp)) {
                        ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                when {
                                    apps.isEmpty() -> {
                                        Text(
                                            text = "未能读取已安装应用列表",
                                            color = palette.textPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "系统限制了「读取应用列表」权限。请在权限弹窗或系统应用权限设置中允许后重试。",
                                            color = palette.textSecondary,
                                            fontSize = 13.5.sp,
                                            lineHeight = 19.sp,
                                        )
                                        if (oemPermissionNeeded) {
                                            IosPrimaryButton(
                                                text = "请求应用列表权限",
                                                onClick = {
                                                    runCatching { oemPermissionLauncher.launch(OEM_GET_INSTALLED_APPS_PERMISSION) }
                                                },
                                            )
                                        }
                                        IosPrimaryButton(
                                            text = "打开系统权限设置",
                                            containerColor = palette.raisedFill,
                                            contentColor = palette.accent,
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(
                                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                            Uri.fromParts("package", context.packageName, null),
                                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                            },
                                        )
                                    }
                                    !showSystemApps && searchQuery.isBlank() -> {
                                        Text(
                                            text = "未发现非系统应用",
                                            color = palette.textPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "已读取 ${apps.size} 个系统应用，可开启上方「显示系统应用」查看全部。",
                                            color = palette.textSecondary,
                                            fontSize = 13.5.sp,
                                            lineHeight = 19.sp,
                                        )
                                        IosPrimaryButton(
                                            text = "显示系统应用",
                                            onClick = { showSystemApps = true },
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = "未找到匹配的应用",
                                            color = palette.textPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "请更换搜索关键词，或开启「显示系统应用」后重试。",
                                            color = palette.textSecondary,
                                            fontSize = 13.5.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val lastIndex = visibleApps.lastIndex
            IosBounceLazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = layout.horizontalPadding,
                    end = layout.horizontalPadding,
                    top = 4.dp,
                    bottom = layout.bottomBarClearance,
                ),
            ) {
                itemsIndexed(
                    items = visibleApps,
                    key = { _, item -> item.packageName },
                ) { idx, entry ->
                    val checked = entry.packageName in selectedPackages
                    val shape = when {
                        idx == 0 && idx == lastIndex -> RoundedCornerShape(ClashMetrics.RadiusGroupedCard)
                        idx == 0 -> RoundedCornerShape(topStart = ClashMetrics.RadiusGroupedCard, topEnd = ClashMetrics.RadiusGroupedCard)
                        idx == lastIndex -> RoundedCornerShape(bottomStart = ClashMetrics.RadiusGroupedCard, bottomEnd = ClashMetrics.RadiusGroupedCard)
                        else -> RoundedCornerShape(0.dp)
                    }

                    ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = shape,
                            color = palette.card,
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                AccessControlAppRow(
                                    entry = entry,
                                    checked = checked,
                                    iconCache = iconCache,
                                    onToggle = { nextChecked ->
                                        val next = if (nextChecked) {
                                            selectedPackages + entry.packageName
                                        } else {
                                            selectedPackages - entry.packageName
                                        }
                                        selectedPackages = next
                                        serviceStore.accessControlPackages = next
                                    },
                                )
                                if (idx < lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                                        thickness = 0.5.dp,
                                        color = palette.divider,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val APP_ICON_CACHE_MAX_BYTES = 2 * 1024 * 1024 // ~2 MB

@Composable
private fun AccessControlAppRow(
    entry: InstalledAppEntry,
    checked: Boolean,
    iconCache: LruCache<String, ImageBitmap>,
    onToggle: (Boolean) -> Unit,
) {
    val palette = LocalClashPalette.current
    val context = LocalContext.current
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = iconCache.get(entry.packageName),
        key1 = entry.packageName,
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val drawable = context.packageManager.getApplicationIcon(entry.packageName)
                    drawableToBitmap(drawable).asImageBitmap().also { bmp ->
                        iconCache.put(entry.packageName, bmp)
                    }
                }.getOrNull()
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosRowClickable { onToggle(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.raisedFill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Apps, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.label,
                color = palette.textPrimary,
                fontSize = 15.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.packageName,
                color = palette.textSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onToggle,
        )
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return Bitmap.createScaledBitmap(drawable.bitmap, 72, 72, true)
    }
    val bmp = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp
}

/**
 * iOS-style DNS Settings Screen (ClashDNSView.swift) bound directly to ConfigurationOverride.dns & hosts.
 */
@Composable
fun DnsSettingsScreen(
    state: ClashUiState,
    serviceStore: ServiceStore,
    onBack: () -> Unit,
    onSaveOverride: ((ConfigurationOverride) -> Unit, String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val dns = state.persistOverride.dns
    val allowIpv6 = remember { serviceStore.allowIpv6 }

    var enableOverride by remember(state.persistOverride) { mutableStateOf(dns.enable ?: false) }
    var preferH3 by remember(state.persistOverride) { mutableStateOf(dns.preferH3 ?: false) }
    var preferH3Touched by remember(state.persistOverride) { mutableStateOf(false) }
    var dnsIpv6 by remember(state.persistOverride) { mutableStateOf(dns.ipv6) }
    var showDnsIpv6Menu by remember { mutableStateOf(false) }
    var useHosts by remember(state.persistOverride) { mutableStateOf(dns.useHosts ?: true) }
    var useHostsTouched by remember(state.persistOverride) { mutableStateOf(false) }
    var appendSystemDns by remember(state.persistOverride) { mutableStateOf(state.persistOverride.app.appendSystemDns ?: true) }
    var appendSystemDnsTouched by remember(state.persistOverride) { mutableStateOf(false) }
    var enhancedMode by remember(state.persistOverride) { mutableStateOf(dns.enhancedMode ?: ConfigurationOverride.DnsEnhancedMode.FakeIp) }
    var enhancedModeTouched by remember(state.persistOverride) { mutableStateOf(false) }
    var nameserversText by remember(state.persistOverride) {
        mutableStateOf(dns.nameServer?.joinToString("\n").orEmpty())
    }
    var fallbackText by remember(state.persistOverride) {
        mutableStateOf(dns.fallback?.joinToString("\n").orEmpty())
    }

    val dnsIpv6Warnings = remember(
        allowIpv6,
        enableOverride,
        dnsIpv6,
        state.persistOverride.ipv6,
        state.activeProfileIpv6Facts,
    ) {
        Ipv6CombinationAdvisor.evaluateWarnings(
            allowIpv6 = allowIpv6,
            overrideCoreIpv6 = state.persistOverride.ipv6,
            overrideDnsEnable = if (enableOverride) true else null,
            overrideDnsIpv6 = if (enableOverride) dnsIpv6 else null,
            profileFacts = state.activeProfileIpv6Facts,
        ).filter { it.kind == Ipv6MisconfigKind.DnsAaaaWithoutTunnel }
    }

    val enhancedModes = listOf(
        ConfigurationOverride.DnsEnhancedMode.FakeIp,
        ConfigurationOverride.DnsEnhancedMode.Mapping,
        ConfigurationOverride.DnsEnhancedMode.None,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        ClashTopBar(
            title = "DNS 设置",
            onBack = onBack,
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
        )

        IosBounceColumn(modifier = Modifier.weight(1f)) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                ) {
                    if (state.persistOverrideCorrupted) {
                        ClashWarningBannerCard(
                            title = "覆写文件已损坏",
                            message = "检测到覆写文件（override.json）无法解析，当前按默认显示并已保留原文件；保存前将自动备份原文件，也可前往「配置覆写」清空重置。",
                            accentColor = ClashColors.StatusRed,
                        )
                    }

                    ClashGroupedSection(
                        footer = "开启后将为所有配置应用下方自定义 DNS 覆写；关闭则完全遵循配置原设。保存后将在下次连接时生效。",
                    ) {
                        IosToggleRow(
                            title = "覆写 DNS",
                            subtitle = "为全部配置自定义 DNS 解析策略",
                            checked = enableOverride,
                            onCheckedChange = { enableOverride = it },
                        )
                    }

                    if (enableOverride) {
                        ClashGroupedSection(title = "增强模式") {
                            Column(modifier = Modifier.padding(16.dp)) {
                                ClashSegmentedControl(
                                    options = listOf("Fake-IP", "Redir-Host", "普通"),
                                    selectedIndex = enhancedModes.indexOf(enhancedMode).coerceAtLeast(0),
                                    onSelect = {
                                        enhancedMode = enhancedModes[it]
                                        enhancedModeTouched = true
                                    },
                                )
                            }
                        }

                        ClashGroupedSection(
                            title = "上游服务器 (Nameserver)",
                            footer = "每行一个地址，留空则沿用配置文件。",
                        ) {
                            IosBorderlessTextField(
                                value = nameserversText,
                                onValueChange = { nameserversText = it },
                                label = "Nameserver",
                                placeholder = "https://dns.alidns.com/dns-query",
                                singleLine = false,
                                minLines = 2,
                                maxLines = 5,
                                monospace = true,
                                showClearButton = false,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.5.dp,
                                color = palette.divider,
                            )
                            IosBorderlessTextField(
                                value = fallbackText,
                                onValueChange = { fallbackText = it },
                                label = "Fallback（可选，每行一个）",
                                placeholder = "https://1.1.1.1/dns-query",
                                singleLine = false,
                                minLines = 2,
                                maxLines = 4,
                                monospace = true,
                                showClearButton = false,
                            )
                        }

                        ClashGroupedSection(title = "高级选项") {
                            ClashGroupedRow(
                                title = "DNS IPv6 解析",
                                subtitle = "默认跟随配置（内核默认关）；控制是否返回 AAAA 记录",
                                trailingText = formatTriState(dnsIpv6),
                                onClick = { showDnsIpv6Menu = true },
                            )
                            ClashRowDivider(startIndent = 16.dp)
                            IosToggleRow(
                                title = "优先 HTTP/3 (DoH3)",
                                subtitle = "对支持 H3 的 DoH 上游优先启用 QUIC",
                                checked = preferH3,
                                onCheckedChange = {
                                    preferH3 = it
                                    preferH3Touched = true
                                },
                            )
                            ClashRowDivider(startIndent = 16.dp)
                            IosToggleRow(
                                title = "启用本地 Hosts 映射",
                                subtitle = "读取配置中的 hosts 静态绑定",
                                checked = useHosts,
                                onCheckedChange = {
                                    useHosts = it
                                    useHostsTouched = true
                                },
                            )
                            ClashRowDivider(startIndent = 16.dp)
                            IosToggleRow(
                                title = "追加系统 DNS",
                                subtitle = "自动附加当前网络分配的系统 DNS",
                                checked = appendSystemDns,
                                onCheckedChange = {
                                    appendSystemDns = it
                                    appendSystemDnsTouched = true
                                },
                            )
                        }
                    }

                    dnsIpv6Warnings.forEach { warning ->
                        ClashWarningBannerCard(
                            title = warning.title,
                            message = warning.message,
                        )
                    }

                    IosPrimaryButton(
                        text = "保存 DNS 设置",
                        onClick = {
                            val nsList = nameserversText.lines().map { it.trim() }.filter { it.isNotEmpty() }.takeIf { it.isNotEmpty() }
                            val fbList = fallbackText.lines().map { it.trim() }.filter { it.isNotEmpty() }.takeIf { it.isNotEmpty() }
                            onSaveOverride({ o ->
                                o.dns.enable = if (enableOverride) true else null
                                if (enableOverride) {
                                    if (enhancedModeTouched || o.dns.enhancedMode != null) {
                                        o.dns.enhancedMode = enhancedMode
                                    }
                                    o.dns.ipv6 = dnsIpv6
                                    if (preferH3Touched || o.dns.preferH3 != null) {
                                        o.dns.preferH3 = preferH3
                                    }
                                    if (useHostsTouched || o.dns.useHosts != null) {
                                        o.dns.useHosts = useHosts
                                    }
                                    o.dns.nameServer = nsList
                                    o.dns.fallback = fbList
                                    if (appendSystemDnsTouched || o.app.appendSystemDns != null) {
                                        o.app.appendSystemDns = appendSystemDns
                                    }
                                } else {
                                    // Clear every DNS override subfield so turning off DNS override leaves zero residue
                                    o.dns.enable = null
                                    o.dns.preferH3 = null
                                    o.dns.listen = null
                                    o.dns.ipv6 = null
                                    o.dns.useHosts = null
                                    o.dns.enhancedMode = null
                                    o.dns.nameServer = null
                                    o.dns.fallback = null
                                    o.dns.defaultServer = null
                                    o.dns.fakeIpFilter = null
                                    o.dns.fakeIPFilterMode = null
                                    o.dns.nameserverPolicy = null
                                    o.dns.fallbackFilter.geoIp = null
                                    o.dns.fallbackFilter.geoIpCode = null
                                    o.dns.fallbackFilter.ipcidr = null
                                    o.dns.fallbackFilter.domain = null
                                    o.app.appendSystemDns = null
                                }
                            }, "DNS 覆写设置已保存，下次连接时生效")
                        },
                    )

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }

    if (showDnsIpv6Menu) {
        IosOptionSheet(
            title = "DNS IPv6 解析",
            subtitle = "跟随配置时不写入该覆写键，沿用配置文件设定（内核默认关闭）。",
            items = listOf(
                IosOptionItem(
                    title = "跟随配置",
                    subtitle = "不覆写，沿用配置文件或内核默认（关）",
                    selected = dnsIpv6 == null,
                    onClick = { dnsIpv6 = null },
                ),
                IosOptionItem(
                    title = "开",
                    subtitle = "强制允许内核返回 AAAA 记录",
                    selected = dnsIpv6 == true,
                    onClick = { dnsIpv6 = true },
                ),
                IosOptionItem(
                    title = "关",
                    subtitle = "强制禁止内核返回 AAAA 记录",
                    selected = dnsIpv6 == false,
                    onClick = { dnsIpv6 = false },
                ),
            ),
            onDismiss = { showDnsIpv6Menu = false },
        )
    }
}

/**
 * Pure Compose iOS-style Configuration Override screen (replaces legacy OverrideSettingsActivity XML).
 */
@Composable
fun OverrideSettingsScreen(
    state: ClashUiState,
    serviceStore: ServiceStore,
    onBack: () -> Unit,
    onSaveOverride: ((ConfigurationOverride) -> Unit, String) -> Unit,
    onClearOverride: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val o = state.persistOverride
    val allowIpv6 = remember { serviceStore.allowIpv6 }

    // Keep nullable tri-state values so opening and saving never pins untouched fields to defaults.
    var ipv6 by remember(o) { mutableStateOf(o.ipv6) }
    var unifiedDelay by remember(o) { mutableStateOf(o.unifiedDelay) }
    var tcpConcurrent by remember(o) { mutableStateOf(o.tcpConcurrent) }
    var geodataMode by remember(o) { mutableStateOf(o.geodataMode) }
    var snifferEnable by remember(o) { mutableStateOf(o.sniffer.enable) }
    var externalController by remember(o) { mutableStateOf(o.externalController.orEmpty()) }
    var secret by remember(o) { mutableStateOf(o.secret.orEmpty()) }
    var logLevel by remember(o) { mutableStateOf<LogMessage.Level?>(o.logLevel) }
    var findProcessMode by remember(o) { mutableStateOf<ConfigurationOverride.FindProcessMode?>(o.findProcessMode) }

    var activeTriStateEditor by remember { mutableStateOf<TriStateOverrideField?>(null) }
    var showLogLevelMenu by remember { mutableStateOf(false) }
    var showProcessMenu by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val coreIpv6Warnings = remember(
        allowIpv6,
        ipv6,
        state.persistOverride.dns.enable,
        state.persistOverride.dns.ipv6,
        state.activeProfileIpv6Facts,
    ) {
        Ipv6CombinationAdvisor.evaluateWarnings(
            allowIpv6 = allowIpv6,
            overrideCoreIpv6 = ipv6,
            overrideDnsEnable = state.persistOverride.dns.enable,
            overrideDnsIpv6 = state.persistOverride.dns.ipv6,
            profileFacts = state.activeProfileIpv6Facts,
        ).filter { it.kind == Ipv6MisconfigKind.TunnelWithoutCore }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        ClashTopBar(
            title = "配置覆写",
            onBack = onBack,
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
        )

        IosBounceColumn(modifier = Modifier.weight(1f)) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                ) {
                    if (state.persistOverrideCorrupted) {
                        ClashWarningBannerCard(
                            title = "覆写文件已损坏",
                            message = "检测到覆写文件（override.json）无法解析，当前按默认显示并已保留原文件；继续保存前将自动备份原文件，也可点按下方「清空全部配置覆写」重置。",
                            accentColor = ClashColors.StatusRed,
                        )
                    }

                    ClashGroupedSection(
                        title = "内核行为覆写",
                        footer = "未修改的项保持「跟随配置」不写入覆写。保存后将在下次连接时生效，不会中断当前连接。",
                    ) {
                        ClashGroupedRow(
                            title = "IPv6 流量支持",
                            subtitle = "默认跟随配置（内核默认开）；控制内核处理与转发 IPv6 连接",
                            trailingText = formatTriState(ipv6),
                            onClick = { activeTriStateEditor = TriStateOverrideField.Ipv6 },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "统一延迟 (Unified Delay)",
                            subtitle = "剔除握手差异，反映更真实的节点延迟",
                            trailingText = formatTriState(unifiedDelay),
                            onClick = { activeTriStateEditor = TriStateOverrideField.UnifiedDelay },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "TCP 并发连接",
                            subtitle = "对多 IP 目标并发尝试以降低建连时延",
                            trailingText = formatTriState(tcpConcurrent),
                            onClick = { activeTriStateEditor = TriStateOverrideField.TcpConcurrent },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "GeoData 模式",
                            subtitle = "启用 .dat 格式的 GeoIP / GeoSite 规则库",
                            trailingText = formatTriState(geodataMode),
                            onClick = { activeTriStateEditor = TriStateOverrideField.GeodataMode },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "域名嗅探 (Sniffer)",
                            subtitle = "从 TLS / HTTP 流量中还原真实目标域名",
                            trailingText = formatTriState(snifferEnable),
                            onClick = { activeTriStateEditor = TriStateOverrideField.SnifferEnable },
                        )
                    }

                    coreIpv6Warnings.forEach { warning ->
                        ClashWarningBannerCard(
                            title = warning.title,
                            message = warning.message,
                        )
                    }

                    ClashGroupedSection(title = "日志与进程匹配") {
                        ClashGroupedRow(
                            title = "日志级别",
                            trailingText = ClashViewModel.localizeKernelLogLevel(logLevel),
                            onClick = { showLogLevelMenu = true },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "进程匹配模式",
                            trailingText = findProcessMode?.name ?: "跟随配置",
                            onClick = { showProcessMenu = true },
                        )
                    }

                    ClashGroupedSection(title = "外部控制接口 (External Controller)") {
                        IosBorderlessTextField(
                            value = externalController,
                            onValueChange = { externalController = it },
                            label = "监听地址（留空关闭）",
                            placeholder = "127.0.0.1:9090",
                            singleLine = true,
                            monospace = true,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = palette.divider,
                        )
                        IosBorderlessTextField(
                            value = secret,
                            onValueChange = { secret = it },
                            label = "访问密钥 (Secret，可选)",
                            placeholder = "未设置",
                            singleLine = true,
                            monospace = true,
                        )
                    }

                    IosPrimaryButton(
                        text = "保存配置覆写",
                        onClick = {
                            onSaveOverride({ target ->
                                target.ipv6 = ipv6
                                target.unifiedDelay = unifiedDelay
                                target.tcpConcurrent = tcpConcurrent
                                target.geodataMode = geodataMode
                                target.sniffer.enable = snifferEnable
                                target.logLevel = logLevel
                                target.findProcessMode = findProcessMode
                                target.externalController = externalController.trim().ifBlank { null }
                                target.secret = secret.trim().ifBlank { null }
                            }, "配置覆写已保存，下次连接时生效")
                        },
                    )

                    ClashGroupedSection(title = "重置") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.DeleteForever,
                            iconColor = ClashColors.StatusRed,
                            title = "清空全部配置覆写",
                            subtitle = "恢复所有端口、DNS 与内核参数为配置文件默认值，下次连接时生效",
                            showChevron = false,
                            onClick = { showResetConfirm = true },
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }

    activeTriStateEditor?.let { field ->
        val currentValue = when (field) {
            TriStateOverrideField.Ipv6 -> ipv6
            TriStateOverrideField.UnifiedDelay -> unifiedDelay
            TriStateOverrideField.TcpConcurrent -> tcpConcurrent
            TriStateOverrideField.GeodataMode -> geodataMode
            TriStateOverrideField.SnifferEnable -> snifferEnable
        }
        val onUpdate: (Boolean?) -> Unit = { next ->
            when (field) {
                TriStateOverrideField.Ipv6 -> ipv6 = next
                TriStateOverrideField.UnifiedDelay -> unifiedDelay = next
                TriStateOverrideField.TcpConcurrent -> tcpConcurrent = next
                TriStateOverrideField.GeodataMode -> geodataMode = next
                TriStateOverrideField.SnifferEnable -> snifferEnable = next
            }
        }
        IosOptionSheet(
            title = field.title,
            subtitle = field.subtitle,
            items = listOf(
                IosOptionItem(
                    title = "跟随配置",
                    subtitle = field.followDescription,
                    selected = currentValue == null,
                    onClick = { onUpdate(null) },
                ),
                IosOptionItem(
                    title = "开",
                    subtitle = field.onDescription,
                    selected = currentValue == true,
                    onClick = { onUpdate(true) },
                ),
                IosOptionItem(
                    title = "关",
                    subtitle = field.offDescription,
                    selected = currentValue == false,
                    onClick = { onUpdate(false) },
                ),
            ),
            onDismiss = { activeTriStateEditor = null },
        )
    }

    if (showLogLevelMenu) {
        val options: List<LogMessage.Level?> = listOf(
            null,
            LogMessage.Level.Silent,
            LogMessage.Level.Error,
            LogMessage.Level.Warning,
            LogMessage.Level.Info,
            LogMessage.Level.Debug,
        )
        IosOptionSheet(
            title = "日志级别",
            items = options.map { lv ->
                IosOptionItem(
                    title = ClashViewModel.localizeKernelLogLevel(lv),
                    selected = logLevel == lv,
                    onClick = { logLevel = lv },
                )
            },
            onDismiss = { showLogLevelMenu = false },
        )
    }

    if (showProcessMenu) {
        val options: List<ConfigurationOverride.FindProcessMode?> =
            listOf(null) + ConfigurationOverride.FindProcessMode.entries
        IosOptionSheet(
            title = "进程匹配模式",
            subtitle = "跟随配置时不写入该覆写键，沿用配置文件设定。",
            items = options.map { mode ->
                IosOptionItem(
                    title = mode?.name ?: "跟随配置",
                    selected = findProcessMode == mode,
                    onClick = { findProcessMode = mode },
                )
            },
            onDismiss = { showProcessMenu = false },
        )
    }

    if (showResetConfirm) {
        IosConfirmSheet(
            title = "清空配置覆写",
            message = "确定清除全部已保存的覆写参数吗？清空后将在下次连接时生效。",
            confirmText = "清空",
            isDestructive = true,
            onDismiss = { showResetConfirm = false },
            onConfirm = {
                showResetConfirm = false
                onClearOverride()
            },
        )
    }
}

private enum class TriStateOverrideField(
    val title: String,
    val subtitle: String,
    val followDescription: String,
    val onDescription: String,
    val offDescription: String,
) {
    Ipv6(
        title = "IPv6 流量支持",
        subtitle = "跟随配置时不写入该覆写键，沿用配置文件设定（内核默认开启）。",
        followDescription = "不覆写，沿用配置文件或内核默认（开）",
        onDescription = "强制允许内核处理与转发 IPv6 连接",
        offDescription = "强制禁用内核 IPv6 处理与转发",
    ),
    UnifiedDelay(
        title = "统一延迟 (Unified Delay)",
        subtitle = "跟随配置时不写入该覆写键，沿用配置文件设定。",
        followDescription = "不覆写，沿用配置文件或内核默认",
        onDescription = "强制启用统一延迟测速",
        offDescription = "强制关闭统一延迟测速",
    ),
    TcpConcurrent(
        title = "TCP 并发连接",
        subtitle = "跟随配置时不写入该覆写键，沿用配置文件设定。",
        followDescription = "不覆写，沿用配置文件或内核默认",
        onDescription = "强制启用 TCP 并发建连",
        offDescription = "强制关闭 TCP 并发建连",
    ),
    GeodataMode(
        title = "GeoData 模式",
        subtitle = "跟随配置时不写入该覆写键，沿用配置文件设定。",
        followDescription = "不覆写，沿用配置文件或内核默认",
        onDescription = "强制启用 .dat 格式规则库",
        offDescription = "强制关闭 .dat 格式规则库",
    ),
    SnifferEnable(
        title = "域名嗅探 (Sniffer)",
        subtitle = "跟随配置时不写入该覆写键，沿用配置文件设定。",
        followDescription = "不覆写，沿用配置文件或内核默认",
        onDescription = "强制启用流量域名嗅探",
        offDescription = "强制关闭流量域名嗅探",
    ),
}

/**
 * iOS-style Local Backup & Restore screen (BackupRestoreView.swift).
 */
@Composable
fun BackupRestoreScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "备份与恢复",
            onBack = onBack,
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
        )

        IosBounceColumn(modifier = Modifier.weight(1f)) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                ) {
                    ClashGroupedSection(
                        title = "本地文件备份",
                        footer = "备份文件为未加密的明文 JSON，包含外观偏好、客户端设置、配置覆写（含外部控制访问密钥与局域网代理认证凭据）及订阅链接清单，请妥善保管，勿随意分享给他人。",
                    ) {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Backup,
                            iconColor = ClashColors.BadgeBlue,
                            title = "导出备份文件",
                            subtitle = "保存为明文 JSON 文件（${state.profiles.size} 份配置元数据）",
                            onClick = { exportLauncher.launch("clash-light-backup.json") },
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.CloudDownload,
                            iconColor = ClashColors.BadgeGreen,
                            title = "从备份文件恢复",
                            subtitle = "导入外观、客户端设置、配置覆写并重建 URL 订阅",
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

private fun formatTriState(value: Boolean?): String = when (value) {
    null -> "跟随配置"
    true -> "开"
    false -> "关"
}

/**
 * Pure Compose iOS-style Profile Files browser.
 */
@Composable
fun ProfileFilesScreen(
    profile: Profile?,
    onBack: () -> Unit,
    onFeedback: (String, Boolean) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember(context) { FilesClient(context) }

    val rootId = profile?.uuid?.toString().orEmpty()
    val isEditable = profile != null && profile.type != Profile.Type.Url
    var pathStack by remember(rootId) { mutableStateOf(listOf(rootId)) }
    var files by remember(rootId) { mutableStateOf<List<ProfileDocFile>>(emptyList()) }
    var isLoading by remember(rootId) { mutableStateOf(true) }
    var selectedFile by remember { mutableStateOf<ProfileDocFile?>(null) }
    var pendingExportDocId by remember { mutableStateOf<String?>(null) }
    var pendingReplaceDocId by remember { mutableStateOf<String?>(null) }
    var deleteFileTarget by remember { mutableStateOf<ProfileDocFile?>(null) }

    val currentDocId = pathStack.lastOrNull().orEmpty()

    // Intercept system back / edge-swipe to step up directory stack before popping ProfileFilesScreen
    BackHandler(enabled = pathStack.size > 1) {
        pathStack = pathStack.dropLast(1)
    }

    suspend fun reload() {
        if (currentDocId.isBlank()) {
            files = emptyList()
            isLoading = false
            return
        }
        isLoading = true
        files = runCatching { client.list(currentDocId) }.getOrElse { emptyList() }
        isLoading = false
    }

    LaunchedEffect(currentDocId) {
        reload()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val docId = pendingExportDocId
        pendingExportDocId = null
        if (uri != null && docId != null) {
            scope.launch {
                runCatching { client.copyDocument(uri, docId) }
                    .onSuccess { onFeedback("文件已导出", false) }
                    .onFailure { onFeedback("导出失败: ${it.message}", true) }
            }
        }
    }

    val replaceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val docId = pendingReplaceDocId
        pendingReplaceDocId = null
        if (uri != null && docId != null) {
            scope.launch {
                runCatching { client.copyDocument(docId, uri) }
                    .onSuccess {
                        onFeedback("已替换文件内容", false)
                        reload()
                    }
                    .onFailure { onFeedback("替换失败: ${it.message}", true) }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = profile?.name?.let { "$it · 文件" } ?: "配置文件",
            onBack = {
                if (pathStack.size > 1) {
                    pathStack = pathStack.dropLast(1)
                } else {
                    onBack()
                }
            },
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
        )

        AnimatedContent(
            targetState = pathStack,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                val isPush = targetState.size >= initialState.size
                if (isPush) {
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
            label = "profileFilesDirTransition",
        ) { stackSnapshot ->
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.canvas),
                    contentAlignment = Alignment.Center,
                ) {
                    LatencySpinningArc(size = 24.dp, color = palette.accent)
                }
            } else {
                IosBounceColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.canvas),
                ) {
                    ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                        ) {
                            ClashGroupedSection(
                                title = if (stackSnapshot.size == 1) "配置目录" else "子目录",
                                trailingHeader = "${files.size} 项",
                                footer = if (isEditable) "点按文件可打开、导出、替换或删除。" else "订阅配置的配置文件支持打开与导出。",
                            ) {
                                if (files.isEmpty()) {
                                    Text(
                                        text = "此目录为空",
                                        color = palette.textSecondary,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                } else {
                                    files.forEachIndexed { idx, file ->
                                        ClashGroupedRow(
                                            icon = if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                            iconColor = if (file.isDirectory) ClashColors.BadgeBlue else ClashColors.BadgeIndigo,
                                            title = file.name,
                                            subtitle = if (file.isDirectory) "文件夹" else TrafficFormat.formatBytes(file.size),
                                            onClick = {
                                                if (file.isDirectory) {
                                                    pathStack = pathStack + file.id
                                                } else {
                                                    selectedFile = file
                                                }
                                            },
                                        )
                                        if (idx < files.lastIndex) {
                                            ClashRowDivider()
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                        }
                    }
                }
            }
        }
    }

    selectedFile?.let { file ->
        val actions = buildList {
            add(
                IosOptionItem(
                    title = "使用外部应用打开",
                    icon = Icons.Rounded.OpenInNew,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(client.buildDocumentUri(file.id), "text/plain")
                                    .grantPermissions(),
                            )
                        }.onFailure {
                            onFeedback("未找到可打开文本文件的应用", true)
                        }
                    },
                ),
            )
            add(
                IosOptionItem(
                    title = "导出副本",
                    icon = Icons.Rounded.Download,
                    onClick = {
                        pendingExportDocId = file.id
                        exportLauncher.launch(file.name)
                    },
                ),
            )
            if (isEditable) {
                add(
                    IosOptionItem(
                        title = "从本地文件替换",
                        icon = Icons.Rounded.UploadFile,
                        onClick = {
                            pendingReplaceDocId = file.id
                            replaceLauncher.launch(arrayOf("*/*"))
                        },
                    ),
                )
                if (!file.id.endsWith("config.yaml")) {
                    add(
                        IosOptionItem(
                            title = "删除文件",
                            icon = Icons.Rounded.DeleteOutline,
                            destructive = true,
                            onClick = { deleteFileTarget = file },
                        ),
                    )
                }
            }
        }
        IosOptionSheet(
            title = file.name,
            items = actions,
            onDismiss = { selectedFile = null },
        )
    }

    deleteFileTarget?.let { file ->
        IosConfirmSheet(
            title = "删除文件",
            message = "确定删除「${file.name}」吗？此操作无法撤销。",
            confirmText = "删除",
            isDestructive = true,
            onDismiss = { deleteFileTarget = null },
            onConfirm = {
                deleteFileTarget = null
                scope.launch {
                    runCatching { client.deleteDocument(file.id) }
                        .onSuccess {
                            onFeedback("已删除 ${file.name}", false)
                            reload()
                        }
                        .onFailure { onFeedback("删除失败: ${it.message}", true) }
                }
            },
        )
    }
}
