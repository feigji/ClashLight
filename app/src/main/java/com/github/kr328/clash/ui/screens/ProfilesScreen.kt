package com.github.kr328.clash.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.service.ProfileProcessor
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.IosBorderlessTextField
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosCircleIconButton
import com.github.kr328.clash.ui.components.IosConfirmSheet
import com.github.kr328.clash.ui.components.IosIconTapButton
import com.github.kr328.clash.ui.components.IosInlineFieldRow
import com.github.kr328.clash.ui.components.IosModalSheet
import com.github.kr328.clash.ui.components.IosOptionItem
import com.github.kr328.clash.ui.components.IosOptionSheet
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.components.LocalIosSheetDismiss
import com.github.kr328.clash.ui.components.iosPressScaleClickable
import com.github.kr328.clash.ui.components.iosRowClickable
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.DeepLinkAction
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import io.github.g00fy2.quickie.QRResult
import io.github.g00fy2.quickie.ScanQRCode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Exact iOS Configuration Center replica (1000005946_3_jwvz.png & ClashProfilesView.swift):
 * - Header: circular X close button (modal), "配置中心", trailing sort/add capsule pill
 * - 配置 section (count): checkmark, name, "原始配置" bordered pill, 6dp usage progress bar with
 *   6dp leading dot, "已用 X% · N 个节点 · YYYY-MM-DD 到期" (only shown when real data exists), trailing blue (i)
 * - 全部更新 standalone card
 * - 覆写库 card (real Android ConfigurationOverride; no fake iOS-only Module/Node/Rule libraries)
 * - 添加配置 card: URL field + blue square paste/import button, 扫描二维码, 导入文件
 */
@Composable
fun ProfilesScreen(
    state: ClashUiState,
    onClose: (() -> Unit)?,
    onSelectProfile: (Profile) -> Unit,
    onImportUrl: (name: String, url: String, intervalMinutes: Long, onDone: (Boolean) -> Unit) -> Unit,
    onImportFile: (name: String, uri: android.net.Uri, onDone: (Boolean) -> Unit) -> Unit,
    onUpdateProfile: (Profile) -> Unit,
    onUpdateAll: () -> Unit,
    onSaveProperties: (Profile, String, String, Long, (Boolean) -> Unit) -> Unit,
    onCloneProfile: (Profile) -> Unit,
    onDeleteProfile: (Profile) -> Unit,
    onOpenFiles: (Profile) -> Unit,
    onOpenOverrides: () -> Unit,
    onFeedback: (String, Boolean) -> Unit = { _, _ -> },
    onEnsureNodeCounts: () -> Unit = {},
    pendingExternalImport: DeepLinkAction.OpenProfileImport? = null,
    onConsumeExternalImport: () -> Unit = {},
    showSheetGrabber: Boolean = false,
    headerDragModifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val clipboard = LocalClipboardManager.current

    var quickUrl by rememberSaveable { mutableStateOf("") }
    var sortByName by rememberSaveable { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var showUrlModal by remember { mutableStateOf(false) }
    var modalInitialName by remember { mutableStateOf("") }
    var modalInitialUrl by remember { mutableStateOf("") }
    var modalInitialIntervalMinutes by remember { mutableLongStateOf(0L) }
    var inspectTarget by remember { mutableStateOf<Profile?>(null) }
    var editTarget by remember { mutableStateOf<Profile?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<Profile?>(null) }

    LaunchedEffect(state.profiles) {
        onEnsureNodeCounts()
    }

    LaunchedEffect(pendingExternalImport) {
        val pending = pendingExternalImport ?: return@LaunchedEffect
        modalInitialName = pending.name
        modalInitialUrl = pending.url
        modalInitialIntervalMinutes = pending.intervalMinutes
        showUrlModal = true
        onConsumeExternalImport()
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportFile("本地配置", uri) { }
        }
    }

    val qrScanner = rememberLauncherForActivityResult(ScanQRCode()) { result ->
        if (result is QRResult.QRSuccess) {
            val raw = result.content.rawValue.orEmpty().trim()
            if (raw.isNotBlank()) {
                modalInitialName = ""
                modalInitialUrl = raw
                modalInitialIntervalMinutes = 0L
                showUrlModal = true
            }
        }
    }

    val sortedProfiles = remember(state.profiles, sortByName) {
        if (sortByName) {
            state.profiles.sortedBy { it.name.lowercase() }
        } else {
            state.profiles
        }
    }

    val activeOverrideCount = remember(state.persistOverride) {
        val o = state.persistOverride
        listOfNotNull(
            o.allowLan,
            o.mixedPort,
            o.httpPort,
            o.socksPort,
            o.bindAddress,
            o.ipv6,
            o.unifiedDelay,
            o.tcpConcurrent,
            o.dns.enable,
            o.sniffer.enable,
        ).size
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        // iOS Configuration Center Header (1000005946_3_jwvz.png)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.canvas)
                .then(if (showSheetGrabber) Modifier else Modifier.statusBarsPadding())
                .then(headerDragModifier),
        ) {
            if (showSheetGrabber) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(palette.textTertiary.copy(alpha = 0.42f)),
                    )
                }
            }
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = layout.horizontalPadding),
                ) {
                    if (onClose != null) {
                        IosCircleIconButton(
                            onClick = onClose,
                            modifier = Modifier.align(Alignment.CenterStart),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭配置中心",
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Text(
                        text = "配置中心",
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    // Trailing capsule pair: Sort | Add (1000005946_3_jwvz.png)
                    Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                        Surface(
                            modifier = Modifier
                                .height(38.dp)
                                .shadow(
                                    elevation = if (palette.isDark) 0.dp else 4.dp,
                                    shape = CircleShape,
                                    ambientColor = Color(0x14000000),
                                    spotColor = Color(0x10000000),
                                ),
                            shape = CircleShape,
                            color = palette.card,
                            border = BorderStroke(0.5.dp, palette.cardBorder),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            ) {
                                IosIconTapButton(
                                    onClick = { sortByName = !sortByName },
                                    size = 34.dp,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = "切换排序",
                                        tint = if (sortByName) palette.accent else palette.textPrimary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(0.5.dp)
                                        .height(18.dp)
                                        .background(palette.divider),
                                )
                                IosIconTapButton(
                                    onClick = { showAddMenu = true },
                                    size = 34.dp,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "添加配置",
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Progress banner while importing/committing
        if (!state.profileCommitStatus.isNullOrBlank()) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.accent.copy(alpha = 0.12f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LatencySpinningArc(size = 15.dp, color = palette.accent)
                        Text(
                            text = state.profileCommitStatus,
                            color = palette.accent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        IosBounceColumn(modifier = Modifier.weight(1f)) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingStandard),
                ) {
                    // Section 1: 配置 (with count on right, matching 1000005946_3_jwvz.png)
                    ClashGroupedSection(
                        title = "配置",
                        trailingHeader = sortedProfiles.size.toString(),
                    ) {
                        if (sortedProfiles.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "暂无配置",
                                    color = palette.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "在下方粘贴订阅链接、扫描二维码或导入本地 YAML",
                                    color = palette.textSecondary,
                                    fontSize = 13.sp,
                                )
                            }
                        } else {
                            sortedProfiles.forEachIndexed { idx, profile ->
                                ProfileCenterRow(
                                    profile = profile,
                                    nodeCount = state.profileNodeCounts[profile.uuid],
                                    isSwitching = state.switchingProfileId == profile.uuid,
                                    onSelect = {
                                        onSelectProfile(profile)
                                        onClose?.invoke()
                                    },
                                    onInspect = { inspectTarget = profile },
                                )
                                if (idx < sortedProfiles.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 52.dp, end = 16.dp),
                                        thickness = 0.5.dp,
                                        color = palette.divider,
                                    )
                                }
                            }
                        }
                    }

                    // Section 2: 全部更新 standalone card (1000005946_3_jwvz.png)
                    if (sortedProfiles.any { it.type != Profile.Type.File }) {
                        ClashCard(
                            cornerRadius = ClashMetrics.RadiusGroupedCard,
                            onClick = if (!state.isUpdatingProfiles) onUpdateAll else null,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (state.isUpdatingProfiles) {
                                    LatencySpinningArc(size = 18.dp, color = palette.accent)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    text = if (state.isUpdatingProfiles) "正在更新配置…" else "全部更新",
                                    color = if (state.isUpdatingProfiles) palette.textPrimary else palette.accent,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                            }
                        }
                    }

                    // Section 3: 覆写库 (real Android ConfigurationOverride; no fake iOS-only entries)
                    ClashCard(
                        cornerRadius = ClashMetrics.RadiusGroupedCard,
                        onClick = onOpenOverrides,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.size(30.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DataObject,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "覆写库",
                                color = palette.textPrimary,
                                fontSize = 16.5.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (activeOverrideCount > 0) "$activeOverrideCount 项已覆写" else "默认",
                                color = palette.textSecondary,
                                fontSize = 15.sp,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = palette.textTertiary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    // Section 4: 添加配置 quick add card (1000005946_3_jwvz.png)
                    ClashGroupedSection(title = "添加配置") {
                        // Row 1: URL input + blue square paste/import button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (quickUrl.isEmpty()) {
                                    Text(
                                        text = "https://example.com/config.yaml",
                                        color = palette.textTertiary,
                                        fontSize = 16.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = quickUrl,
                                    onValueChange = { quickUrl = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = palette.textPrimary,
                                        fontSize = 16.sp,
                                    ),
                                    cursorBrush = SolidColor(palette.accent),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (quickUrl.isNotBlank()) {
                                                onImportUrl("", quickUrl.trim(), 0L) { ok ->
                                                    if (ok) quickUrl = ""
                                                }
                                            }
                                        },
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            // 34x34pt blue rounded-8dp paste / import action button (ClashPasteControl.swift:39-157)
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(ClashMetrics.RadiusControl))
                                    .background(palette.accent)
                                    .iosPressScaleClickable(pressedScale = 0.90f) {
                                        val targetUrl = quickUrl.trim().ifBlank {
                                            clipboard.getText()?.text?.trim().orEmpty()
                                        }
                                        if (targetUrl.isBlank()) {
                                            modalInitialName = ""
                                            modalInitialUrl = ""
                                            modalInitialIntervalMinutes = 0L
                                            showUrlModal = true
                                        } else if (quickUrl.isBlank()) {
                                            quickUrl = targetUrl
                                        } else {
                                            onImportUrl("", targetUrl, 0L) { ok ->
                                                if (ok) quickUrl = ""
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (quickUrl.isBlank()) Icons.Rounded.ContentPaste else Icons.Rounded.Check,
                                    contentDescription = if (quickUrl.isBlank()) "粘贴链接" else "立即导入",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = palette.divider,
                        )

                        // Row 2: 扫描二维码
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .iosRowClickable { qrScanner.launch(null) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(21.dp),
                            )
                            Text(
                                text = "扫描二维码",
                                color = palette.accent,
                                fontSize = 16.5.sp,
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = palette.divider,
                        )

                        // Row 3: 导入文件
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .iosRowClickable { filePicker.launch(arrayOf("*/*")) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(21.dp),
                            )
                            Text(
                                text = "导入文件",
                                color = palette.accent,
                                fontSize = 16.5.sp,
                            )
                        }
                    }

                    Spacer(
                        modifier = Modifier
                            .windowInsetsPadding(
                                WindowInsets.navigationBars
                                    .exclude(WindowInsets.ime)
                                    .only(WindowInsetsSides.Bottom),
                            )
                            .height(if (onClose != null) 32.dp else layout.bottomBarClearance),
                    )
                }
            }
        }
    }

    // Unified full-width Apple option sheet for adding a profile
    if (showAddMenu) {
        IosOptionSheet(
            title = "添加配置",
            items = listOf(
                IosOptionItem(
                    title = "粘贴订阅链接",
                    icon = Icons.Rounded.ContentPaste,
                    onClick = {
                        modalInitialName = ""
                        modalInitialUrl = clipboard.getText()?.text?.trim()
                            ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                            .orEmpty()
                        modalInitialIntervalMinutes = 0L
                        showUrlModal = true
                    },
                ),
                IosOptionItem(
                    title = "扫描二维码",
                    icon = Icons.Rounded.QrCodeScanner,
                    onClick = { qrScanner.launch(null) },
                ),
                IosOptionItem(
                    title = "导入本地 YAML",
                    icon = Icons.Rounded.UploadFile,
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                ),
            ),
            onDismiss = { showAddMenu = false },
        )
    }

    // Profile Detail Info Modal Sheet (opened by trailing blue (i) icon, matching ClashProfileCentreDetailModal)
    inspectTarget?.let { target ->
        IosModalSheet(
            title = target.name,
            cancelText = "完成",
            onDismiss = { inspectTarget = null },
        ) {
            val dismissSheet = LocalIosSheetDismiss.current
            fun dismissAndThen(action: () -> Unit) {
                if (dismissSheet != null) {
                    dismissSheet(action)
                } else {
                    inspectTarget = null
                    action()
                }
            }

            if (target.total > 0L) {
                val used = (target.upload + target.download).coerceAtLeast(0L)
                val expireStr = if (target.expire > 0L) " · 到期 ${formatExpireDate(target.expire)}" else ""
                Text(
                    text = "已用 ${TrafficFormat.formatBytes(used)} / ${TrafficFormat.formatBytes(target.total)}$expireStr",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else if (target.source.isNotBlank()) {
                Text(
                    text = target.source,
                    color = palette.textSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                if (target.type != Profile.Type.File) {
                    DetailActionRow(
                        icon = Icons.Rounded.Refresh,
                        label = "立即更新订阅",
                        tint = palette.accent,
                        onClick = { dismissAndThen { onUpdateProfile(target) } },
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 52.dp, end = 16.dp), thickness = 0.5.dp, color = palette.divider)
                }
                DetailActionRow(
                    icon = Icons.Rounded.Edit,
                    label = "编辑名称、链接与更新周期",
                    tint = palette.textPrimary,
                    onClick = { dismissAndThen { editTarget = target } },
                )
                HorizontalDivider(modifier = Modifier.padding(start = 52.dp, end = 16.dp), thickness = 0.5.dp, color = palette.divider)
                DetailActionRow(
                    icon = Icons.Rounded.FolderOpen,
                    label = "查看配置文件",
                    tint = palette.textPrimary,
                    onClick = { dismissAndThen { onOpenFiles(target) } },
                )
                if (target.source.isNotBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(start = 52.dp, end = 16.dp), thickness = 0.5.dp, color = palette.divider)
                    DetailActionRow(
                        icon = Icons.Rounded.ContentCopy,
                        label = "复制订阅链接",
                        tint = palette.textPrimary,
                        onClick = { dismissAndThen { clipboard.setText(AnnotatedString(target.source)) } },
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(start = 52.dp, end = 16.dp), thickness = 0.5.dp, color = palette.divider)
                DetailActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    label = "克隆配置",
                    tint = palette.textPrimary,
                    onClick = { dismissAndThen { onCloneProfile(target) } },
                )
            }

            val isActiveAndRunning = state.isRunning &&
                (target.active || state.activeProfile?.uuid == target.uuid)

            ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                DetailActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "删除配置",
                    tint = ClashColors.StatusRed,
                    onClick = {
                        dismissAndThen {
                            if (isActiveAndRunning) {
                                onFeedback(ProfileProcessor.ACTIVE_PROFILE_DELETE_ERROR, true)
                            } else {
                                deleteConfirmTarget = target
                            }
                        }
                    },
                )
            }
        }
    }

    // Add URL Modal Sheet
    if (showUrlModal) {
        ProfileEditorSheet(
            title = "添加订阅配置",
            initialName = modalInitialName,
            initialUrl = modalInitialUrl,
            initialIntervalMinutes = modalInitialIntervalMinutes,
            isUrlEditable = true,
            onDismiss = { showUrlModal = false },
            onConfirm = { name, url, interval ->
                showUrlModal = false
                onImportUrl(name, url, interval) { }
            },
        )
    }

    // Edit Profile Modal Sheet (iOS grouped borderless form + top 取消/完成)
    editTarget?.let { target ->
        ProfileEditorSheet(
            title = "编辑配置",
            initialName = target.name,
            initialUrl = target.source,
            initialIntervalMinutes = TimeUnit.MILLISECONDS.toMinutes(target.interval),
            isUrlEditable = target.type != Profile.Type.File,
            onDismiss = { editTarget = null },
            onConfirm = { name, url, interval ->
                editTarget = null
                onSaveProperties(target, name, url, interval) { }
            },
        )
    }

    // Unified Apple confirmation sheet for deleting a profile
    deleteConfirmTarget?.let { target ->
        IosConfirmSheet(
            title = "删除配置",
            message = "确定删除「${target.name}」吗？此操作无法撤销。",
            confirmText = "删除",
            isDestructive = true,
            onDismiss = { deleteConfirmTarget = null },
            onConfirm = {
                deleteConfirmTarget = null
                val isActiveAndRunning = state.isRunning &&
                    (target.active || state.activeProfile?.uuid == target.uuid)
                if (isActiveAndRunning) {
                    onFeedback(ProfileProcessor.ACTIVE_PROFILE_DELETE_ERROR, true)
                } else {
                    onDeleteProfile(target)
                }
            },
        )
    }
}

/**
 * Exact replica of iOS ClashProfileRow (1000005946_3_jwvz.png, ClashProfilesView.swift:1626-1844, ClashUsageGauge.swift:13-38).
 */
@Composable
private fun ProfileCenterRow(
    profile: Profile,
    nodeCount: Int?,
    isSwitching: Boolean,
    onSelect: () -> Unit,
    onInspect: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val hasUsage = profile.total > 0L
    val usedBytes = (profile.upload + profile.download).coerceAtLeast(0L)
    val usageFraction = if (hasUsage) (usedBytes.toFloat() / profile.total.toFloat()).coerceIn(0f, 1.2f) else 0f
    val usagePct = (usageFraction * 100f).toInt().coerceIn(0, 999)
    val expireInfo = remember(profile.expire) { formatExpireWithUrgency(profile.expire) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosRowClickable(onClick = onSelect)
            .padding(start = 16.dp, end = 8.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 24dp leading status slot (checkmark or spinner)
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isSwitching -> LatencySpinningArc(size = 15.dp, color = palette.accent)
                profile.active -> Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "当前使用",
                    tint = palette.accent,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(ClashMetrics.SpacingRow))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            // Title + bordered tag pill ("原始配置")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = profile.name,
                    color = palette.textPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = if (profile.active) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, palette.textSecondary.copy(alpha = 0.55f)),
                ) {
                    Text(
                        text = if (profile.type == Profile.Type.File) "本地配置" else "原始配置",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }

            // 6dp ClashUsageGauge progress bar (only when subscription-userinfo total > 0)
            if (hasUsage) {
                val gaugeColor = if (usageFraction >= 1f) ClashColors.StatusRed else palette.accent
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(gaugeColor.copy(alpha = 0.22f)),
                ) {
                    val clamped = usageFraction.coerceIn(0f, 1f)
                    val barWidth = (maxWidth * clamped).coerceAtLeast(6.dp)
                    Box(
                        modifier = Modifier
                            .width(barWidth)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(gaugeColor),
                    )
                }
            }

            // Meta line: "已用 X% · N 个节点 · YYYY-MM-DD 到期" (only real parsed values)
            val metaParts = buildList {
                if (hasUsage) add("已用 $usagePct%" to palette.textSecondary)
                if (nodeCount != null && nodeCount > 0) add("$nodeCount 个节点" to palette.textSecondary)
                if (expireInfo != null) {
                    val color = when (expireInfo.second) {
                        ExpireUrgency.Expired -> ClashColors.StatusRed
                        ExpireUrgency.Soon -> ClashColors.StatusOrange
                        ExpireUrgency.Normal -> palette.textSecondary
                    }
                    add(expireInfo.first to color)
                }
            }

            if (metaParts.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    metaParts.forEachIndexed { idx, (text, color) ->
                        if (idx > 0) {
                            Text(
                                text = " · ",
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = text,
                            color = color,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Default,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Text(
                    text = if (profile.type == Profile.Type.File) "本地文件配置" else "订阅配置",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
        }

        // 44x44pt trailing blue (i) button (ClashProfilesView.swift:1814-1832)
        IosIconTapButton(
            onClick = onInspect,
            size = ClashMetrics.MinimumHitTarget,
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "配置详情",
                tint = ClashColors.StatusBlue,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun DetailActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosRowClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = label,
            color = tint,
            fontSize = 16.sp,
        )
    }
}

/**
 * iOS-style grouped Form Sheet for editing or creating a profile:
 * - Top bar: 取消 | Title | 完成
 * - Inset-grouped card with borderless inputs (zero Material text field / alert overlays)
 */
@Composable
private fun ProfileEditorSheet(
    title: String,
    initialName: String,
    initialUrl: String,
    initialIntervalMinutes: Long,
    isUrlEditable: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, url: String, intervalMinutes: Long) -> Unit,
) {
    val palette = LocalClashPalette.current
    var name by remember { mutableStateOf(initialName) }
    var url by remember { mutableStateOf(initialUrl) }
    var intervalText by remember {
        mutableStateOf(if (initialIntervalMinutes > 0L) initialIntervalMinutes.toString() else "")
    }
    val canSave = !isUrlEditable || url.trim().isNotEmpty() || name.trim().isNotEmpty()

    IosModalSheet(
        title = title,
        cancelText = "取消",
        confirmText = "完成",
        confirmEnabled = canSave,
        onDismiss = onDismiss,
        onConfirm = {
            val interval = intervalText.toLongOrNull() ?: 0L
            onConfirm(name.trim(), url.trim(), interval)
        },
    ) {
        ClashGroupedSection(title = "基本信息") {
            IosInlineFieldRow(
                label = "名称",
                value = name,
                onValueChange = { name = it },
                placeholder = if (initialName.isEmpty() && isUrlEditable) "留空自动识别订阅名" else "配置名称",
            )
            if (isUrlEditable) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = palette.divider,
                )
                IosBorderlessTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = "订阅链接",
                    placeholder = "https://example.com/config.yaml",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    monospace = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    showClearButton = true,
                )
            }
        }

        if (isUrlEditable) {
            ClashGroupedSection(
                title = "自动更新",
                footer = "填写自动更新间隔（分钟），填 0 或留空表示仅手动更新。",
            ) {
                IosInlineFieldRow(
                    label = "更新间隔（分钟）",
                    value = intervalText,
                    onValueChange = { intervalText = it.filter(Char::isDigit).take(6) },
                    placeholder = "0（手动）",
                    monospace = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        }
    }
}

private enum class ExpireUrgency { Normal, Soon, Expired }

private fun formatExpireDate(expireSecondsOrMillis: Long): String {
    val millis = if (expireSecondsOrMillis < 10_000_000_000L) expireSecondsOrMillis * 1000L else expireSecondsOrMillis
    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis))
}

private fun formatExpireWithUrgency(expireSecondsOrMillis: Long): Pair<String, ExpireUrgency>? {
    if (expireSecondsOrMillis <= 0L) return null
    val millis = if (expireSecondsOrMillis < 10_000_000_000L) expireSecondsOrMillis * 1000L else expireSecondsOrMillis
    val days = TimeUnit.MILLISECONDS.toDays(millis - System.currentTimeMillis())
    val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis))
    val urgency = when {
        days <= 0L -> ExpireUrgency.Expired
        days <= 7L -> ExpireUrgency.Soon
        else -> ExpireUrgency.Normal
    }
    return "$dateStr 到期" to urgency
}
