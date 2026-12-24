package com.github.kr328.clash.ui.state

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.ConfigurationOverride
import com.github.kr328.clash.core.model.FetchStatus
import com.github.kr328.clash.core.model.Provider
import com.github.kr328.clash.core.model.ProxyGroup
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.remote.Broadcasts
import com.github.kr328.clash.remote.FilesClient
import com.github.kr328.clash.remote.Remote
import com.github.kr328.clash.remote.StatusClient
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.ui.theme.ClashAccent
import com.github.kr328.clash.util.startClashService
import com.github.kr328.clash.util.stopClashService
import com.github.kr328.clash.util.withClash
import com.github.kr328.clash.util.withProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID

data class ProxyGroupUi(
    val name: String,
    val group: ProxyGroup,
)

data class StorageStats(
    val importedBytes: Long = 0L,
    val pendingBytes: Long = 0L,
    val geoBytes: Long = 0L,
    val logsBytes: Long = 0L,
    val dbBytes: Long = 0L,
) {
    val totalBytes: Long
        get() = importedBytes + pendingBytes + geoBytes + logsBytes + dbBytes
}

data class GeoFileInfo(
    val title: String,
    val fileName: String,
    val description: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val exists: Boolean,
)

data class LanShareState(
    val allowLan: Boolean = false,
    val mixedPort: String = "7890",
    val httpPort: String = "",
    val socksPort: String = "",
    val bindAddress: String = "*",
    val localAddresses: List<Pair<String, String>> = emptyList(),
)

data class ClashUiState(
    val isRunning: Boolean = false,
    val isTransitioning: Boolean = false,
    val startTimeMillis: Long = 0L,
    val elapsedText: String = "00:00:00",
    val activeProfile: Profile? = null,
    val profiles: List<Profile> = emptyList(),
    val switchingProfileId: UUID? = null,
    val outboundMode: TunnelState.Mode = TunnelState.Mode.Rule,
    val proxyGroupNames: List<String> = emptyList(),
    val proxyGroups: Map<String, ProxyGroup> = emptyMap(),
    val totalUniqueProxies: Int = 0,
    val primaryNodeName: String? = null,
    val primaryNodeDelay: Int? = null,
    val testingGroups: Set<String> = emptySet(),
    val proxySort: ProxySort = ProxySort.Default,
    val proxyColumns: Int = 2,
    val proxyExcludeNotSelectable: Boolean = false,
    val rulesSummary: RulesSummary = RulesSummary(),
    val uploadSpeedBytes: Long = 0L,
    val downloadSpeedBytes: Long = 0L,
    val uploadTotalBytes: Long = 0L,
    val downloadTotalBytes: Long = 0L,
    val uploadHistory: List<Long> = List(30) { 0L },
    val downloadHistory: List<Long> = List(30) { 0L },
    val providers: List<Provider> = emptyList(),
    val updatingProviders: Set<String> = emptySet(),
    val coreVersion: String = "mihomo",
    val lanShare: LanShareState = LanShareState(),
    val storageStats: StorageStats = StorageStats(),
    val geoFiles: List<GeoFileInfo> = emptyList(),
    val accent: ClashAccent = ClashAccent.Blue,
    val speedUnit: SpeedUnit = SpeedUnit.Bits,
    val profileCommitStatus: String? = null,
    val isUpdatingProfiles: Boolean = false,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
)

class ClashViewModel(application: Application) : AndroidViewModel(application) {
    private val app: Application = application
    val uiStore = UiStore(app)
    val serviceStore = ServiceStore(app)
    val prefs = ClashLightPrefs(app)
    private val statusClient = StatusClient(app)
    private val filesClient = FilesClient(app)

    private val _state = MutableStateFlow(
        ClashUiState(
            proxySort = uiStore.proxySort,
            proxyColumns = uiStore.proxyLine.coerceIn(1, 2),
            proxyExcludeNotSelectable = uiStore.proxyExcludeNotSelectable,
            accent = prefs.accent,
            speedUnit = prefs.speedUnit,
        )
    )
    val state: StateFlow<ClashUiState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var feedbackJob: Job? = null

    private val broadcastObserver = object : Broadcasts.Observer {
        override fun onServiceRecreated() {
            _state.update {
                it.copy(
                    isRunning = false,
                    isTransitioning = false,
                    startTimeMillis = 0L,
                    elapsedText = "00:00:00",
                )
            }
            refreshAll()
        }

        override fun onStarted() {
            val status = statusClient.runningStatus()
            _state.update {
                it.copy(
                    isRunning = true,
                    isTransitioning = false,
                    startTimeMillis = status?.startTimeMillis?.takeIf { t -> t > 0L }
                        ?: System.currentTimeMillis(),
                )
            }
            startTrafficTicker()
            refreshAll()
        }

        override fun onStopped(cause: String?) {
            stopTrafficTicker()
            _state.update {
                it.copy(
                    isRunning = false,
                    isTransitioning = false,
                    startTimeMillis = 0L,
                    elapsedText = "00:00:00",
                    uploadSpeedBytes = 0L,
                    downloadSpeedBytes = 0L,
                    uploadHistory = List(30) { 0L },
                    downloadHistory = List(30) { 0L },
                )
            }
            if (!cause.isNullOrBlank()) {
                showFeedback("服务已停止：$cause", isError = true)
            }
            refreshAll()
        }

        override fun onProfileChanged() {
            refreshProfiles()
            refreshRulesForActiveProfile()
        }

        override fun onProfileUpdateCompleted(uuid: UUID?) {
            showFeedback("订阅更新完成")
            refreshProfiles()
            refreshRulesForActiveProfile()
        }

        override fun onProfileUpdateFailed(uuid: UUID?, reason: String?) {
            showFeedback("订阅更新失败：${reason ?: "未知错误"}", isError = true)
            refreshProfiles()
        }

        override fun onProfileLoaded() {
            val status = statusClient.runningStatus()
            _state.update {
                it.copy(
                    isRunning = status != null,
                    isTransitioning = false,
                    startTimeMillis = status?.startTimeMillis ?: it.startTimeMillis,
                )
            }
            refreshAll()
        }
    }

    init {
        Remote.broadcasts.addObserver(broadcastObserver)
        syncInitialStatus()
        refreshAll()
    }

    override fun onCleared() {
        Remote.broadcasts.removeObserver(broadcastObserver)
        stopTrafficTicker()
        super.onCleared()
    }

    fun onForeground() {
        syncInitialStatus()
        refreshAll()
    }

    private fun syncInitialStatus() {
        val status = statusClient.runningStatus()
        val running = status != null
        _state.update {
            it.copy(
                isRunning = running,
                isTransitioning = false,
                startTimeMillis = status?.startTimeMillis ?: 0L,
            )
        }
        if (running) {
            startTrafficTicker()
        } else {
            stopTrafficTicker()
        }
    }

    fun refreshAll() {
        refreshProfiles()
        refreshClashState()
        refreshRulesForActiveProfile()
        refreshLanShare()
        refreshStorageAndGeo()
    }

    fun refreshProfiles() {
        viewModelScope.launch {
            runCatching {
                val all = withProfile { queryAll() }
                val active = withProfile { queryActive() }
                _state.update {
                    it.copy(
                        profiles = all,
                        activeProfile = active,
                        switchingProfileId = null,
                    )
                }
            }.onFailure {
                Log.w("Refresh profiles failed: ${it.message}", it)
            }
        }
    }

    fun refreshClashState() {
        viewModelScope.launch {
            runCatching {
                val tunnel = withClash { queryTunnelState() }
                val coreVer = withClash { queryCoreVersion() }.replace("_", "-")
                val providers = withClash { queryProviders() }
                val names = withClash { queryProxyGroupNames(uiStore.proxyExcludeNotSelectable) }
                val sort = uiStore.proxySort
                val groupsMap = linkedMapOf<String, ProxyGroup>()
                names.forEach { groupName ->
                    groupsMap[groupName] = withClash { queryProxyGroup(groupName, sort) }
                }

                val uniqueProxies = groupsMap.values
                    .flatMap { it.proxies }
                    .filterNot { it.isGroup }
                    .map { it.name }
                    .toSet()
                    .size
                    .let { if (it == 0) groupsMap.values.flatMap { g -> g.proxies }.map { p -> p.name }.toSet().size else it }

                val (nodeName, nodeDelay) = resolvePrimaryNode(names, groupsMap)

                val persistMode = withClash { queryOverride(Clash.OverrideSlot.Persist).mode }
                val displayMode = if (_state.value.isRunning) {
                    tunnel.mode
                } else {
                    persistMode ?: tunnel.mode
                }

                _state.update {
                    it.copy(
                        outboundMode = displayMode,
                        coreVersion = coreVer,
                        providers = providers,
                        proxyGroupNames = names,
                        proxyGroups = groupsMap,
                        totalUniqueProxies = uniqueProxies,
                        primaryNodeName = nodeName,
                        primaryNodeDelay = nodeDelay,
                    )
                }
            }.onFailure {
                Log.w("Refresh clash state failed: ${it.message}", it)
            }
        }
    }

    private fun resolvePrimaryNode(
        names: List<String>,
        groups: Map<String, ProxyGroup>,
    ): Pair<String?, Int?> {
        val preferred = uiStore.proxyLastGroup.takeIf { it in groups }
            ?: names.firstOrNull { groups[it]?.type == "Selector" }
            ?: names.firstOrNull()
            ?: return null to null

        var currentGroup = groups[preferred] ?: return null to null
        var visited = 0
        var chosenName = currentGroup.now
        var chosenDelay: Int? = null

        while (visited < 6 && chosenName.isNotBlank()) {
            visited++
            val proxy = currentGroup.proxies.firstOrNull { it.name == chosenName }
            if (proxy == null) break
            chosenDelay = proxy.delay.takeIf { it in 1..65534 }
            val nextGroup = groups[proxy.name]
            if (proxy.isGroup && nextGroup != null && nextGroup.now.isNotBlank()) {
                currentGroup = nextGroup
                chosenName = nextGroup.now
            } else {
                break
            }
        }

        return chosenName.takeIf { it.isNotBlank() } to chosenDelay
    }

    fun refreshRulesForActiveProfile() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val active = withProfile { queryActive() } ?: run {
                    _state.update { it.copy(rulesSummary = RulesSummary()) }
                    return@launch
                }
                val uri = filesClient.buildDocumentUri("${active.uuid}/config.yaml")
                val text = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                }
                if (!text.isNullOrBlank()) {
                    val parsed = RuleParser.parseYaml(text, schemeName = "原始配置")
                    _state.update { it.copy(rulesSummary = parsed) }
                } else {
                    _state.update { it.copy(rulesSummary = RulesSummary(schemeName = "原始配置")) }
                }
            }.onFailure {
                Log.w("Parse rules YAML failed: ${it.message}")
            }
        }
    }

    private fun startTrafficTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (isActive) {
                runCatching {
                    val now = withClash { queryTrafficNow() }
                    val total = withClash { queryTrafficTotal() }
                    val upNow = TrafficFormat.unpackUploadBytes(now)
                    val downNow = TrafficFormat.unpackDownloadBytes(now)
                    val upTotal = TrafficFormat.unpackUploadBytes(total)
                    val downTotal = TrafficFormat.unpackDownloadBytes(total)
                    val startedAt = _state.value.startTimeMillis.takeIf { it > 0L }
                        ?: statusClient.runningStatus()?.startTimeMillis
                        ?: 0L
                    val elapsed = if (startedAt > 0L) {
                        TrafficFormat.formatDuration(System.currentTimeMillis() - startedAt)
                    } else {
                        "00:00:00"
                    }

                    _state.update { s ->
                        s.copy(
                            startTimeMillis = startedAt,
                            elapsedText = elapsed,
                            uploadSpeedBytes = upNow,
                            downloadSpeedBytes = downNow,
                            uploadTotalBytes = upTotal,
                            downloadTotalBytes = downTotal,
                            uploadHistory = (s.uploadHistory.drop(1) + upNow),
                            downloadHistory = (s.downloadHistory.drop(1) + downNow),
                        )
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun stopTrafficTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    /**
     * Toggles VPN/Clash service. Returns a VpnService.prepare Intent if VPN permission
     * is required from the user; null otherwise.
     */
    suspend fun toggleClash(): Intent? {
        if (_state.value.isRunning) {
            _state.update { it.copy(isTransitioning = true) }
            app.stopClashService()
            return null
        }

        val active = runCatching { withProfile { queryActive() } }.getOrNull()
        if (active == null || !active.imported) {
            showFeedback("请先导入并选中一个可用配置", isError = true)
            return null
        }

        _state.update { it.copy(isTransitioning = true) }
        val vpnRequest = app.startClashService()
        if (vpnRequest != null) {
            _state.update { it.copy(isTransitioning = false) }
            return vpnRequest
        }
        return null
    }

    fun startAfterVpnPermissionGranted() {
        _state.update { it.copy(isTransitioning = true) }
        val req = app.startClashService()
        if (req != null) {
            _state.update { it.copy(isTransitioning = false) }
            showFeedback("未能获取 VPN 授权", isError = true)
        }
    }

    fun setOutboundMode(mode: TunnelState.Mode) {
        _state.update { it.copy(outboundMode = mode) }
        viewModelScope.launch {
            runCatching {
                withClash {
                    val persist = queryOverride(Clash.OverrideSlot.Persist)
                    persist.mode = mode
                    patchOverride(Clash.OverrideSlot.Persist, persist)

                    val session = queryOverride(Clash.OverrideSlot.Session)
                    session.mode = mode
                    patchOverride(Clash.OverrideSlot.Session, session)
                }
            }.onFailure {
                showFeedback("切换出站模式失败：${it.message}", isError = true)
            }
        }
    }

    fun selectProfile(profile: Profile) {
        if (!profile.imported) {
            showFeedback("该配置尚未保存提交，请先在配置管理中编辑保存", isError = true)
            return
        }
        _state.update { it.copy(switchingProfileId = profile.uuid) }
        viewModelScope.launch {
            runCatching {
                withProfile { setActive(profile) }
                refreshProfiles()
                refreshRulesForActiveProfile()
                if (_state.value.isRunning) {
                    delay(350)
                    refreshClashState()
                }
                showFeedback("已切换至 ${profile.name}")
            }.onFailure {
                _state.update { it.copy(switchingProfileId = null) }
                showFeedback("切换配置失败：${it.message}", isError = true)
            }
        }
    }

    fun selectProxy(groupName: String, proxyName: String) {
        uiStore.proxyLastGroup = groupName
        viewModelScope.launch {
            runCatching {
                val ok = withClash { patchSelector(groupName, proxyName) }
                if (ok) {
                    val updated = withClash { queryProxyGroup(groupName, uiStore.proxySort) }
                    _state.update { s ->
                        val nextGroups = s.proxyGroups.toMutableMap().apply { put(groupName, updated) }
                        val (nodeName, nodeDelay) = resolvePrimaryNode(s.proxyGroupNames, nextGroups)
                        s.copy(
                            proxyGroups = nextGroups,
                            primaryNodeName = nodeName,
                            primaryNodeDelay = nodeDelay,
                        )
                    }
                } else {
                    showFeedback("该分组不支持手动切换节点", isError = false)
                }
            }.onFailure {
                showFeedback("切换节点失败：${it.message}", isError = true)
            }
        }
    }

    fun testGroupDelay(groupName: String) {
        if (groupName in _state.value.testingGroups) return
        _state.update { it.copy(testingGroups = it.testingGroups + groupName) }
        viewModelScope.launch {
            try {
                withClash { healthCheck(groupName) }
                val updated = withClash { queryProxyGroup(groupName, uiStore.proxySort) }
                _state.update { s ->
                    val nextGroups = s.proxyGroups.toMutableMap().apply { put(groupName, updated) }
                    val (nodeName, nodeDelay) = resolvePrimaryNode(s.proxyGroupNames, nextGroups)
                    s.copy(
                        proxyGroups = nextGroups,
                        primaryNodeName = nodeName,
                        primaryNodeDelay = nodeDelay,
                    )
                }
            } catch (e: Exception) {
                showFeedback("测速失败：${e.message}", isError = true)
            } finally {
                _state.update { it.copy(testingGroups = it.testingGroups - groupName) }
            }
        }
    }

    fun setProxySort(sort: ProxySort) {
        uiStore.proxySort = sort
        _state.update { it.copy(proxySort = sort) }
        refreshClashState()
    }

    fun setProxyColumns(columns: Int) {
        val clamped = columns.coerceIn(1, 2)
        uiStore.proxyLine = clamped
        _state.update { it.copy(proxyColumns = clamped) }
    }

    fun setProxyExcludeNotSelectable(exclude: Boolean) {
        uiStore.proxyExcludeNotSelectable = exclude
        _state.update { it.copy(proxyExcludeNotSelectable = exclude) }
        refreshClashState()
    }

    fun importUrlProfile(
        name: String,
        url: String,
        intervalMinutes: Long,
        onComplete: (Boolean) -> Unit,
    ) {
        val cleanName = name.trim().ifBlank { "新订阅配置" }
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            showFeedback("请输入有效的订阅链接", isError = true)
            onComplete(false)
            return
        }
        val intervalMs = if (intervalMinutes > 0L) intervalMinutes.coerceAtLeast(15L) * 60_000L else 0L

        viewModelScope.launch {
            _state.update { it.copy(profileCommitStatus = "正在创建配置…") }
            var createdUuid: UUID? = null
            try {
                withProfile {
                    val uuid = create(Profile.Type.Url, cleanName, cleanUrl)
                    createdUuid = uuid
                    patch(uuid, cleanName, cleanUrl, intervalMs, null)
                    commit(uuid) { status ->
                        _state.update { it.copy(profileCommitStatus = formatFetchStatus(status)) }
                    }
                    val committed = queryByUUID(uuid)
                    if (committed != null && committed.imported) {
                        setActive(committed)
                    }
                }
                _state.update { it.copy(profileCommitStatus = null) }
                refreshProfiles()
                refreshRulesForActiveProfile()
                showFeedback("已导入并选中「$cleanName」")
                onComplete(true)
            } catch (e: Exception) {
                createdUuid?.let { id ->
                    runCatching { withProfile { release(id) } }
                }
                _state.update { it.copy(profileCommitStatus = null) }
                showFeedback("导入失败：${e.message ?: "请检查网络或配置格式"}", isError = true)
                onComplete(false)
            }
        }
    }

    fun importLocalFileProfile(
        name: String,
        sourceUri: Uri,
        onComplete: (Boolean) -> Unit,
    ) {
        val cleanName = name.trim().ifBlank { "本地配置" }
        viewModelScope.launch {
            _state.update { it.copy(profileCommitStatus = "正在读取本地配置文件…") }
            var createdUuid: UUID? = null
            try {
                withProfile {
                    val uuid = create(Profile.Type.File, cleanName)
                    createdUuid = uuid
                    filesClient.copyDocument("$uuid/config.yaml", sourceUri)
                    commit(uuid) { status ->
                        _state.update { it.copy(profileCommitStatus = formatFetchStatus(status)) }
                    }
                    val committed = queryByUUID(uuid)
                    if (committed != null && committed.imported) {
                        setActive(committed)
                    }
                }
                _state.update { it.copy(profileCommitStatus = null) }
                refreshProfiles()
                refreshRulesForActiveProfile()
                showFeedback("已导入本地配置「$cleanName」")
                onComplete(true)
            } catch (e: Exception) {
                createdUuid?.let { id ->
                    runCatching { withProfile { release(id) } }
                }
                _state.update { it.copy(profileCommitStatus = null) }
                showFeedback("导入文件失败：${e.message}", isError = true)
                onComplete(false)
            }
        }
    }

    fun updateProfileProperties(
        profile: Profile,
        newName: String,
        newUrl: String,
        intervalMinutes: Long,
        onComplete: (Boolean) -> Unit,
    ) {
        val cleanName = newName.trim().ifBlank { profile.name }
        val cleanUrl = newUrl.trim()
        val intervalMs = if (intervalMinutes > 0L) intervalMinutes.coerceAtLeast(15L) * 60_000L else 0L

        viewModelScope.launch {
            _state.update { it.copy(profileCommitStatus = "正在保存并校验配置…") }
            try {
                withProfile {
                    patch(profile.uuid, cleanName, cleanUrl, intervalMs, profile.ageSecretKey)
                    commit(profile.uuid) { status ->
                        _state.update { it.copy(profileCommitStatus = formatFetchStatus(status)) }
                    }
                }
                _state.update { it.copy(profileCommitStatus = null) }
                refreshProfiles()
                refreshRulesForActiveProfile()
                showFeedback("已保存配置「$cleanName」")
                onComplete(true)
            } catch (e: Exception) {
                _state.update { it.copy(profileCommitStatus = null) }
                showFeedback("保存失败：${e.message}", isError = true)
                onComplete(false)
            }
        }
    }

    fun updateSingleProfile(profile: Profile) {
        if (profile.type == Profile.Type.File) {
            showFeedback("本地文件配置无需在线更新")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isUpdatingProfiles = true) }
            try {
                withProfile { update(profile.uuid) }
                refreshProfiles()
                refreshRulesForActiveProfile()
                showFeedback("已更新「${profile.name}」")
            } catch (e: Exception) {
                showFeedback("更新失败：${e.message}", isError = true)
            } finally {
                _state.update { it.copy(isUpdatingProfiles = false) }
            }
        }
    }

    fun updateAllProfiles() {
        viewModelScope.launch {
            _state.update { it.copy(isUpdatingProfiles = true) }
            try {
                withProfile {
                    queryAll().forEach { p ->
                        if (p.imported && p.type != Profile.Type.File) {
                            runCatching { update(p.uuid) }
                        }
                    }
                }
                refreshProfiles()
                refreshRulesForActiveProfile()
                showFeedback("全部订阅已触发更新")
            } finally {
                _state.update { it.copy(isUpdatingProfiles = false) }
            }
        }
    }

    fun deleteProfile(profile: Profile) {
        viewModelScope.launch {
            runCatching {
                withProfile { delete(profile.uuid) }
                refreshProfiles()
                refreshRulesForActiveProfile()
                showFeedback("已删除「${profile.name}」")
            }.onFailure {
                showFeedback("删除失败：${it.message}", isError = true)
            }
        }
    }

    fun cloneProfile(profile: Profile) {
        viewModelScope.launch {
            runCatching {
                withProfile {
                    val clonedId = clone(profile.uuid)
                    commit(clonedId)
                }
                refreshProfiles()
                showFeedback("已克隆「${profile.name}」")
            }.onFailure {
                showFeedback("克隆失败：${it.message}", isError = true)
            }
        }
    }

    fun updateProvider(provider: Provider) {
        val key = "${provider.type}:${provider.name}"
        if (key in _state.value.updatingProviders) return
        _state.update { it.copy(updatingProviders = it.updatingProviders + key) }
        viewModelScope.launch {
            try {
                withClash { updateProvider(provider.type, provider.name) }
                refreshClashState()
                showFeedback("已更新外部资源 ${provider.name}")
            } catch (e: Exception) {
                showFeedback("更新 ${provider.name} 失败：${e.message}", isError = true)
            } finally {
                _state.update { it.copy(updatingProviders = it.updatingProviders - key) }
            }
        }
    }

    fun updateAllProviders() {
        val current = _state.value.providers
        if (current.isEmpty()) return
        current.forEach { updateProvider(it) }
    }

    fun refreshLanShare() {
        viewModelScope.launch {
            val addresses = withContext(Dispatchers.IO) { enumerateLocalIpv4() }
            runCatching {
                val override = withClash { queryOverride(Clash.OverrideSlot.Persist) }
                _state.update {
                    it.copy(
                        lanShare = LanShareState(
                            allowLan = override.allowLan ?: false,
                            mixedPort = override.mixedPort?.toString() ?: "",
                            httpPort = override.httpPort?.toString() ?: "",
                            socksPort = override.socksPort?.toString() ?: "",
                            bindAddress = override.bindAddress ?: "*",
                            localAddresses = addresses,
                        )
                    )
                }
            }.onFailure {
                _state.update { it.copy(lanShare = it.lanShare.copy(localAddresses = addresses)) }
            }
        }
    }

    fun saveLanShare(
        allowLan: Boolean,
        mixedPort: String,
        httpPort: String,
        socksPort: String,
        bindAddress: String,
    ) {
        viewModelScope.launch {
            runCatching {
                withClash {
                    val o: ConfigurationOverride = queryOverride(Clash.OverrideSlot.Persist)
                    o.allowLan = allowLan
                    o.mixedPort = mixedPort.trim().toIntOrNull()?.takeIf { it in 1..65535 }
                    o.httpPort = httpPort.trim().toIntOrNull()?.takeIf { it in 1..65535 }
                    o.socksPort = socksPort.trim().toIntOrNull()?.takeIf { it in 1..65535 }
                    o.bindAddress = bindAddress.trim().ifBlank { null }
                    patchOverride(Clash.OverrideSlot.Persist, o)
                }
                refreshLanShare()
                showFeedback("局域网共享设置已保存")
            }.onFailure {
                showFeedback("保存局域网设置失败：${it.message}", isError = true)
            }
        }
    }

    fun requestCoreGc() {
        viewModelScope.launch {
            runCatching {
                withClash { forceGc() }
                showFeedback("已触发核心内存回收")
            }.onFailure {
                showFeedback("操作失败：${it.message}", isError = true)
            }
        }
    }

    fun restartCoreIfRunning() {
        if (!_state.value.isRunning) {
            showFeedback("核心当前未运行")
            return
        }
        viewModelScope.launch {
            app.stopClashService()
            delay(500)
            app.startClashService()
            showFeedback("正在重启核心服务…")
        }
    }

    fun refreshStorageAndGeo() {
        viewModelScope.launch(Dispatchers.IO) {
            val filesDir = app.filesDir
            val cacheDir = app.cacheDir
            val importedBytes = dirSize(File(filesDir, "imported"))
            val pendingBytes = dirSize(File(filesDir, "pending"))
            val clashDir = File(filesDir, "clash")
            val geoBytes = dirSize(clashDir)
            val logsBytes = dirSize(File(cacheDir, "logs"))
            val dbDir = File(app.applicationInfo.dataDir, "databases")
            val dbBytes = dirSize(dbDir)

            val geoSpecs = listOf(
                Triple("GeoIP", "geoip.metadb", "IP 地理位置规则数据库"),
                Triple("GeoSite", "geosite.dat", "域名分类规则数据库"),
                Triple("Country (MMDB)", "country.mmdb", "MaxMind 国家/地区库"),
                Triple("ASN", "ASN.mmdb", "自治系统号数据库"),
            )
            val geoFiles = geoSpecs.map { (title, fileName, desc) ->
                val f = File(clashDir, fileName)
                GeoFileInfo(
                    title = title,
                    fileName = fileName,
                    description = desc,
                    sizeBytes = if (f.exists()) f.length() else 0L,
                    lastModified = if (f.exists()) f.lastModified() else 0L,
                    exists = f.exists(),
                )
            }

            _state.update {
                it.copy(
                    storageStats = StorageStats(
                        importedBytes = importedBytes,
                        pendingBytes = pendingBytes,
                        geoBytes = geoBytes,
                        logsBytes = logsBytes,
                        dbBytes = dbBytes,
                    ),
                    geoFiles = geoFiles,
                )
            }
        }
    }

    fun clearLogsCache() {
        viewModelScope.launch(Dispatchers.IO) {
            File(app.cacheDir, "logs").deleteRecursively()
            refreshStorageAndGeo()
            showFeedback("已清理历史日志缓存")
        }
    }

    fun clearPendingCache() {
        viewModelScope.launch(Dispatchers.IO) {
            File(app.filesDir, "pending").deleteRecursively()
            refreshStorageAndGeo()
            showFeedback("已清理未提交临时文件")
        }
    }

    fun setAccent(accent: ClashAccent) {
        prefs.accent = accent
        _state.update { it.copy(accent = accent) }
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        prefs.speedUnit = unit
        _state.update { it.copy(speedUnit = unit) }
    }

    fun showFeedback(message: String, isError: Boolean = false) {
        feedbackJob?.cancel()
        _state.update { it.copy(feedbackMessage = message, feedbackIsError = isError) }
        feedbackJob = viewModelScope.launch {
            delay(2600L)
            _state.update { it.copy(feedbackMessage = null) }
        }
    }

    private fun formatFetchStatus(status: FetchStatus): String {
        return when (status.action) {
            FetchStatus.Action.FetchConfiguration -> "正在下载配置：${status.args.firstOrNull().orEmpty()}"
            FetchStatus.Action.FetchProviders -> "正在拉取外部资源：${status.args.firstOrNull().orEmpty()}"
            FetchStatus.Action.Verifying -> "正在校验配置规则…"
            else -> "正在解析订阅信息…"
        }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun enumerateLocalIpv4(): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase()
                if (name.startsWith("tun") || name.startsWith("rmnet") || name.startsWith("dummy")) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        val label = when {
                            name.startsWith("wlan") || name.startsWith("wifi") -> "Wi-Fi ($name)"
                            name.startsWith("ap") || name.startsWith("swlan") -> "热点 ($name)"
                            name.startsWith("eth") -> "以太网 ($name)"
                            else -> name
                        }
                        result.add(label to host)
                    }
                }
            }
        }
        return result
    }
}
