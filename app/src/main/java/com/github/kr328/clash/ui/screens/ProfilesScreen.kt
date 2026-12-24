package com.github.kr328.clash.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.LocalClashPalette
import io.github.g00fy2.quickie.QRResult
import io.github.g00fy2.quickie.ScanQRCode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    state: ClashUiState,
    listState: LazyListState = rememberLazyListState(),
    onBack: (() -> Unit)?,
    onRefresh: () -> Unit,
    onSelectProfile: (Profile) -> Unit,
    onUpdateProfile: (Profile) -> Unit,
    onUpdateAll: () -> Unit,
    onDeleteProfile: (Profile) -> Unit,
    onCloneProfile: (Profile) -> Unit,
    onBrowseFiles: (Profile) -> Unit,
    onImportUrl: (name: String, url: String, intervalMinutes: Long, onDone: (Boolean) -> Unit) -> Unit,
    onImportFile: (name: String, uri: Uri, onDone: (Boolean) -> Unit) -> Unit,
    onEditProfile: (Profile, name: String, url: String, intervalMinutes: Long, onDone: (Boolean) -> Unit) -> Unit,
    onShowMessage: (String, Boolean) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    var showAddSheet by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var prefillUrl by remember { mutableStateOf("") }
    var editingProfile by remember { mutableStateOf<Profile?>(null) }
    var pendingFileUri by remember { mutableStateOf<Uri?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingFileUri = uri
        }
    }

    val qrLauncher = rememberLauncherForActivityResult(ScanQRCode()) { result ->
        when (result) {
            is QRResult.QRSuccess -> {
                val raw = result.content.rawValue
                    ?: result.content.rawBytes?.let { String(it) }.orEmpty()
                if (raw.isNotBlank()) {
                    prefillUrl = raw
                    showUrlDialog = true
                }
            }
            is QRResult.QRMissingPermission -> onShowMessage("缺少相机权限，无法扫描二维码", true)
            is QRResult.QRError -> onShowMessage("二维码扫描失败", true)
            QRResult.QRUserCanceled -> Unit
        }
    }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "订阅与配置",
            onBack = onBack,
            actions = {
                if (state.profiles.any { it.type != Profile.Type.File }) {
                    IconButton(
                        onClick = onUpdateAll,
                        enabled = !state.isUpdatingProfiles,
                    ) {
                        if (state.isUpdatingProfiles) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "全部更新",
                                tint = palette.accent,
                            )
                        }
                    }
                }
                IconButton(onClick = { showAddSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "新增配置",
                        tint = palette.accent,
                    )
                }
            },
        )

        if (state.profiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "暂无配置",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "支持从订阅链接、本地 YAML 文件或二维码导入配置",
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Surface(
                        shape = CircleShape,
                        color = palette.accent,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showAddSheet = true },
                    ) {
                        Text(
                            text = "导入订阅 / 配置",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        } else {
            ClashAdaptiveContainer(
                maxWidth = layout.listMaxWidth,
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(
                        start = layout.horizontalPadding,
                        end = layout.horizontalPadding,
                        top = 8.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(layout.cardSpacing),
                ) {
                    items(state.profiles, key = { it.uuid }) { profile ->
                        ProfileItemCard(
                            profile = profile,
                            isActive = profile.uuid == state.activeProfile?.uuid,
                            onSelect = { onSelectProfile(profile) },
                            onUpdate = { onUpdateProfile(profile) },
                            onEdit = { editingProfile = profile },
                            onBrowseFiles = { onBrowseFiles(profile) },
                            onClone = { onCloneProfile(profile) },
                            onDelete = { onDeleteProfile(profile) },
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = palette.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "新增配置",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                ClashGroupedRow(
                    icon = Icons.Rounded.Link,
                    iconColor = ClashColors.BadgeBlue,
                    title = "从 URL 订阅导入",
                    subtitle = "输入机场订阅链接并自动校验下载",
                    onClick = {
                        showAddSheet = false
                        prefillUrl = ""
                        showUrlDialog = true
                    },
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.Description,
                    iconColor = ClashColors.BadgeGreen,
                    title = "从本地文件导入",
                    subtitle = "选择设备中的 .yaml / .yml 配置文件",
                    onClick = {
                        showAddSheet = false
                        filePickerLauncher.launch(arrayOf("*/*"))
                    },
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.QrCodeScanner,
                    iconColor = ClashColors.BadgePurple,
                    title = "扫描二维码导入",
                    subtitle = "扫描订阅链接二维码快速填写",
                    onClick = {
                        showAddSheet = false
                        qrLauncher.launch(null)
                    },
                )
            }
        }
    }

    if (showUrlDialog) {
        UrlImportDialog(
            initialName = "",
            initialUrl = prefillUrl,
            initialIntervalMinutes = 0L,
            title = "导入 URL 订阅",
            confirmText = "导入并校验",
            onDismiss = { showUrlDialog = false },
            onConfirm = { name, url, interval ->
                showUrlDialog = false
                onImportUrl(name, url, interval) {}
            },
        )
    }

    pendingFileUri?.let { uri ->
        var fileName by remember(uri) { mutableStateOf("本地配置") }
        AlertDialog(
            onDismissRequest = { pendingFileUri = null },
            title = { Text("命名本地配置") },
            text = {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("配置名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedUri = uri
                        pendingFileUri = null
                        onImportFile(fileName, selectedUri) {}
                    },
                ) {
                    Text("导入")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingFileUri = null }) {
                    Text("取消")
                }
            },
        )
    }

    editingProfile?.let { profile ->
        UrlImportDialog(
            initialName = profile.name,
            initialUrl = profile.source,
            initialIntervalMinutes = profile.interval / 60_000L,
            title = "编辑配置",
            confirmText = "保存",
            allowUrlEdit = profile.type != Profile.Type.File,
            onDismiss = { editingProfile = null },
            onConfirm = { name, url, interval ->
                editingProfile = null
                onEditProfile(profile, name, url, interval) {}
            },
        )
    }

    if (!state.profileCommitStatus.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("正在处理配置") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = palette.accent,
                    )
                    Text(
                        text = state.profileCommitStatus,
                        fontSize = 14.sp,
                        color = palette.textPrimary,
                    )
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun ProfileItemCard(
    profile: Profile,
    isActive: Boolean,
    onSelect: () -> Unit,
    onUpdate: () -> Unit,
    onEdit: () -> Unit,
    onBrowseFiles: () -> Unit,
    onClone: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalClashPalette.current
    var showMenu by remember { mutableStateOf(false) }

    ClashCard(cornerRadius = 22.dp, onClick = onSelect) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isActive) palette.accent else palette.textTertiary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        color = if (isActive) palette.accent else palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val typeLabel = when (profile.type) {
                        Profile.Type.Url -> "URL 订阅"
                        Profile.Type.File -> "本地文件"
                        Profile.Type.External -> "外部提供"
                    }
                    val updated = if (profile.updatedAt > 0L) {
                        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(profile.updatedAt))
                    } else {
                        "未更新"
                    }
                    Text(
                        text = "$typeLabel · 更新于 $updated",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                    )
                }

                if (profile.type != Profile.Type.File) {
                    IconButton(onClick = onUpdate) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "更新订阅",
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "更多操作",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("编辑属性") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("浏览配置文件") },
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onBrowseFiles()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("克隆配置") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onClone()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("删除", color = ClashColors.StatusRed) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = ClashColors.StatusRed)
                            },
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            if (profile.total > 0L) {
                Spacer(modifier = Modifier.height(10.dp))
                val used = (profile.upload + profile.download).coerceAtLeast(0L)
                val progress = (used.toFloat() / profile.total.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = palette.accent,
                    trackColor = palette.canvas,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${TrafficFormat.formatBytes(used)} / ${TrafficFormat.formatBytes(profile.total)}",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    if (profile.expire > 0L) {
                        val expDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                            .format(Date(profile.expire))
                        Text(
                            text = "到期：$expDate",
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UrlImportDialog(
    initialName: String,
    initialUrl: String,
    initialIntervalMinutes: Long,
    title: String,
    confirmText: String,
    allowUrlEdit: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (name: String, url: String, intervalMinutes: Long) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var url by remember { mutableStateOf(initialUrl) }
    var interval by remember {
        mutableStateOf(if (initialIntervalMinutes > 0L) initialIntervalMinutes.toString() else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("配置名称") },
                    placeholder = { Text("例如：我的订阅") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (allowUrlEdit) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("订阅链接 (URL)") },
                        placeholder = { Text("https://...") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = interval,
                        onValueChange = { interval = it.filter { c -> c.isDigit() } },
                        label = { Text("自动更新间隔（分钟，留空关闭）") },
                        placeholder = { Text("例如：1440（最低 15 分钟）") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(name, url, interval.toLongOrNull() ?: 0L)
                },
            ) {
                Text(confirmText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}
