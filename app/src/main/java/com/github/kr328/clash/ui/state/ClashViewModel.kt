package com.github.kr328.clash.ui.state

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.github.kr328.clash.BuildConfig
import com.github.kr328.clash.common.constants.Intents
import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.common.util.uuid
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.ConfigurationOverride
import com.github.kr328.clash.core.model.FetchStatus
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.core.model.Provider
import com.github.kr328.clash.core.model.Proxy
import com.github.kr328.clash.core.model.ProxyGroup
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.remote.Broadcasts
import com.github.kr328.clash.remote.FilesClient
import com.github.kr328.clash.remote.Remote
import com.github.kr328.clash.remote.StatusClient
import com.github.kr328.clash.service.ProfileProcessor
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.remote.ILogObserver
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.service.util.ProfileNamePolicy
import com.github.kr328.clash.service.util.sendLogRecordingChanged
import com.github.kr328.clash.service.util.sendLogsCleared
import com.github.kr328.clash.service.util.writeFileAtomically
import com.github.kr328.clash.ui.theme.ClashAccent
import com.github.kr328.clash.ui.theme.ClashThemeMode
import com.github.kr328.clash.util.startClashService
import com.github.kr328.clash.util.stopClashService
import com.github.kr328.clash.util.withClash
import com.github.kr328.clash.util.withProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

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
    val allowLanOverridden: Boolean = false,
    val mixedPort: String = "",
    val httpPort: String = "",
    val socksPort: String = "",
    val bindAddress: String = "*",
    val authentication: List<String> = emptyList(),
    val localAddresses: List<Pair<String, String>> = emptyList(),
)

@Immutable
data class EgressIpState(
    val address: String? = null,
    val country: String? = null,
    val isp: String? = null,
    val isChecking: Boolean = false,
    val error: String? = null,
)

@Serializable
data class CoreConnectionItem(
    val id: String = "",
    val network: String = "",
    val type: String = "",
    val host: String = "",
    val dstIP: String = "",
    val dstPort: Int = 0,
    val process: String = "",
    val chains: List<String> = emptyList(),
    val rule: String = "",
    val rulePayload: String = "",
    val upload: Long = 0L,
    val download: Long = 0L,
    val startMillis: Long = 0L,
)

@Immutable
data class CoreRequestHistoryItem(
    val id: String,
    val connection: CoreConnectionItem,
    val firstSeenMillis: Long,
    val lastSeenMillis: Long,
    val closedAtMillis: Long? = null,
) {
    val isActive: Boolean
        get() = closedAtMillis == null
}

sealed interface DeepLinkAction {
    data class OpenProfileImport(
        val url: String,
        val name: String,
        val intervalMinutes: Long,
    ) : DeepLinkAction

    data class OpenProfiles(
        val focusProfileUuid: UUID? = null,
    ) : DeepLinkAction

    data class OpenActivity(
        val tabIndex: Int = 0,
    ) : DeepLinkAction
}

@Serializable
data class CoreConnectionsSnapshot(
    val uploadTotal: Long = 0L,
    val downloadTotal: Long = 0L,
    val memory: Long = 0L,
    val connections: List<CoreConnectionItem> = emptyList(),
)

@Serializable
data class CoreRuntimeStats(
    val allocBytes: Long = 0L,
    val sysBytes: Long = 0L,
    val heapInuseBytes: Long = 0L,
    val rssBytes: Long = 0L,
    val goroutines: Int = 0,
)

@Serializable
data class CoreDnsQueryResult(
    val host: String = "",
    val recordType: String = "A",
    val addresses: List<String> = emptyList(),
    val elapsedMs: Long = 0L,
    val error: String = "",
)

@Serializable
data class BackupPayload(
    val formatVersion: Int = 1,
    val exportedAt: Long = 0L,
    val accent: String = ClashAccent.Blue.name,
    val themeMode: String = ClashThemeMode.System.name,
    val pureBlackDark: Boolean = false,
    val speedUnit: String = SpeedUnit.Bits.name,
    val proxyRowDensity: String = ProxyRowDensity.Standard.name,
    val delayTestUrl: String = ClashLightPrefs.DEFAULT_DELAY_TEST_URL,
    val closeConnectionsOnSwitch: Boolean = true,
    val activityRecordingEnabled: Boolean = false,
    val logRetentionDays: Int = LogRetention.SevenDays.days,
    val override: ConfigurationOverride = ConfigurationOverride(),
    val profileUrls: List<BackupProfileRef> = emptyList(),
)

@Serializable
data class BackupProfileRef(
    val name: String,
    val url: String,
    val interval: Long,
)

@Immutable
data class LogEntry(
    val id: Long,
    val message: LogMessage,
)

@Immutable
data class LiveTrafficState(
    val elapsedText: String = "00:00:00",
    val uploadSpeedBytes: Long = 0L,
    val downloadSpeedBytes: Long = 0L,
    val uploadTotalBytes: Long = 0L,
    val downloadTotalBytes: Long = 0L,
    val uploadHistory: List<Long> = EMPTY_TRAFFIC_HISTORY,
    val downloadHistory: List<Long> = EMPTY_TRAFFIC_HISTORY,
    val version: Int = 0,
) {
    companion object {
        val EMPTY_TRAFFIC_HISTORY: List<Long> = List(30) { 0L }
    }
}

data class ClashUiState(
    val isRunning: Boolean = false,
    val isTransitioning: Boolean = false,
    val startTimeMillis: Long = 0L,
    val activeProfile: Profile? = null,
    val profiles: List<Profile> = emptyList(),
    val profileNodeCounts: Map<UUID, Int> = emptyMap(),
    val switchingProfileId: UUID? = null,
    val outboundMode: TunnelState.Mode = TunnelState.Mode.Rule,
    val proxyGroupNames: List<String> = emptyList(),
    val proxyGroups: Map<String, ProxyGroup> = emptyMap(),
    val totalUniqueProxies: Int = 0,
    val primaryNodeName: String? = null,
    val primaryNodeDelay: Int? = null,
    val testingGroups: Set<String> = emptySet(),
    val testingNodes: Set<String> = emptySet(),
    val singleNodeDelays: Map<String, Int> = emptyMap(),
    val sweepProgress: Pair<Int, Int>? = null,
    val proxySort: ProxySort = ProxySort.Default,
    val proxyRowDensity: ProxyRowDensity = ProxyRowDensity.Standard,
    val proxyExcludeNotSelectable: Boolean = false,
    val rulesSummary: RulesSummary = RulesSummary(),
    val egressIp: EgressIpState = EgressIpState(),
    val lanIp: String? = null,
    val lanInterfaceLabel: String? = null,
    val connections: List<CoreConnectionItem> = emptyList(),
    val requestHistory: List<CoreRequestHistoryItem> = emptyList(),
    val runtimeStats: CoreRuntimeStats = CoreRuntimeStats(),
    val dnsQueryResult: CoreDnsQueryResult? = null,
    val isQueryingDns: Boolean = false,
    val persistOverride: ConfigurationOverride = ConfigurationOverride(),
    val persistOverrideCorrupted: Boolean = false,
    val activeProfileIpv6Facts: ProfileIpv6Facts? = null,
    val providers: List<Provider> = emptyList(),
    val updatingProviders: Set<String> = emptySet(),
    val coreVersion: String = "mihomo",
    val lanShare: LanShareState = LanShareState(),
    val storageStats: StorageStats = StorageStats(),
    val geoFiles: List<GeoFileInfo> = emptyList(),
    val accent: ClashAccent = ClashAccent.Blue,
    val themeMode: ClashThemeMode = ClashThemeMode.System,
    val pureBlackDark: Boolean = false,
    val speedUnit: SpeedUnit = SpeedUnit.Bits,
    val delayTestUrl: String = ClashLightPrefs.DEFAULT_DELAY_TEST_URL,
    val closeConnectionsOnSwitch: Boolean = true,
    val logRecordingEnabled: Boolean = false,
    val logRetention: LogRetention = LogRetention.SevenDays,
    val logSeverityFilter: LogSeverityFilter = LogSeverityFilter.All,
    val requestsPaused: Boolean = false,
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
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    private val _state = MutableStateFlow(
        ClashUiState(
            proxySort = uiStore.proxySort,
            proxyRowDensity = prefs.proxyRowDensity,
            proxyExcludeNotSelectable = uiStore.proxyExcludeNotSelectable,
            accent = prefs.accent,
            themeMode = prefs.themeMode,
            pureBlackDark = prefs.pureBlackDark,
            speedUnit = prefs.speedUnit,
            delayTestUrl = prefs.delayTestUrl,
            closeConnectionsOnSwitch = prefs.closeConnectionsOnSwitch,
            logRecordingEnabled = prefs.logRecordingEnabled,
            logRetention = prefs.logRetention,
            logSeverityFilter = prefs.logSeverityFilter,
        )
    )
    val state: StateFlow<ClashUiState> = _state.asStateFlow()

    /**
     * High-frequency 1s live traffic & elapsed state isolated from [ClashUiState] so ticks never
     * trigger full-app / full-Home recompositions during scrolling.
     */
    private val _trafficState = MutableStateFlow(LiveTrafficState())
    val trafficState: StateFlow<LiveTrafficState> = _trafficState.asStateFlow()

    /** Isolated LAN IP refresh spinner state so tapping LAN refresh only recomposes LanIpCard. */
    private val _lanRefreshing = MutableStateFlow(false)
    val lanRefreshing: StateFlow<Boolean> = _lanRefreshing.asStateFlow()

    /**
     * High-frequency live core logs isolated from [ClashUiState] (like [trafficState]) so batched
     * log flushes never trigger full-app recompositions outside Activity -> Logs.
     */
    private val _liveLogs = MutableStateFlow<List<LogEntry>>(emptyList())
    val liveLogs: StateFlow<List<LogEntry>> = _liveLogs.asStateFlow()

    private val _pendingDeepLink = MutableStateFlow<DeepLinkAction?>(null)
    val pendingDeepLink: StateFlow<DeepLinkAction?> = _pendingDeepLink.asStateFlow()

    private val requestHistoryLock = Any()
    private val requestHistoryMap = LinkedHashMap<String, CoreRequestHistoryItem>()
    private val logFileLock = Any()
    private val logSubscriptionStateLock = Any()
    private val logObserverMutex = Mutex()
    private val logSubscriptionGeneration = AtomicLong(0L)
    private val profileNodeCountCacheLock = Any()
    private val profileNodeCountCache = HashMap<UUID, Pair<Long, Int>>()
    private class CoalescingRefreshGuard {
        private val inFlight = AtomicBoolean(false)
        private val pendingRerun = AtomicBoolean(false)

        fun tryAcquire(coalescePending: Boolean): Boolean {
            if (inFlight.compareAndSet(false, true)) {
                pendingRerun.set(false)
                return true
            }
            if (coalescePending) {
                pendingRerun.set(true)
                if (inFlight.compareAndSet(false, true)) {
                    pendingRerun.set(false)
                    return true
                }
            }
            return false
        }

        fun consumePendingOrRelease(): Boolean {
            if (pendingRerun.compareAndSet(true, false)) {
                return true
            }
            inFlight.set(false)
            if (pendingRerun.get() && inFlight.compareAndSet(false, true)) {
                pendingRerun.set(false)
                return true
            }
            return false
        }

        fun releaseOnCancel() {
            pendingRerun.set(false)
            inFlight.set(false)
        }
    }

    private val refreshConnectionsInFlight = AtomicBoolean(false)
    private val refreshProfilesGuard = CoalescingRefreshGuard()
    private val refreshClashStateGuard = CoalescingRefreshGuard()
    private val refreshRulesGuard = CoalescingRefreshGuard()
    private val refreshLanShareGuard = CoalescingRefreshGuard()
    private val refreshRuntimeStatsGuard = CoalescingRefreshGuard()
    private val proxyGroupsMutex = Mutex()
    private val proxyGroupsGeneration = AtomicLong(0L)
    private val egressGeneration = AtomicLong(0L)
    private val activeProfileIpv6Generation = AtomicLong(0L)
    private val proxyDelayRefreshInFlight = AtomicBoolean(false)
    private val persistedLogsLoaded = AtomicBoolean(false)
    private val notifiedOverrideCorruption = AtomicBoolean(false)
    private val logSequence = AtomicLong(0L)
    private val rulesScreenRefCount = AtomicInteger(0)

    @Volatile
    private var isInForeground: Boolean = false
    @Volatile
    private var isLogSubscribed: Boolean = false
    private var lastRefreshAllElapsedMs: Long = 0L
    private var lastStatusSyncElapsedMs: Long = 0L

    private var logChannel: Channel<LogMessage>? = null
    private var logFlushJob: Job? = null

    private var tickerJob: Job? = null
    private var feedbackJob: Job? = null
    private var sweepJob: Job? = null
    private var egressJob: Job? = null

    private val broadcastObserver = object : Broadcasts.Observer {
        override fun onServiceRecreated() {
            proxyGroupsGeneration.incrementAndGet()
            egressGeneration.incrementAndGet()
            stopTrafficTicker()
            stopLogSubscription()
            egressJob?.cancel()
            _trafficState.value = LiveTrafficState()
            val updatedHistory = markAllRequestsClosed()
            _state.update {
                it.copy(
                    isRunning = false,
                    isTransitioning = false,
                    startTimeMillis = 0L,
                    egressIp = EgressIpState(),
                    connections = emptyList(),
                    requestHistory = updatedHistory,
                )
            }
            refreshAll(force = true)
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
            if (isInForeground) {
                startTrafficTicker()
            }
            refreshAll(force = true)
            checkEgressIp()
            if (isInForeground && _state.value.logRecordingEnabled) {
                startLogSubscription()
            }
        }

        override fun onStopped(cause: String?) {
            proxyGroupsGeneration.incrementAndGet()
            egressGeneration.incrementAndGet()
            stopTrafficTicker()
            stopLogSubscription()
            egressJob?.cancel()
            _trafficState.value = LiveTrafficState()
            val updatedHistory = markAllRequestsClosed()
            _state.update {
                it.copy(
                    isRunning = false,
                    isTransitioning = false,
                    startTimeMillis = 0L,
                    egressIp = EgressIpState(),
                    connections = emptyList(),
                    requestHistory = updatedHistory,
                    singleNodeDelays = emptyMap(),
                )
            }
            if (!cause.isNullOrBlank()) {
                showFeedback("服务已停止：$cause", isError = true)
            }
            refreshAll(force = true)
        }

        override fun onProfileChanged() {
            invalidateProfileNodeCountCache()
            _state.update { it.copy(singleNodeDelays = emptyMap()) }
            refreshProfiles(force = true)
            refreshRulesForActiveProfile(force = true)
        }

        override fun onProfileUpdateCompleted(uuid: UUID?) {
            invalidateProfileNodeCountCache(uuid)
            showFeedback("订阅更新完成")
            refreshProfiles(force = true)
            refreshRulesForActiveProfile(force = true)
        }

        override fun onProfileUpdateFailed(uuid: UUID?, reason: String?) {
            showFeedback("订阅更新失败：${reason ?: "未知错误"}", isError = true)
            refreshProfiles(force = true)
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
            refreshAll(force = true)
            if (status != null) {
                checkEgressIp()
            }
        }
    }

    init {
        serviceStore.logRecordingEnabled = prefs.logRecordingEnabled
        serviceStore.logRetentionDays = prefs.logRetention.days
        Remote.broadcasts.addObserver(broadcastObserver)
        syncInitialStatus()
        pruneExpiredLogsOnly()
        refreshAll()
        if (_state.value.isRunning) {
            checkEgressIp()
        }
    }

    override fun onCleared() {
        Remote.broadcasts.removeObserver(broadcastObserver)
        stopTrafficTicker()
        stopLogSubscription()
        sweepJob?.cancel()
        egressJob?.cancel()
        super.onCleared()
    }

    fun onForeground() {
        isInForeground = true
        syncInitialStatus()
        refreshAll()
        if (_state.value.logRecordingEnabled) {
            pruneAndLoadPersistedLogs(forceReload = true)
            if (_state.value.isRunning) {
                startLogSubscription()
            }
        }
    }

    fun onBackground() {
        isInForeground = false
        stopTrafficTicker()
        stopLogSubscription()
    }

    fun handleExternalIntent(intent: Intent?) {
        if (intent == null) return

        val importUrl = intent.getStringExtra(Intents.EXTRA_IMPORT_URL)?.trim()
        if (!importUrl.isNullOrEmpty()) {
            val importName = intent.getStringExtra(Intents.EXTRA_IMPORT_NAME)?.trim().orEmpty()
            val interval = intent.getLongExtra(Intents.EXTRA_IMPORT_INTERVAL_MINUTES, 0L)
            _pendingDeepLink.value = DeepLinkAction.OpenProfileImport(
                url = importUrl,
                name = importName,
                intervalMinutes = interval,
            )
            intent.removeExtra(Intents.EXTRA_IMPORT_URL)
            intent.removeExtra(Intents.EXTRA_IMPORT_NAME)
            intent.removeExtra(Intents.EXTRA_IMPORT_INTERVAL_MINUTES)
            intent.removeExtra(Intents.EXTRA_OPEN_PROFILES)
            return
        }

        if (intent.getBooleanExtra(Intents.EXTRA_OPEN_PROFILES, false)) {
            val focusUuid = intent.uuid
            _pendingDeepLink.value = DeepLinkAction.OpenProfiles(focusProfileUuid = focusUuid)
            intent.removeExtra(Intents.EXTRA_OPEN_PROFILES)
            refreshProfiles()
            return
        }

        val activityTab = intent.getIntExtra(Intents.EXTRA_OPEN_ACTIVITY_TAB, -1)
        if (activityTab in 0..2) {
            _pendingDeepLink.value = DeepLinkAction.OpenActivity(tabIndex = activityTab)
            intent.removeExtra(Intents.EXTRA_OPEN_ACTIVITY_TAB)
        }
    }

    fun consumeDeepLink() {
        _pendingDeepLink.value = null
    }

    private fun syncInitialStatus(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && lastStatusSyncElapsedMs > 0L && now - lastStatusSyncElapsedMs < 500L) {
            if (_state.value.isRunning && isInForeground) {
                startTrafficTicker()
            } else {
                stopTrafficTicker()
            }
            return
        }
        lastStatusSyncElapsedMs = now
        val status = statusClient.runningStatus()
        val running = status != null
        _state.update {
            it.copy(
                isRunning = running,
                isTransitioning = false,
                startTimeMillis = status?.startTimeMillis ?: 0L,
            )
        }
        if (running && isInForeground) {
            startTrafficTicker()
        } else {
            stopTrafficTicker()
        }
    }

    fun refreshAll(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && lastRefreshAllElapsedMs > 0L && now - lastRefreshAllElapsedMs < REFRESH_ALL_THROTTLE_MS) {
            return
        }
        lastRefreshAllElapsedMs = now
        refreshProfiles(force = force)
        refreshRulesForActiveProfile(force = force)
        viewModelScope.launch {
            val sharedOverridePair = runCatching {
                withClash {
                    val o = queryOverride(Clash.OverrideSlot.Persist)
                    o to isPersistOverrideCorrupted()
                }
            }.getOrNull()
            if (sharedOverridePair != null) {
                val (sharedOverride, corrupted) = sharedOverridePair
                _state.update { it.copy(persistOverride = sharedOverride) }
                updatePersistOverrideCorruption(corrupted)
                refreshClashState(force = force, preloadedOverride = sharedOverride)
                refreshLanShare(force = force, preloadedOverride = sharedOverride)
            } else {
                refreshClashState(force = force)
                refreshLanShare(force = force)
            }
        }
    }

    private fun updatePersistOverrideCorruption(corrupted: Boolean) {
        _state.update { it.copy(persistOverrideCorrupted = corrupted) }
        if (corrupted) {
            if (notifiedOverrideCorruption.compareAndSet(false, true)) {
                showFeedback(OVERRIDE_CORRUPTED_FEEDBACK, isError = true)
            }
        } else {
            notifiedOverrideCorruption.set(false)
        }
    }

    private fun refreshActiveProfileIpv6Facts(active: Profile?) {
        val gen = activeProfileIpv6Generation.incrementAndGet()
        if (active == null || !active.imported || !active.ageSecretKey.isNullOrBlank()) {
            _state.update { it.copy(activeProfileIpv6Facts = null) }
            return
        }
        val targetUuid = active.uuid
        viewModelScope.launch(Dispatchers.IO) {
            val facts = runCatching {
                val uri = filesClient.buildDocumentUri("$targetUuid/config.yaml")
                val text = app.contentResolver.openInputStream(uri)?.use {
                    readBoundedUtf8Text(it, MAX_CONFIG_READ_BYTES)
                }
                Ipv6CombinationAdvisor.parseProfileIpv6Facts(text)
            }.getOrNull()
            if (activeProfileIpv6Generation.get() == gen && _state.value.activeProfile?.uuid == targetUuid) {
                _state.update { it.copy(activeProfileIpv6Facts = facts) }
            }
        }
    }

    private fun invalidateProfileNodeCountCache(uuid: UUID? = null) {
        synchronized(profileNodeCountCacheLock) {
            if (uuid == null) {
                profileNodeCountCache.clear()
            } else {
                profileNodeCountCache.remove(uuid)
            }
        }
    }

    fun refreshProfiles(force: Boolean = false) {
        if (!refreshProfilesGuard.tryAcquire(coalescePending = force)) return
        viewModelScope.launch {
            var keepRunning = true
            try {
                while (keepRunning) {
                    currentCoroutineContext().ensureActive()
                    runCatching {
                        val all = withProfile { queryAll() }
                        val active = withProfile { queryActive() }
                        val validUuids = all.mapTo(HashSet(all.size)) { it.uuid }
                        val cachedCounts = synchronized(profileNodeCountCacheLock) {
                            profileNodeCountCache.keys.retainAll(validUuids)
                            buildMap<UUID, Int> {
                                for (profile in all) {
                                    val cached = profileNodeCountCache[profile.uuid]
                                    if (cached != null && cached.first == profile.updatedAt && cached.second > 0) {
                                        put(profile.uuid, cached.second)
                                    }
                                }
                            }
                        }
                        _state.update {
                            it.copy(
                                profiles = all,
                                activeProfile = active,
                                profileNodeCounts = cachedCounts,
                                switchingProfileId = null,
                            )
                        }
                        refreshActiveProfileIpv6Facts(active)
                    }.onFailure { e ->
                        if (e is CancellationException) throw e
                        Log.w("Refresh profiles failed: ${e.message}", e)
                    }
                    keepRunning = refreshProfilesGuard.consumePendingOrRelease()
                }
            } finally {
                if (keepRunning) refreshProfilesGuard.releaseOnCancel()
            }
        }
    }

    fun refreshProfileNodeCounts() {
        val importedProfiles = _state.value.profiles.filter { it.imported }
        if (importedProfiles.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val missingOrStale = synchronized(profileNodeCountCacheLock) {
                importedProfiles.filter { profile ->
                    val cached = profileNodeCountCache[profile.uuid]
                    cached == null || cached.first != profile.updatedAt
                }
            }
            if (missingOrStale.isEmpty()) return@launch

            val parsed = HashMap<UUID, Pair<Long, Int>>(missingOrStale.size)
            for (profile in missingOrStale) {
                runCatching {
                    val uri = filesClient.buildDocumentUri("${profile.uuid}/config.yaml")
                    val text = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    val c = if (!text.isNullOrBlank()) RuleParser.countYamlProxies(text) else 0
                    parsed[profile.uuid] = profile.updatedAt to c
                }
            }

            val updatedCounts = synchronized(profileNodeCountCacheLock) {
                profileNodeCountCache.putAll(parsed)
                buildMap<UUID, Int> {
                    for (profile in _state.value.profiles) {
                        val cached = profileNodeCountCache[profile.uuid]
                        if (cached != null && cached.second > 0) {
                            put(profile.uuid, cached.second)
                        }
                    }
                }
            }
            if (updatedCounts != _state.value.profileNodeCounts) {
                _state.update { it.copy(profileNodeCounts = updatedCounts) }
            }
        }
    }

    private data class ProxyGroupsSnapshot(
        val names: List<String>,
        val groups: Map<String, ProxyGroup>,
        val uniqueProxies: Int,
    )

    private fun ProxyGroup.normalized(): ProxyGroup =
        if (proxies is ArrayList<*>) this else copy(proxies = ArrayList(proxies))

    private fun hasActiveManualLatencyTest(state: ClashUiState = _state.value): Boolean =
        state.testingGroups.isNotEmpty() ||
            state.testingNodes.isNotEmpty() ||
            state.sweepProgress != null

    private suspend fun queryProxyGroupsSnapshot(): ProxyGroupsSnapshot {
        val excludeNotSelectable = uiStore.proxyExcludeNotSelectable
        val sort = uiStore.proxySort
        val names = withClash { queryProxyGroupNames(excludeNotSelectable) }
        val groupsMap = LinkedHashMap<String, ProxyGroup>(names.size)
        for (groupName in names) {
            currentCoroutineContext().ensureActive()
            groupsMap[groupName] = withClash { queryProxyGroup(groupName, sort) }.normalized()
        }
        val uniqueProxies = groupsMap.values
            .flatMap { it.proxies }
            .filter { isTestableLeafProxy(it) }
            .map { it.name }
            .toSet()
            .size
        return ProxyGroupsSnapshot(
            names = names,
            groups = groupsMap,
            uniqueProxies = uniqueProxies,
        )
    }

    fun refreshClashState(force: Boolean = false, preloadedOverride: ConfigurationOverride? = null) {
        if (force) {
            proxyGroupsGeneration.incrementAndGet()
        }
        if (!refreshClashStateGuard.tryAcquire(coalescePending = force)) return
        viewModelScope.launch {
            var keepRunning = true
            var overrideForIter = preloadedOverride
            try {
                while (keepRunning) {
                    currentCoroutineContext().ensureActive()
                    proxyGroupsGeneration.incrementAndGet()
                    runCatching {
                        val tunnel = withClash { queryTunnelState() }
                        val coreVer = withClash { queryCoreVersion() }.replace("_", "-")
                        val providers = withClash { queryProviders() }
                        val persistMode = overrideForIter?.mode
                            ?: withClash { queryOverride(Clash.OverrideSlot.Persist).mode }
                        overrideForIter = null
                        val runtimeStats = runCatching {
                            val raw = withClash { queryRuntimeStatsJson() }
                            json.decodeFromString(CoreRuntimeStats.serializer(), raw)
                        }.getOrDefault(CoreRuntimeStats())

                        proxyGroupsMutex.withLock {
                            val snapshot = queryProxyGroupsSnapshot()
                            proxyGroupsGeneration.incrementAndGet()
                            _state.update { s ->
                                val displayMode = if (s.isRunning) tunnel.mode else (persistMode ?: tunnel.mode)
                                val (nodeName, nodeDelay) = resolvePrimaryNode(
                                    names = snapshot.names,
                                    groups = snapshot.groups,
                                    mode = displayMode,
                                    delays = s.singleNodeDelays,
                                )
                                s.copy(
                                    outboundMode = displayMode,
                                    coreVersion = coreVer,
                                    providers = providers,
                                    proxyGroupNames = snapshot.names,
                                    proxyGroups = snapshot.groups,
                                    totalUniqueProxies = snapshot.uniqueProxies,
                                    primaryNodeName = nodeName,
                                    primaryNodeDelay = nodeDelay,
                                    runtimeStats = runtimeStats,
                                )
                            }
                        }
                    }.onFailure { e ->
                        if (e is CancellationException) throw e
                        Log.w("Refresh clash state failed: ${e.message}", e)
                    }
                    keepRunning = refreshClashStateGuard.consumePendingOrRelease()
                }
            } finally {
                if (keepRunning) refreshClashStateGuard.releaseOnCancel()
            }
        }
    }

    /**
     * Lightweight 10s follow-refresh for visible ProxiesScreen (mirrors iOS NodesModel.followHealthChecksWhileVisible).
     * Reads only cached historical delays from the core via queryProxyGroup (LastDelayForTestUrl);
     * never triggers healthCheck or active probes, never overwrites manual singleNodeDelays, and skips
     * while any manual latency test is in progress.
     */
    suspend fun followRefreshProxyDelays() {
        val initialState = _state.value
        if (!initialState.isRunning ||
            initialState.outboundMode == TunnelState.Mode.Direct ||
            hasActiveManualLatencyTest(initialState)
        ) {
            return
        }
        if (!proxyDelayRefreshInFlight.compareAndSet(false, true)) return
        try {
            if (!proxyGroupsMutex.tryLock()) return
            try {
                val genBefore = proxyGroupsGeneration.get()
                val stateBefore = _state.value
                if (!stateBefore.isRunning ||
                    stateBefore.outboundMode == TunnelState.Mode.Direct ||
                    hasActiveManualLatencyTest(stateBefore)
                ) {
                    return
                }

                val snapshot = queryProxyGroupsSnapshot()
                currentCoroutineContext().ensureActive()

                if (proxyGroupsGeneration.get() != genBefore) return

                _state.update { s ->
                    if (!s.isRunning ||
                        s.outboundMode == TunnelState.Mode.Direct ||
                        hasActiveManualLatencyTest(s) ||
                        proxyGroupsGeneration.get() != genBefore
                    ) {
                        return@update s
                    }
                    val (nodeName, nodeDelay) = resolvePrimaryNode(
                        names = snapshot.names,
                        groups = snapshot.groups,
                        mode = s.outboundMode,
                        delays = s.singleNodeDelays,
                    )
                    if (s.proxyGroupNames == snapshot.names &&
                        s.proxyGroups == snapshot.groups &&
                        s.totalUniqueProxies == snapshot.uniqueProxies &&
                        s.primaryNodeName == nodeName &&
                        s.primaryNodeDelay == nodeDelay
                    ) {
                        return@update s
                    }
                    s.copy(
                        proxyGroupNames = snapshot.names,
                        proxyGroups = snapshot.groups,
                        totalUniqueProxies = snapshot.uniqueProxies,
                        primaryNodeName = nodeName,
                        primaryNodeDelay = nodeDelay,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Follow refresh proxy delays failed: ${e.message}", e)
            } finally {
                proxyGroupsMutex.unlock()
            }
        } finally {
            proxyDelayRefreshInFlight.set(false)
        }
    }

    private fun resolvePrimaryNode(
        names: List<String>,
        groups: Map<String, ProxyGroup>,
        mode: TunnelState.Mode = _state.value.outboundMode,
        delays: Map<String, Int> = _state.value.singleNodeDelays,
    ): Pair<String?, Int?> {
        val preferred = if (mode == TunnelState.Mode.Global && "GLOBAL" in groups) {
            "GLOBAL"
        } else {
            uiStore.proxyLastGroup.takeIf { it in groups }
                ?: names.firstOrNull { groups[it]?.type == "Selector" }
                ?: names.firstOrNull()
        } ?: return null to null

        var currentGroup = groups[preferred] ?: return null to null
        var visited = 0
        var chosenName = currentGroup.now
        var chosenDelay: Int? = null

        while (visited < 6 && chosenName.isNotBlank()) {
            visited++
            val proxy = currentGroup.proxies.firstOrNull { it.name == chosenName }
            if (proxy == null) break
            chosenDelay = if (isNonTestableBuiltinName(proxy.name)) {
                null
            } else {
                delays[proxy.name]?.takeIf { it in 1..65534 }
                    ?: proxy.delay.takeIf { it in 1..65534 }
            }
            val nextGroup = groups[proxy.name]
            if (proxy.isGroup && nextGroup != null && nextGroup.now.isNotBlank()) {
                currentGroup = nextGroup
                chosenName = nextGroup.now
            } else {
                break
            }
        }

        val displayName = when (chosenName.trim().uppercase()) {
            "DIRECT" -> "直连"
            "REJECT" -> "拒绝"
            "REJECT-DROP" -> "静默拒绝"
            else -> chosenName.takeIf { it.isNotBlank() }
        }
        return displayName to chosenDelay
    }

    fun setRulesScreenVisible(visible: Boolean) {
        if (visible) {
            val count = rulesScreenRefCount.incrementAndGet()
            if (count == 1) {
                refreshRulesForActiveProfile(force = true)
            }
        } else {
            val remaining = rulesScreenRefCount.updateAndGet { cur -> (cur - 1).coerceAtLeast(0) }
            if (remaining == 0) {
                _state.update { s ->
                    if (s.rulesSummary.rules.isEmpty() && s.rulesSummary.targetBuckets.isEmpty()) s
                    else s.copy(rulesSummary = s.rulesSummary.withoutDetails())
                }
            }
        }
    }

    private suspend fun refreshRulesOnce() {
        val includeDetails = rulesScreenRefCount.get() > 0

        // 1. Prefer live rules from running mihomo core (thin bridge IPC)
        if (_state.value.isRunning) {
            val liveParsed = runCatching {
                val rawJson = withClash { queryRulesJson() }
                val dtos = json.decodeFromString(ListSerializer(CoreRuntimeRuleDto.serializer()), rawJson)
                val ruleProviders = _state.value.providers.count { it.type == Provider.Type.Rule }
                if (dtos.isNotEmpty()) {
                    RuleParser.fromCoreRules(
                        dtoList = dtos,
                        ruleProviderCount = ruleProviders,
                        schemeName = "原始配置",
                        includeDetails = includeDetails,
                    )
                } else null
            }.onFailure { e ->
                if (e is CancellationException) throw e
            }.getOrNull()
            if (liveParsed != null) {
                val finalSummary = if (rulesScreenRefCount.get() > 0) liveParsed else liveParsed.withoutDetails()
                _state.update { it.copy(rulesSummary = finalSummary) }
                return
            }
        }

        // 2. Fallback: parse active profile's YAML statically when VPN is off
        runCatching {
            val active = withProfile { queryActive() }
            if (active == null) {
                _state.update { it.copy(rulesSummary = RulesSummary()) }
                return@runCatching
            }
            val uri = filesClient.buildDocumentUri("${active.uuid}/config.yaml")
            val text = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!text.isNullOrBlank()) {
                val parsed = RuleParser.parseYaml(
                    yamlText = text,
                    schemeName = "原始配置",
                    includeDetails = includeDetails,
                )
                val finalSummary = if (rulesScreenRefCount.get() > 0) parsed else parsed.withoutDetails()
                _state.update { it.copy(rulesSummary = finalSummary) }
            } else {
                _state.update { it.copy(rulesSummary = RulesSummary(schemeName = "原始配置")) }
            }
        }.onFailure { e ->
            if (e is CancellationException) throw e
            Log.w("Parse rules YAML failed: ${e.message}")
        }
    }

    fun refreshRulesForActiveProfile(force: Boolean = false) {
        if (!refreshRulesGuard.tryAcquire(coalescePending = force)) return
        viewModelScope.launch(Dispatchers.IO) {
            var keepRunning = true
            try {
                while (keepRunning) {
                    currentCoroutineContext().ensureActive()
                    refreshRulesOnce()
                    keepRunning = refreshRulesGuard.consumePendingOrRelease()
                }
            } finally {
                if (keepRunning) refreshRulesGuard.releaseOnCancel()
            }
        }
    }

    fun refreshConnections() {
        if (!refreshConnectionsInFlight.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (!_state.value.isRunning) {
                    val closedHistory = markAllRequestsClosed()
                    _state.update { it.copy(connections = emptyList(), requestHistory = closedHistory) }
                    return@launch
                }
                runCatching {
                    val raw = withClash { queryConnectionsJson() }
                    val snap = json.decodeFromString(CoreConnectionsSnapshot.serializer(), raw)
                    val history = if (_state.value.requestsPaused) {
                        _state.value.requestHistory
                    } else {
                        mergeConnectionSnapshot(snap.connections)
                    }
                    _state.update {
                        it.copy(
                            connections = snap.connections,
                            requestHistory = history,
                        )
                    }
                }.onFailure {
                    Log.w("Refresh connections failed: ${it.message}")
                }
            } finally {
                refreshConnectionsInFlight.set(false)
            }
        }
    }

    fun setRequestsPaused(paused: Boolean) {
        _state.update { it.copy(requestsPaused = paused) }
        showFeedback(if (paused) "已暂停更新请求历史" else "已继续更新请求历史")
    }

    fun clearRequestHistory() {
        synchronized(requestHistoryLock) {
            requestHistoryMap.clear()
        }
        _state.update { it.copy(requestHistory = emptyList()) }
        showFeedback("已清空请求历史")
    }

    private fun mergeConnectionSnapshot(
        activeConnections: List<CoreConnectionItem>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<CoreRequestHistoryItem> = synchronized(requestHistoryLock) {
        val activeIds = HashSet<String>(activeConnections.size * 2)
        for (conn in activeConnections) {
            if (conn.id.isBlank()) continue
            activeIds.add(conn.id)
            val existing = requestHistoryMap[conn.id]
            val firstSeen = existing?.firstSeenMillis
                ?: conn.startMillis.takeIf { it > 0L }
                ?: nowMillis
            requestHistoryMap[conn.id] = CoreRequestHistoryItem(
                id = conn.id,
                connection = conn,
                firstSeenMillis = firstSeen,
                lastSeenMillis = nowMillis,
                closedAtMillis = null,
            )
        }

        val iterator = requestHistoryMap.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val item = entry.value
            if (item.closedAtMillis == null && entry.key !in activeIds) {
                entry.setValue(item.copy(closedAtMillis = nowMillis))
            }
        }

        val sorted = requestHistoryMap.values.sortedByDescending { item ->
            item.connection.startMillis.takeIf { it > 0L } ?: item.firstSeenMillis
        }
        val maxEntries = 300
        if (sorted.size > maxEntries) {
            val kept = sorted.take(maxEntries)
            requestHistoryMap.clear()
            kept.forEach { requestHistoryMap[it.id] = it }
            kept
        } else {
            sorted
        }
    }

    private fun markAllRequestsClosed(
        nowMillis: Long = System.currentTimeMillis(),
    ): List<CoreRequestHistoryItem> = synchronized(requestHistoryLock) {
        if (requestHistoryMap.isEmpty()) return@synchronized emptyList()
        val iterator = requestHistoryMap.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val item = entry.value
            if (item.closedAtMillis == null) {
                entry.setValue(item.copy(closedAtMillis = nowMillis))
            }
        }
        requestHistoryMap.values.sortedByDescending { item ->
            item.connection.startMillis.takeIf { it > 0L } ?: item.firstSeenMillis
        }
    }

    fun closeConnection(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                withClash { closeConnection(id) }
                refreshConnections()
            }
        }
    }

    fun closeAllConnections() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                withClash { closeAllConnections() }
                refreshConnections()
                showFeedback("已关闭全部活动连接")
            }
        }
    }

    fun refreshRuntimeStats(force: Boolean = false) {
        if (!refreshRuntimeStatsGuard.tryAcquire(coalescePending = force)) return
        viewModelScope.launch(Dispatchers.IO) {
            var keepRunning = true
            try {
                while (keepRunning) {
                    currentCoroutineContext().ensureActive()
                    runCatching {
                        val raw = withClash { queryRuntimeStatsJson() }
                        val stats = json.decodeFromString(CoreRuntimeStats.serializer(), raw)
                        _state.update { it.copy(runtimeStats = stats) }
                    }.onFailure { e ->
                        if (e is CancellationException) throw e
                    }
                    keepRunning = refreshRuntimeStatsGuard.consumePendingOrRelease()
                }
            } finally {
                if (keepRunning) refreshRuntimeStatsGuard.releaseOnCancel()
            }
        }
    }

    fun queryDns(host: String, recordType: String) {
        val clean = host.trim()
        if (clean.isBlank()) {
            showFeedback("请输入要查询的域名", isError = true)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isQueryingDns = true) }
            runCatching {
                val raw = withClash { queryDnsJson(clean, recordType) }
                val result = json.decodeFromString(CoreDnsQueryResult.serializer(), raw)
                _state.update { it.copy(dnsQueryResult = result, isQueryingDns = false) }
            }.onFailure { e ->
                _state.update {
                    it.copy(
                        dnsQueryResult = CoreDnsQueryResult(
                            host = clean,
                            recordType = recordType,
                            error = e.message ?: "查询失败",
                        ),
                        isQueryingDns = false,
                    )
                }
            }
        }
    }

    fun flushDnsCache() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                withClash { flushDnsCache() }
                showFeedback("已清空 DNS 缓存与 Fake-IP 映射")
            }.onFailure {
                showFeedback("清空缓存失败：${it.message}", isError = true)
            }
        }
    }

    fun startLogSubscription() {
        val (generation, channel) = synchronized(logSubscriptionStateLock) {
            if (!isInForeground || !_state.value.logRecordingEnabled || !_state.value.isRunning || isLogSubscribed) {
                return
            }
            val nextGen = logSubscriptionGeneration.incrementAndGet()
            isLogSubscribed = true

            val newChannel = Channel<LogMessage>(
                capacity = LOG_CHANNEL_CAPACITY,
                onBufferOverflow = BufferOverflow.DROP_OLDEST,
            )
            logChannel?.close()
            logChannel = newChannel
            logFlushJob?.cancel()
            logFlushJob = viewModelScope.launch(Dispatchers.IO) {
                val batch = ArrayList<LogMessage>(LOG_FLUSH_BATCH_SIZE)
                try {
                    while (isActive) {
                        val first = newChannel.receiveCatching().getOrNull() ?: break
                        batch.add(first)
                        val deadline = SystemClock.elapsedRealtime() + LOG_FLUSH_INTERVAL_MS
                        while (batch.size < LOG_FLUSH_BATCH_SIZE) {
                            val immediate = newChannel.tryReceive().getOrNull()
                            if (immediate != null) {
                                batch.add(immediate)
                                continue
                            }
                            val remaining = deadline - SystemClock.elapsedRealtime()
                            if (remaining <= 0L) break
                            val next = withTimeoutOrNull(remaining) {
                                newChannel.receiveCatching().getOrNull()
                            }
                            if (next != null) {
                                batch.add(next)
                            } else {
                                break
                            }
                        }
                        flushLogBatch(batch)
                        batch.clear()
                    }
                } finally {
                    // Drain any remaining buffered entries on graceful stop / background
                    while (true) {
                        val next = newChannel.tryReceive().getOrNull() ?: break
                        batch.add(next)
                        if (batch.size >= LOG_FLUSH_BATCH_SIZE) {
                            flushLogBatch(batch)
                            batch.clear()
                        }
                    }
                    if (batch.isNotEmpty()) {
                        flushLogBatch(batch)
                        batch.clear()
                    }
                }
            }
            nextGen to newChannel
        }

        viewModelScope.launch(Dispatchers.IO) {
            logObserverMutex.withLock {
                if (logSubscriptionGeneration.get() != generation) {
                    channel.close()
                    return@withLock
                }
                runCatching {
                    withClash {
                        if (logSubscriptionGeneration.get() != generation) return@withClash
                        setLogObserver(object : ILogObserver {
                            override fun newItem(log: LogMessage) {
                                if (logSubscriptionGeneration.get() != generation || !_state.value.logRecordingEnabled) return
                                channel.trySend(log)
                            }
                        })
                    }
                }.onFailure {
                    channel.close()
                    synchronized(logSubscriptionStateLock) {
                        if (logChannel === channel) {
                            logChannel = null
                            isLogSubscribed = false
                        }
                    }
                }
            }
        }
    }

    fun stopLogSubscription() {
        val generation = synchronized(logSubscriptionStateLock) {
            val wasSubscribed = isLogSubscribed
            val activeChannel = logChannel
            if (!wasSubscribed && activeChannel == null) return
            val nextGen = logSubscriptionGeneration.incrementAndGet()
            isLogSubscribed = false
            logChannel = null
            activeChannel?.close()
            nextGen
        }

        viewModelScope.launch(Dispatchers.IO) {
            logObserverMutex.withLock {
                if (logSubscriptionGeneration.get() != generation) return@withLock
                runCatching {
                    withTimeoutOrNull(1_500L) {
                        withClash {
                            if (logSubscriptionGeneration.get() != generation) return@withClash
                            setLogObserver(null)
                        }
                    }
                }
            }
        }
    }

    fun clearLiveLogs() {
        _liveLogs.value = emptyList()
        persistedLogsLoaded.set(true)
        viewModelScope.launch(Dispatchers.IO) {
            synchronized(logFileLock) {
                File(app.cacheDir, "logs").deleteRecursively()
                _liveLogs.value = emptyList()
                persistedLogsLoaded.set(true)
            }
            app.sendLogsCleared()
            refreshStorageAndGeo()
        }
        showFeedback("已清空日志")
    }

    fun ensurePersistedLogsLoaded() {
        if (!_state.value.logRecordingEnabled) return
        if (persistedLogsLoaded.get()) return
        pruneAndLoadPersistedLogs(forceReload = false)
    }

    private fun pruneExpiredLogsOnly() {
        viewModelScope.launch(Dispatchers.IO) {
            synchronized(logFileLock) {
                val dir = File(app.cacheDir, "logs")
                if (dir.exists()) {
                    pruneExpiredLogFilesLocked(dir)
                }
            }
        }
    }

    private fun pruneAndLoadPersistedLogs(forceReload: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            loadPersistedLogsBlocking(forceReload = forceReload)
        }
    }

    private fun loadPersistedLogsBlocking(forceReload: Boolean) {
        synchronized(logFileLock) {
            val shouldLoad = _state.value.logRecordingEnabled
            if (!forceReload && shouldLoad && persistedLogsLoaded.get()) {
                return
            }
            val dir = File(app.cacheDir, "logs")
            if (!dir.exists()) {
                if (shouldLoad) {
                    persistedLogsLoaded.set(true)
                    if (forceReload) {
                        _liveLogs.value = emptyList()
                    }
                }
                return
            }
            val keptFiles = pruneExpiredLogFilesLocked(dir)
            if (!shouldLoad) {
                return
            }
            val messages = loadNewestPersistedLogsLocked(keptFiles, MAX_IN_MEMORY_LOGS)
            val loaded = messages.map { LogEntry(id = logSequence.incrementAndGet(), message = it) }
            persistedLogsLoaded.set(true)
            if (forceReload) {
                _liveLogs.value = loaded
            } else if (loaded.isNotEmpty()) {
                _liveLogs.update { current ->
                    mergePersistedAndLiveLogs(persisted = loaded, live = current)
                }
            }
        }
    }

    private data class LogDedupKey(
        val timeMillis: Long,
        val level: LogMessage.Level,
        val normalizedMessage: String,
    )

    private fun LogMessage.toDedupKey(): LogDedupKey = LogDedupKey(
        timeMillis = time.time,
        level = level,
        normalizedMessage = message.replace('\n', ' ').replace('\r', ' '),
    )

    private fun mergePersistedAndLiveLogs(
        persisted: List<LogEntry>,
        live: List<LogEntry>,
        maxCount: Int = MAX_IN_MEMORY_LOGS,
    ): List<LogEntry> {
        if (maxCount <= 0) return emptyList()
        if (live.isEmpty()) {
            return if (persisted.size > maxCount) persisted.takeLast(maxCount) else persisted
        }
        if (persisted.isEmpty()) {
            return if (live.size > maxCount) live.takeLast(maxCount) else live
        }

        val liveKeyCounts = HashMap<LogDedupKey, Int>(live.size * 2)
        for (entry in live) {
            val key = entry.message.toDedupKey()
            liveKeyCounts[key] = (liveKeyCounts[key] ?: 0) + 1
        }

        val keptPersistedReversed = ArrayList<LogEntry>(persisted.size)
        for (i in persisted.lastIndex downTo 0) {
            val entry = persisted[i]
            val key = entry.message.toDedupKey()
            val remaining = liveKeyCounts[key] ?: 0
            if (remaining > 0) {
                if (remaining == 1) {
                    liveKeyCounts.remove(key)
                } else {
                    liveKeyCounts[key] = remaining - 1
                }
            } else {
                keptPersistedReversed.add(entry)
            }
        }
        keptPersistedReversed.reverse()

        val total = keptPersistedReversed.size + live.size
        return if (total <= maxCount) {
            ArrayList<LogEntry>(total).apply {
                addAll(keptPersistedReversed)
                addAll(live)
            }
        } else {
            val dropCount = total - maxCount
            if (dropCount >= keptPersistedReversed.size) {
                live.takeLast(maxCount)
            } else {
                ArrayList<LogEntry>(maxCount).apply {
                    addAll(keptPersistedReversed.subList(dropCount, keptPersistedReversed.size))
                    addAll(live)
                }
            }
        }
    }

    private fun pruneExpiredLogFilesLocked(dir: File): List<File> {
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cutoffMillis = System.currentTimeMillis() - prefs.logRetention.days.toLong() * 86_400_000L
        val files = dir.listFiles { f -> f.isFile && f.name.startsWith("core-") && f.name.endsWith(".log") }
            ?.sortedBy { it.name }
            .orEmpty()
        val keptFiles = mutableListOf<File>()
        for (file in files) {
            val datePart = file.name.removePrefix("core-").removeSuffix(".log")
            val parsed = runCatching { dayFmt.parse(datePart)?.time }.getOrNull()
            if (parsed != null && parsed + 86_400_000L < cutoffMillis) {
                runCatching { file.delete() }
            } else {
                keptFiles.add(file)
            }
        }
        return keptFiles
    }

    private fun loadNewestPersistedLogsLocked(keptFiles: List<File>, limit: Int): List<LogMessage> {
        if (keptFiles.isEmpty() || limit <= 0) return emptyList()
        val reversedCollected = ArrayList<LogMessage>(limit)
        for (file in keptFiles.asReversed()) {
            val remaining = limit - reversedCollected.size
            if (remaining <= 0) break
            readTailLogEntriesReverse(file, remaining, reversedCollected)
        }
        reversedCollected.reverse()
        return reversedCollected
    }

    /**
     * Reads a UTF-8 log file backwards from EOF in fixed chunks, stopping as soon as [limit]
     * valid entries are collected (appended newest-first into [dest]).
     */
    private fun readTailLogEntriesReverse(
        file: File,
        limit: Int,
        dest: MutableList<LogMessage>,
    ) {
        if (!file.exists() || file.length() <= 0L || limit <= 0) return
        val startSize = dest.size
        runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val chunkSize = 8192
                val buf = ByteArray(chunkSize)
                val lineBuf = ByteArrayOutputStream(256)
                var pos = raf.length()

                fun emitReversedLine(): Boolean {
                    if (lineBuf.size() == 0) return false
                    val raw = lineBuf.toByteArray()
                    lineBuf.reset()
                    var lo = 0
                    var hi = raw.lastIndex
                    while (lo < hi) {
                        val tmp = raw[lo]
                        raw[lo] = raw[hi]
                        raw[hi] = tmp
                        lo++
                        hi--
                    }
                    val line = String(raw, Charsets.UTF_8)
                    val parsed = parsePersistedLogLine(line)
                    if (parsed != null) {
                        dest.add(parsed)
                        if (dest.size - startSize >= limit) return true
                    }
                    return false
                }

                while (pos > 0L && dest.size - startSize < limit) {
                    val readLen = minOf(chunkSize.toLong(), pos).toInt()
                    pos -= readLen
                    raf.seek(pos)
                    raf.readFully(buf, 0, readLen)
                    for (i in readLen - 1 downTo 0) {
                        val b = buf[i]
                        if (b == '\n'.code.toByte()) {
                            if (emitReversedLine()) return@use
                        } else if (b != '\r'.code.toByte()) {
                            lineBuf.write(b.toInt())
                        }
                    }
                }
                if (dest.size - startSize < limit) {
                    emitReversedLine()
                }
            }
        }
    }

    private fun parsePersistedLogLine(line: String): LogMessage? {
        val firstTab = line.indexOf('\t')
        val secondTab = if (firstTab > 0) line.indexOf('\t', firstTab + 1) else -1
        if (firstTab <= 0 || secondTab <= firstTab) return null
        val ts = line.substring(0, firstTab).toLongOrNull() ?: return null
        val levelName = line.substring(firstTab + 1, secondTab)
        val level = runCatching { LogMessage.Level.valueOf(levelName) }
            .getOrDefault(LogMessage.Level.Info)
        val msg = line.substring(secondTab + 1)
        return LogMessage(level = level, message = msg, time = Date(ts))
    }

    private fun flushLogBatch(batch: List<LogMessage>) {
        if (batch.isEmpty()) return
        // Disk persistence is handled continuously in :background by LogRecordModule so
        // backgrounding the UI or turning off the screen never stops log collection.
        val entries = batch.map { LogEntry(id = logSequence.incrementAndGet(), message = it) }
        _liveLogs.update { current ->
            val total = current.size + entries.size
            if (total > MAX_IN_MEMORY_LOGS) {
                val dropCount = total - MAX_IN_MEMORY_LOGS
                if (dropCount >= current.size) {
                    entries.takeLast(MAX_IN_MEMORY_LOGS)
                } else {
                    ArrayList<LogEntry>(MAX_IN_MEMORY_LOGS).apply {
                        addAll(current.subList(dropCount, current.size))
                        addAll(entries)
                    }
                }
            } else {
                ArrayList<LogEntry>(total).apply {
                    addAll(current)
                    addAll(entries)
                }
            }
        }
    }

    /**
     * Queries public egress IP through the active VPN tunnel when connected.
     * Uses a monotonic generation token so stale HTTP responses from prior nodes/sessions
     * can never overwrite newer state or a disconnected state.
     */
    fun checkEgressIp() {
        val gen = egressGeneration.incrementAndGet()
        if (!_state.value.isRunning) {
            egressJob?.cancel()
            _state.update { it.copy(egressIp = EgressIpState()) }
            return
        }
        egressJob?.cancel()
        egressJob = viewModelScope.launch(Dispatchers.IO) {
            _state.update { s ->
                if (egressGeneration.get() != gen || !s.isRunning) s
                else s.copy(egressIp = s.egressIp.copy(isChecking = true, error = null))
            }
            val result = fetchEgressIpInfo(gen)
            if (!isActive || egressGeneration.get() != gen) return@launch
            _state.update { s ->
                if (egressGeneration.get() != gen || !s.isRunning) s
                else s.copy(egressIp = result)
            }
        }
    }

    private fun fetchEgressIpInfo(expectedGen: Long): EgressIpState {
        // IPv4-only public endpoints over the active tunnel (same path for Direct/Rule/Global)
        val endpoints = listOf(
            "https://api4.ip.sb/geoip" to true,
            "https://api.ipify.org?format=json" to true,
            "https://ipv4.icanhazip.com" to false,
        )
        for ((endpoint, isJson) in endpoints) {
            if (egressGeneration.get() != expectedGen || !_state.value.isRunning) {
                return EgressIpState()
            }
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("User-Agent", "ClashLight/${BuildConfig.VERSION_NAME}")
                    setRequestProperty("Accept", if (isJson) "application/json" else "text/plain")
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    if (isJson) {
                        val obj = json.parseToJsonElement(body).jsonObject
                        val ip = obj["ip"]?.jsonPrimitive?.content?.trim()
                        if (ip != null && isValidIpv4(ip)) {
                            val country = obj["country"]?.jsonPrimitive?.content
                                ?: obj["country_code"]?.jsonPrimitive?.content
                            val isp = obj["organization"]?.jsonPrimitive?.content
                                ?: obj["isp"]?.jsonPrimitive?.content
                                ?: obj["connection"]?.jsonObject?.get("isp")?.jsonPrimitive?.content
                            return EgressIpState(
                                address = ip,
                                country = country?.takeIf { it.isNotBlank() },
                                isp = isp?.takeIf { it.isNotBlank() },
                                isChecking = false,
                            )
                        }
                    } else {
                        val ip = body.trim()
                        if (isValidIpv4(ip)) {
                            return EgressIpState(
                                address = ip,
                                isChecking = false,
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Try next IPv4 endpoint
            } finally {
                conn?.disconnect()
            }
        }
        return EgressIpState(
            address = null,
            isChecking = false,
            error = "无法查询出口 IP",
        )
    }

    private fun isValidIpv4(raw: String): Boolean {
        val candidate = raw.trim()
        if (candidate.isEmpty() || candidate.contains(':')) return false
        val parts = candidate.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            if (part.isEmpty() || part.length > 3) return false
            if (!part.all { it in '0'..'9' }) return false
            if (part.length > 1 && part[0] == '0') return false
            val value = part.toIntOrNull() ?: return false
            value in 0..255
        }
    }

    fun refreshLanIp(withFeedback: Boolean = false) {
        if (withFeedback && _lanRefreshing.value) return
        viewModelScope.launch {
            val startElapsed = SystemClock.elapsedRealtime()
            if (withFeedback) {
                _lanRefreshing.value = true
            }
            try {
                val addresses = withContext(Dispatchers.IO) { enumerateLocalIpv4() }
                val primary = addresses.firstOrNull { it.first.startsWith("Wi-Fi") } ?: addresses.firstOrNull()
                _state.update {
                    it.copy(
                        lanIp = primary?.second,
                        lanInterfaceLabel = primary?.first,
                        lanShare = it.lanShare.copy(localAddresses = addresses),
                    )
                }
                if (withFeedback) {
                    val remaining = 520L - (SystemClock.elapsedRealtime() - startElapsed)
                    if (remaining > 0L) {
                        delay(remaining)
                    }
                }
            } finally {
                if (withFeedback) {
                    _lanRefreshing.value = false
                }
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
                        ?: statusClient.runningStatus()?.startTimeMillis?.also { t ->
                            if (t > 0L) _state.update { it.copy(startTimeMillis = t) }
                        }
                        ?: 0L
                    val elapsed = if (startedAt > 0L) {
                        TrafficFormat.formatDuration(System.currentTimeMillis() - startedAt)
                    } else {
                        "00:00:00"
                    }

                    _trafficState.update { t ->
                        t.copy(
                            elapsedText = elapsed,
                            uploadSpeedBytes = upNow,
                            downloadSpeedBytes = downNow,
                            uploadTotalBytes = upTotal,
                            downloadTotalBytes = downTotal,
                            uploadHistory = (t.uploadHistory.drop(1) + upNow),
                            downloadHistory = (t.downloadHistory.drop(1) + downNow),
                            version = t.version + 1,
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

    private data class OutboundModeWriteResult(
        val saved: Boolean,
        val persist: ConfigurationOverride,
        val mode: TunnelState.Mode,
        val stillCorrupted: Boolean,
    )

    fun setOutboundMode(mode: TunnelState.Mode) {
        val currentState = _state.value
        if (currentState.outboundMode == mode && currentState.persistOverride.mode == mode) {
            return
        }
        val previousMode = currentState.outboundMode
        val running = currentState.isRunning
        val wasCorrupted = currentState.persistOverrideCorrupted
        _state.update { it.copy(outboundMode = mode) }
        viewModelScope.launch {
            runCatching {
                val result = withClash {
                    val persist = queryOverride(Clash.OverrideSlot.Persist)
                    persist.mode = mode
                    val persistSaved = patchOverride(Clash.OverrideSlot.Persist, persist)
                    val stillCorrupted = isPersistOverrideCorrupted()
                    if (!persistSaved || stillCorrupted) {
                        // Do not write Session override when Persist failed to avoid runtime/persist divergence.
                        val fallbackPersist = queryOverride(Clash.OverrideSlot.Persist)
                        val fallbackMode = if (running) {
                            runCatching { queryTunnelState().mode }.getOrNull() ?: previousMode
                        } else {
                            fallbackPersist.mode ?: previousMode
                        }
                        OutboundModeWriteResult(
                            saved = false,
                            persist = fallbackPersist,
                            mode = fallbackMode,
                            stillCorrupted = stillCorrupted,
                        )
                    } else {
                        if (running) {
                            val currentRunningMode = runCatching { queryTunnelState().mode }.getOrNull()
                            if (currentRunningMode != mode) {
                                val session = queryOverride(Clash.OverrideSlot.Session)
                                session.mode = mode
                                patchOverride(Clash.OverrideSlot.Session, session)

                                if (prefs.closeConnectionsOnSwitch) {
                                    closeAllConnections()
                                }
                            }
                        }
                        OutboundModeWriteResult(
                            saved = true,
                            persist = persist,
                            mode = mode,
                            stillCorrupted = false,
                        )
                    }
                }
                if (!result.saved || result.stillCorrupted) {
                    _state.update { it.copy(outboundMode = result.mode, persistOverride = result.persist) }
                    updatePersistOverrideCorruption(result.stillCorrupted)
                    val errorMsg = if (result.stillCorrupted) {
                        "切换出站模式失败：原覆写文件损坏且未能备份或写入，新模式未保存，请重试或检查存储空间"
                    } else {
                        "切换出站模式失败：覆写文件写入未生效，新模式未保存，请重试或检查存储空间"
                    }
                    showFeedback(errorMsg, isError = true)
                    return@runCatching
                }
                _state.update { it.copy(outboundMode = result.mode, persistOverride = result.persist) }
                updatePersistOverrideCorruption(false)
                if (wasCorrupted) {
                    showFeedback("原损坏的覆写文件已自动备份，出站模式已更新")
                }
            }.onFailure {
                if (it is CancellationException) throw it
                _state.update { state ->
                    if (state.outboundMode == mode) state.copy(outboundMode = previousMode) else state
                }
                showFeedback("切换出站模式失败：${it.message}", isError = true)
            }
        }
    }

    fun selectProfile(profile: Profile) {
        if (!profile.imported) {
            showFeedback("该配置尚未保存提交，请先在配置中心保存", isError = true)
            return
        }
        _state.update { it.copy(switchingProfileId = profile.uuid, singleNodeDelays = emptyMap()) }
        viewModelScope.launch {
            runCatching {
                withProfile { setActive(profile) }
                refreshProfiles(force = true)
                refreshRulesForActiveProfile(force = true)
                if (_state.value.isRunning) {
                    delay(350)
                    refreshClashState(force = true)
                    checkEgressIp()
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
        proxyGroupsGeneration.incrementAndGet()
        viewModelScope.launch {
            runCatching {
                val ok = withClash { patchSelector(groupName, proxyName) }
                if (ok) {
                    proxyGroupsGeneration.incrementAndGet()
                    if (prefs.closeConnectionsOnSwitch && _state.value.isRunning) {
                        runCatching { withClash { closeAllConnections() } }
                    }
                    val updated = withClash { queryProxyGroup(groupName, uiStore.proxySort) }.normalized()
                    _state.update { s ->
                        val nextGroups = s.proxyGroups.toMutableMap().apply { put(groupName, updated) }
                        val (nodeName, nodeDelay) = resolvePrimaryNode(
                            names = s.proxyGroupNames,
                            groups = nextGroups,
                            mode = s.outboundMode,
                            delays = s.singleNodeDelays,
                        )
                        s.copy(
                            proxyGroups = nextGroups,
                            primaryNodeName = nodeName,
                            primaryNodeDelay = nodeDelay,
                        )
                    }
                    checkEgressIp()
                } else {
                    showFeedback("该分组不支持手动切换节点", isError = false)
                }
            }.onFailure {
                showFeedback("切换节点失败：${it.message}", isError = true)
            }
        }
    }

    fun testGroupDelay(groupName: String) {
        if (!_state.value.isRunning) {
            showFeedback("请先连接再测速")
            return
        }
        if (groupName in _state.value.testingGroups) return
        val group = _state.value.proxyGroups[groupName]
        val testableLeaves = group?.proxies
            ?.filter { isTestableLeafProxy(it) }
            ?.map { it.name }
            ?.distinct()
            .orEmpty()
        val isAutoGroup = group != null && !group.type.equals("Selector", ignoreCase = true)

        _state.update {
            it.copy(
                testingGroups = it.testingGroups + groupName,
                testingNodes = it.testingNodes + testableLeaves,
            )
        }
        viewModelScope.launch {
            try {
                val url = prefs.delayTestUrl
                if (testableLeaves.isNotEmpty()) {
                    val sem = Semaphore(6)
                    val results = coroutineScope {
                        testableLeaves.map { proxyName ->
                            async(Dispatchers.IO) {
                                sem.withPermit {
                                    val ms = runCatching {
                                        withClash { urlTestProxy(proxyName, url, 5000) }
                                    }.getOrDefault(0)
                                    proxyName to (if (ms > 0) ms else -1)
                                }
                            }
                        }.awaitAll()
                    }
                    _state.update { s ->
                        val nextDelays = s.singleNodeDelays.toMutableMap().apply {
                            results.forEach { (name, delayMs) -> put(name, delayMs) }
                        }
                        s.copy(singleNodeDelays = nextDelays)
                    }
                }
                if (isAutoGroup || testableLeaves.isEmpty()) {
                    withClash { healthCheck(groupName) }
                }
                val updated = withClash { queryProxyGroup(groupName, uiStore.proxySort) }.normalized()
                proxyGroupsGeneration.incrementAndGet()
                _state.update { s ->
                    val nextGroups = s.proxyGroups.toMutableMap().apply { put(groupName, updated) }
                    val (nodeName, nodeDelay) = resolvePrimaryNode(
                        names = s.proxyGroupNames,
                        groups = nextGroups,
                        mode = s.outboundMode,
                        delays = s.singleNodeDelays,
                    )
                    s.copy(
                        proxyGroups = nextGroups,
                        primaryNodeName = nodeName,
                        primaryNodeDelay = nodeDelay,
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showFeedback("测速失败：${e.message}", isError = true)
            } finally {
                _state.update {
                    it.copy(
                        testingGroups = it.testingGroups - groupName,
                        testingNodes = it.testingNodes - testableLeaves.toSet(),
                    )
                }
            }
        }
    }

    /** Single-node real latency test matching iOS tapping a node's trailing latency control. */
    fun testSingleProxy(groupName: String, proxyName: String) {
        if (isNonTestableBuiltinName(proxyName)) return
        if (!_state.value.isRunning) {
            showFeedback("请先连接再测速")
            return
        }
        if (proxyName in _state.value.testingNodes) return
        _state.update { it.copy(testingNodes = it.testingNodes + proxyName) }
        viewModelScope.launch {
            try {
                val url = prefs.delayTestUrl
                val ms = withClash { urlTestProxy(proxyName, url, 5000) }
                _state.update { s ->
                    val nextMap = s.singleNodeDelays.toMutableMap().apply {
                        // 0 or <=0 stored as -1 to distinguish tested-timeout (red dot) from untested
                        put(proxyName, if (ms > 0) ms else -1)
                    }
                    s.copy(singleNodeDelays = nextMap)
                }
                // Also re-query group to keep kernel cache synchronized
                val updated = runCatching {
                    withClash { queryProxyGroup(groupName, uiStore.proxySort) }.normalized()
                }.getOrNull()
                if (updated != null) {
                    proxyGroupsGeneration.incrementAndGet()
                    _state.update { s ->
                        val nextGroups = s.proxyGroups.toMutableMap().apply { put(groupName, updated) }
                        val (nodeName, nodeDelay) = resolvePrimaryNode(
                            names = s.proxyGroupNames,
                            groups = nextGroups,
                            mode = s.outboundMode,
                            delays = s.singleNodeDelays,
                        )
                        s.copy(
                            proxyGroups = nextGroups,
                            primaryNodeName = nodeName,
                            primaryNodeDelay = nodeDelay,
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update { s ->
                    s.copy(singleNodeDelays = s.singleNodeDelays + (proxyName to -1))
                }
            } finally {
                _state.update { it.copy(testingNodes = it.testingNodes - proxyName) }
            }
        }
    }

    /**
     * Toolbar Test-All sweep with per-node deduplicated progress and immediate cancellation.
     * Matches iOS LatencyProbeScheduler / ClashProxiesSnapshot.inspects:
     * - Denominator = unique testable leaf proxy nodes across all visible groups
     * - Excludes sub-groups (isGroup == true) and built-in non-testable exits (DIRECT/REJECT/REJECT-DROP/PASS/PASS-RULE/COMPATIBLE)
     * - Tests per-node via urlTestProxy with Semaphore(6) concurrency and streams results into singleNodeDelays + testingNodes.
     */
    fun sweepAllProxies() {
        if (!_state.value.isRunning) {
            showFeedback("请先连接再测速")
            return
        }
        if (sweepJob?.isActive == true) {
            cancelSweep()
            return
        }
        val currentState = _state.value
        val nodesToTest = collectUniqueTestableNodes(currentState.proxyGroupNames, currentState.proxyGroups)
        if (nodesToTest.isEmpty()) return

        sweepJob = viewModelScope.launch {
            val total = nodesToTest.size
            val completed = AtomicInteger(0)
            val url = prefs.delayTestUrl
            val nodeSet = nodesToTest.toSet()
            val pendingLock = Any()
            val pendingDelays = HashMap<String, Int>()

            fun flushPendingBatch() {
                val snapshot: Map<String, Int> = synchronized(pendingLock) {
                    if (pendingDelays.isEmpty()) return
                    HashMap(pendingDelays).also { pendingDelays.clear() }
                }
                val done = completed.get()
                _state.update { s ->
                    val nextDelays = s.singleNodeDelays.toMutableMap().apply {
                        putAll(snapshot)
                    }
                    val (nodeName, nodeDelay) = resolvePrimaryNode(
                        names = s.proxyGroupNames,
                        groups = s.proxyGroups,
                        mode = s.outboundMode,
                        delays = nextDelays,
                    )
                    s.copy(
                        singleNodeDelays = nextDelays,
                        testingNodes = s.testingNodes - snapshot.keys,
                        sweepProgress = done to total,
                        primaryNodeName = nodeName,
                        primaryNodeDelay = nodeDelay,
                    )
                }
            }

            _state.update {
                it.copy(
                    sweepProgress = 0 to total,
                    testingNodes = it.testingNodes + nodeSet,
                )
            }
            try {
                val sem = Semaphore(6)
                coroutineScope {
                    val flusher = launch {
                        while (isActive) {
                            delay(150L)
                            flushPendingBatch()
                        }
                    }
                    try {
                        nodesToTest.map { proxyName ->
                            async(Dispatchers.IO) {
                                sem.withPermit {
                                    if (!isActive) return@withPermit
                                    val ms = runCatching {
                                        withClash { urlTestProxy(proxyName, url, 5000) }
                                    }.getOrDefault(0)
                                    if (!isActive) return@withPermit
                                    completed.incrementAndGet()
                                    val delayValue = if (ms > 0) ms else -1
                                    synchronized(pendingLock) {
                                        pendingDelays[proxyName] = delayValue
                                    }
                                }
                            }
                        }.awaitAll()
                    } finally {
                        flusher.cancel()
                        flushPendingBatch()
                    }
                }
            } finally {
                flushPendingBatch()
                _state.update {
                    it.copy(
                        sweepProgress = null,
                        testingNodes = it.testingNodes - nodeSet,
                    )
                }
            }
        }
    }

    fun cancelSweep() {
        sweepJob?.cancel()
        sweepJob = null
        _state.update { it.copy(sweepProgress = null, testingNodes = emptySet(), testingGroups = emptySet()) }
    }

    private fun collectUniqueTestableNodes(
        visibleGroupNames: List<String>,
        groups: Map<String, ProxyGroup>,
    ): List<String> {
        val ordered = LinkedHashSet<String>()
        // Prioritize currently active leaf nodes across visible groups (matching LatencyProbeScheduler.orderedNames)
        for (groupName in visibleGroupNames) {
            val group = groups[groupName] ?: continue
            val active = group.proxies.firstOrNull { it.name == group.now }
            if (active != null && isTestableLeafProxy(active)) {
                ordered.add(active.name)
            }
        }
        // Then collect all remaining unique leaf proxy nodes across visible groups
        for (groupName in visibleGroupNames) {
            val group = groups[groupName] ?: continue
            for (proxy in group.proxies) {
                if (isTestableLeafProxy(proxy)) {
                    ordered.add(proxy.name)
                }
            }
        }
        return ordered.toList()
    }

    fun setProxySort(sort: ProxySort) {
        uiStore.proxySort = sort
        _state.update { it.copy(proxySort = sort) }
        refreshClashState(force = true)
    }

    fun setProxyRowDensity(density: ProxyRowDensity) {
        prefs.proxyRowDensity = density
        _state.update { it.copy(proxyRowDensity = density) }
    }

    fun setProxyExcludeNotSelectable(exclude: Boolean) {
        uiStore.proxyExcludeNotSelectable = exclude
        _state.update { it.copy(proxyExcludeNotSelectable = exclude) }
        refreshClashState(force = true)
    }

    fun importUrlProfile(
        name: String,
        url: String,
        intervalMinutes: Long,
        onComplete: (Boolean) -> Unit,
    ) {
        val cleanUrl = url.trim()
        val userProvidedName = name.trim().isNotEmpty()
        val inferredName = runCatching {
            Uri.parse(cleanUrl).host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: "新订阅配置"
        val cleanName = name.trim().ifBlank { inferredName }
        if (cleanUrl.isBlank()) {
            showFeedback("请输入有效的订阅链接", isError = true)
            onComplete(false)
            return
        }
        val intervalMs = if (intervalMinutes > 0L) intervalMinutes.coerceAtLeast(15L) * 60_000L else 0L

        viewModelScope.launch {
            _state.update { it.copy(profileCommitStatus = "正在下载配置…") }
            var createdUuid: UUID? = null
            var finalName = cleanName
            try {
                withProfile {
                    val uuid = create(Profile.Type.Url, cleanName, cleanUrl)
                    createdUuid = uuid
                    if (userProvidedName) {
                        ProfileNamePolicy.markUserNamed(serviceStore, uuid)
                    } else {
                        ProfileNamePolicy.markAutoNamed(serviceStore, uuid)
                    }
                    patch(uuid, cleanName, cleanUrl, intervalMs, null)
                    commit(uuid) { status ->
                        _state.update { it.copy(profileCommitStatus = formatFetchStatus(status)) }
                    }
                    val committed = queryByUUID(uuid)
                    if (committed != null && committed.imported) {
                        finalName = committed.name
                        setActive(committed)
                    }
                }
                _state.update { it.copy(profileCommitStatus = null) }
                invalidateProfileNodeCountCache(createdUuid)
                refreshProfiles(force = true)
                refreshRulesForActiveProfile(force = true)
                showFeedback("已导入并选中「$finalName」")
                onComplete(true)
            } catch (e: Exception) {
                createdUuid?.let { id ->
                    ProfileNamePolicy.clearPolicy(serviceStore, id)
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
                invalidateProfileNodeCountCache(createdUuid)
                refreshProfiles(force = true)
                refreshRulesForActiveProfile(force = true)
                showFeedback("已导入本地配置「$cleanName」")
                onComplete(true)
            } catch (e: Exception) {
                createdUuid?.let { id -> runCatching { withProfile { release(id) } } }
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
        val renamedByUser = cleanName != profile.name

        viewModelScope.launch {
            _state.update { it.copy(profileCommitStatus = "正在保存并校验配置…") }
            var finalName = cleanName
            try {
                if (renamedByUser) {
                    ProfileNamePolicy.markUserNamed(serviceStore, profile.uuid)
                } else {
                    val key = profile.uuid.toString()
                    if (key !in serviceStore.autoNamedProfiles && key !in serviceStore.userNamedProfiles &&
                        !ProfileNamePolicy.isGeneratedFallbackName(profile.name, profile.source)
                    ) {
                        ProfileNamePolicy.markUserNamed(serviceStore, profile.uuid)
                    }
                }
                withProfile {
                    patch(profile.uuid, cleanName, cleanUrl, intervalMs, profile.ageSecretKey)
                    commit(profile.uuid) { status ->
                        _state.update { it.copy(profileCommitStatus = formatFetchStatus(status)) }
                    }
                    finalName = queryByUUID(profile.uuid)?.name ?: cleanName
                }
                _state.update { it.copy(profileCommitStatus = null) }
                invalidateProfileNodeCountCache(profile.uuid)
                refreshProfiles(force = true)
                refreshRulesForActiveProfile(force = true)
                showFeedback("已保存配置「$finalName」")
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
                val updatedName = runCatching {
                    withProfile { queryByUUID(profile.uuid)?.name }
                }.getOrNull() ?: profile.name
                invalidateProfileNodeCountCache(profile.uuid)
                refreshProfiles(force = true)
                refreshRulesForActiveProfile(force = true)
                showFeedback("已更新「$updatedName」")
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
            var updatedCount = 0
            try {
                withProfile {
                    queryAll().forEach { p ->
                        if (p.imported && p.type != Profile.Type.File) {
                            runCatching {
                                update(p.uuid)
                                updatedCount++
                            }
                        }
                    }
                }
                invalidateProfileNodeCountCache()
                refreshProfiles(force = true)
                refreshRulesForActiveProfile(force = true)
                showFeedback(if (updatedCount > 0) "已更新 $updatedCount 份配置" else "没有可更新的远程配置")
            } finally {
                _state.update { it.copy(isUpdatingProfiles = false) }
            }
        }
    }

    fun deleteProfile(profile: Profile) {
        viewModelScope.launch {
            val running = _state.value.isRunning || statusClient.runningStatus() != null
            val activeUuid = _state.value.activeProfile?.uuid
                ?: runCatching { withProfile { queryActive()?.uuid } }.getOrNull()
            if (running && (profile.active || activeUuid == profile.uuid)) {
                showFeedback(ProfileProcessor.ACTIVE_PROFILE_DELETE_ERROR, isError = true)
                return@launch
            }

            runCatching {
                withProfile { delete(profile.uuid) }
                refreshProfiles(force = true)
                refreshRulesForActiveProfile(force = true)
                showFeedback("已删除「${profile.name}」")
            }.onFailure {
                val msg = it.message
                if (msg == ProfileProcessor.ACTIVE_PROFILE_DELETE_ERROR) {
                    showFeedback(msg, isError = true)
                } else {
                    showFeedback("删除失败：${msg ?: "未知错误"}", isError = true)
                }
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
                refreshProfiles(force = true)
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
                refreshClashState(force = true)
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

    fun refreshLanShare(force: Boolean = false, preloadedOverride: ConfigurationOverride? = null) {
        if (!refreshLanShareGuard.tryAcquire(coalescePending = force)) return
        viewModelScope.launch {
            var keepRunning = true
            var overrideForIter = preloadedOverride
            try {
                while (keepRunning) {
                    currentCoroutineContext().ensureActive()
                    val addresses = withContext(Dispatchers.IO) { enumerateLocalIpv4() }
                    val primary = addresses.firstOrNull { it.first.startsWith("Wi-Fi") } ?: addresses.firstOrNull()
                    runCatching {
                        val override = overrideForIter
                            ?: withClash { queryOverride(Clash.OverrideSlot.Persist) }
                        overrideForIter = null
                        _state.update {
                            it.copy(
                                persistOverride = override,
                                lanIp = primary?.second,
                                lanInterfaceLabel = primary?.first,
                                lanShare = LanShareState(
                                    allowLan = override.allowLan ?: false,
                                    allowLanOverridden = override.allowLan != null,
                                    mixedPort = override.mixedPort?.toString() ?: "",
                                    httpPort = override.httpPort?.toString() ?: "",
                                    socksPort = override.socksPort?.toString() ?: "",
                                    bindAddress = override.bindAddress ?: "*",
                                    authentication = override.authentication ?: emptyList(),
                                    localAddresses = addresses,
                                ),
                            )
                        }
                    }.onFailure { e ->
                        if (e is CancellationException) throw e
                        _state.update {
                            it.copy(
                                lanIp = primary?.second,
                                lanInterfaceLabel = primary?.first,
                                lanShare = it.lanShare.copy(localAddresses = addresses),
                            )
                        }
                    }
                    keepRunning = refreshLanShareGuard.consumePendingOrRelease()
                }
            } finally {
                if (keepRunning) refreshLanShareGuard.releaseOnCancel()
            }
        }
    }

    fun saveLanShare(
        allowLan: Boolean,
        mixedPort: String,
        httpPort: String,
        socksPort: String,
        bindAddress: String,
        authentication: List<String> = _state.value.lanShare.authentication,
    ) {
        val wasCorrupted = _state.value.persistOverrideCorrupted
        viewModelScope.launch {
            runCatching {
                val (saved, stillCorrupted) = withClash {
                    val o: ConfigurationOverride = queryOverride(Clash.OverrideSlot.Persist)
                    o.allowLan = allowLan
                    val parsedMixed = mixedPort.trim().toIntOrNull()?.takeIf { it in 1..65535 }
                    val parsedHttp = httpPort.trim().toIntOrNull()?.takeIf { it in 1..65535 }
                    val parsedSocks = socksPort.trim().toIntOrNull()?.takeIf { it in 1..65535 }
                    // Match iOS ProxyShareModel: turning Allow LAN on with no ports auto-enables 7890
                    o.mixedPort = if (allowLan && parsedMixed == null && parsedHttp == null && parsedSocks == null) {
                        7890
                    } else {
                        parsedMixed
                    }
                    o.httpPort = parsedHttp
                    o.socksPort = parsedSocks
                    o.bindAddress = bindAddress.trim().ifBlank { null }
                    o.authentication = authentication.map { it.trim() }.filter { it.isNotEmpty() }.takeIf { it.isNotEmpty() }
                    val ok = patchOverride(Clash.OverrideSlot.Persist, o)
                    ok to isPersistOverrideCorrupted()
                }
                updatePersistOverrideCorruption(stillCorrupted)
                refreshLanShare(force = true)
                refreshPersistOverride()
                if (!saved || stillCorrupted) {
                    val errorMsg = if (stillCorrupted) {
                        "保存失败：原覆写文件损坏且未能备份或写入，局域网共享设置未保存，请重试或检查存储空间"
                    } else {
                        "保存失败：覆写文件写入未生效，局域网共享设置未保存，请重试或检查存储空间"
                    }
                    showFeedback(errorMsg, isError = true)
                    return@runCatching
                }
                val msg = if (wasCorrupted && !stillCorrupted) {
                    "原损坏的覆写文件已自动备份，局域网共享设置已保存，下次连接时生效"
                } else {
                    "局域网共享设置已保存，下次连接时生效"
                }
                showFeedback(msg)
            }.onFailure {
                if (it is CancellationException) throw it
                showFeedback("保存局域网设置失败：${it.message}", isError = true)
            }
        }
    }

    fun refreshPersistOverride() {
        viewModelScope.launch {
            runCatching {
                val (o, corrupted) = withClash {
                    queryOverride(Clash.OverrideSlot.Persist) to isPersistOverrideCorrupted()
                }
                _state.update { it.copy(persistOverride = o) }
                updatePersistOverrideCorruption(corrupted)
            }
        }
    }

    fun savePersistOverride(
        transform: (ConfigurationOverride) -> Unit,
        feedback: String = "配置覆写已保存，下次连接时生效",
    ) {
        val wasCorrupted = _state.value.persistOverrideCorrupted
        viewModelScope.launch {
            runCatching {
                val (saved, stillCorrupted) = withClash {
                    val current = queryOverride(Clash.OverrideSlot.Persist)
                    transform(current)
                    val ok = patchOverride(Clash.OverrideSlot.Persist, current)
                    ok to isPersistOverrideCorrupted()
                }
                updatePersistOverrideCorruption(stillCorrupted)
                refreshPersistOverride()
                refreshLanShare(force = true)
                if (!saved || stillCorrupted) {
                    val errorMsg = if (stillCorrupted) {
                        "保存失败：原覆写文件损坏且未能备份或写入，新设置未保存，请重试或检查存储空间"
                    } else {
                        "保存失败：覆写文件写入未生效，新设置未保存，请重试或检查存储空间"
                    }
                    showFeedback(errorMsg, isError = true)
                    return@runCatching
                }
                val finalFeedback = if (wasCorrupted && !stillCorrupted) {
                    "原损坏的覆写文件已自动备份，新设置已保存，下次连接时生效"
                } else {
                    feedback
                }
                showFeedback(finalFeedback)
            }.onFailure {
                if (it is CancellationException) throw it
                showFeedback("保存覆写失败：${it.message}", isError = true)
            }
        }
    }

    fun clearPersistOverride() {
        viewModelScope.launch {
            runCatching {
                val (cleared, stillCorrupted) = withClash {
                    val ok = clearOverride(Clash.OverrideSlot.Persist)
                    ok to isPersistOverrideCorrupted()
                }
                updatePersistOverrideCorruption(stillCorrupted)
                refreshPersistOverride()
                refreshLanShare(force = true)
                if (!cleared || stillCorrupted) {
                    val errorMsg = if (stillCorrupted) {
                        "清空覆写失败：原损坏的覆写文件未能删除，请重试或检查存储权限"
                    } else {
                        "清空覆写失败：覆写文件未能删除，请重试或检查存储权限"
                    }
                    showFeedback(errorMsg, isError = true)
                    return@runCatching
                }
                showFeedback("已清空全部配置覆写，下次连接时生效")
            }.onFailure {
                if (it is CancellationException) throw it
                showFeedback("重置覆写失败：${it.message}", isError = true)
            }
        }
    }

    fun importGeoFile(fileName: String, sourceUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val clashDir = File(app.filesDir, "clash").apply { mkdirs() }
                val target = File(clashDir, fileName)
                app.contentResolver.openInputStream(sourceUri)?.use { input ->
                    writeFileAtomically(target) { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("无法读取所选文件")
                refreshStorageAndGeo()
                showFeedback("已导入 $fileName，下次连接时生效")
            }.onFailure {
                showFeedback("导入 $fileName 失败：${it.message}", isError = true)
            }
        }
    }

    fun exportBackupToUri(destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val override = withClash { queryOverride(Clash.OverrideSlot.Persist) }
                val urls = withProfile { queryAll() }
                    .filter { it.imported && it.type == Profile.Type.Url && it.source.isNotBlank() }
                    .map { BackupProfileRef(it.name, it.source, it.interval) }
                val payload = BackupPayload(
                    exportedAt = System.currentTimeMillis(),
                    accent = prefs.accent.name,
                    themeMode = prefs.themeMode.name,
                    pureBlackDark = prefs.pureBlackDark,
                    speedUnit = prefs.speedUnit.name,
                    proxyRowDensity = prefs.proxyRowDensity.name,
                    delayTestUrl = prefs.delayTestUrl,
                    closeConnectionsOnSwitch = prefs.closeConnectionsOnSwitch,
                    activityRecordingEnabled = prefs.logRecordingEnabled,
                    logRetentionDays = prefs.logRetention.days,
                    override = override,
                    profileUrls = urls,
                )
                val encoded = json.encodeToString(BackupPayload.serializer(), payload)
                app.contentResolver.openOutputStream(destUri)?.bufferedWriter()?.use { it.write(encoded) }
                    ?: throw IllegalStateException("无法写入目标文件")
                showFeedback("备份已导出（含 ${urls.size} 个订阅链接与设置）")
            }.onFailure {
                showFeedback("导出备份失败：${it.message}", isError = true)
            }
        }
    }

    fun importBackupFromUri(sourceUri: Uri) {
        val wasCorrupted = _state.value.persistOverrideCorrupted
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = app.contentResolver.openInputStream(sourceUri)?.use {
                    readBoundedUtf8Text(it, MAX_BACKUP_READ_BYTES)
                } ?: throw IllegalStateException("无法读取备份文件")
                val payload = try {
                    json.decodeFromString(BackupPayload.serializer(), raw)
                } catch (_: SerializationException) {
                    throw IllegalArgumentException("备份文件已损坏或格式无效，未更改当前设置")
                }
                runCatching { ClashAccent.valueOf(payload.accent) }.getOrNull()?.let { setAccent(it) }
                runCatching { ClashThemeMode.valueOf(payload.themeMode) }.getOrNull()?.let { setThemeMode(it) }
                setPureBlackDark(payload.pureBlackDark)
                runCatching { SpeedUnit.valueOf(payload.speedUnit) }.getOrNull()?.let { setSpeedUnit(it) }
                runCatching { ProxyRowDensity.valueOf(payload.proxyRowDensity) }.getOrNull()?.let { setProxyRowDensity(it) }
                setDelayTestUrl(payload.delayTestUrl)
                setCloseConnectionsOnSwitch(payload.closeConnectionsOnSwitch)
                setLogRecordingEnabled(payload.activityRecordingEnabled, silent = true)
                setLogRetention(LogRetention.fromDays(payload.logRetentionDays), silent = true)
                val (overrideSaved, stillCorrupted) = withClash {
                    val ok = patchOverride(Clash.OverrideSlot.Persist, payload.override)
                    ok to isPersistOverrideCorrupted()
                }
                val overrideOk = overrideSaved && !stillCorrupted
                updatePersistOverrideCorruption(stillCorrupted)
                refreshPersistOverride()
                refreshLanShare(force = true)
                val restore = restoreBackupProfiles(payload.profileUrls)
                if (restore.succeeded > 0) {
                    refreshProfiles(force = true)
                    refreshRulesForActiveProfile(force = true)
                }
                val summary = buildString {
                    if (overrideOk) {
                        if (wasCorrupted) {
                            append("原损坏的覆写文件已自动备份；")
                        }
                        append("已恢复备份设置与覆写（下次连接时生效）")
                    } else {
                        if (stillCorrupted) {
                            append("已恢复应用外观等本地设置，但覆写恢复失败：原覆写文件损坏且未能备份或写入，请重试或检查存储空间")
                        } else {
                            append("已恢复应用外观等本地设置，但覆写恢复失败：覆写文件写入未生效，请重试或检查存储空间")
                        }
                    }
                    if (payload.profileUrls.isNotEmpty()) {
                        append("；订阅重建成功 ${restore.succeeded} 个")
                        append("、跳过 ${restore.skipped} 个（已存在）")
                        append("、失败 ${restore.failedNames.size} 个")
                        if (restore.failedNames.isNotEmpty()) {
                            append("：")
                            append(restore.failedNames.joinToString("、") { "「$it」" })
                        }
                    }
                }
                showFeedback(summary, isError = !overrideOk || restore.failedNames.isNotEmpty())
            }.onFailure {
                if (it is CancellationException) throw it
                _state.update { state -> state.copy(profileCommitStatus = null) }
                showFeedback("导入备份失败：${sanitizeBackupError(it.message)}", isError = true)
            }
        }
    }

    private data class BackupProfileRestoreResult(
        val succeeded: Int,
        val skipped: Int,
        val failedNames: List<String>,
    )

    /**
     * Rebuilds URL subscriptions recorded in a backup, one by one. Existing
     * subscriptions with the same link (and duplicates inside the backup)
     * are skipped; a failure on one entry is reported by name only and does
     * not stop the remaining entries. Subscription links are never logged
     * or shown. Naming reuses the existing profile-title logic: entries
     * without a real backed-up name are marked auto-named so commit applies
     * the server-provided title, while a real backed-up name is kept.
     */
    private suspend fun restoreBackupProfiles(
        refs: List<BackupProfileRef>,
    ): BackupProfileRestoreResult {
        if (refs.isEmpty()) return BackupProfileRestoreResult(0, 0, emptyList())
        val knownUrls = withProfile { queryAll() }
            .filter { it.imported && it.type == Profile.Type.Url }
            .mapTo(HashSet()) { it.source.trim() }
        val hadActiveProfile = runCatching { withProfile { queryActive() } }
            .getOrNull() != null
        var succeeded = 0
        var skipped = 0
        val failedNames = mutableListOf<String>()
        var firstRestored: Profile? = null
        refs.forEachIndexed { index, ref ->
            val cleanUrl = ref.url.trim()
            val backupName = ref.name.trim()
            val displayName = backupName.ifBlank { "订阅 ${index + 1}" }
            val scheme = runCatching { Uri.parse(cleanUrl).scheme?.lowercase() }
                .getOrNull()
            if (cleanUrl.isBlank() || (scheme != "http" && scheme != "https")) {
                failedNames += displayName
                showFeedback("订阅「$displayName」链接无效，已跳过", isError = true)
                return@forEachIndexed
            }
            if (!knownUrls.add(cleanUrl)) {
                skipped++
                return@forEachIndexed
            }
            val autoNamed = backupName.isBlank() ||
                ProfileNamePolicy.isGeneratedFallbackName(backupName, cleanUrl)
            val initialName = if (autoNamed) {
                runCatching {
                    Uri.parse(cleanUrl).host?.removePrefix("www.")
                        ?.takeIf { it.isNotBlank() }
                }.getOrNull() ?: "新订阅配置"
            } else {
                backupName
            }
            val intervalMs = if (ref.interval > 0L) {
                ref.interval.coerceAtLeast(15L * 60_000L)
            } else {
                0L
            }
            _state.update {
                it.copy(
                    profileCommitStatus =
                        "正在重建订阅 ${index + 1}/${refs.size}「$displayName」…",
                )
            }
            var createdUuid: UUID? = null
            try {
                val committed = withProfile {
                    val uuid = create(Profile.Type.Url, initialName, cleanUrl)
                    createdUuid = uuid
                    if (autoNamed) {
                        ProfileNamePolicy.markAutoNamed(serviceStore, uuid)
                    } else {
                        ProfileNamePolicy.markUserNamed(serviceStore, uuid)
                    }
                    patch(uuid, initialName, cleanUrl, intervalMs, null)
                    commit(uuid) { status ->
                        _state.update {
                            it.copy(profileCommitStatus = formatFetchStatus(status))
                        }
                    }
                    queryByUUID(uuid)
                }
                if (committed == null || !committed.imported) {
                    throw IllegalStateException("配置未完成导入")
                }
                succeeded++
                if (firstRestored == null) firstRestored = committed
                invalidateProfileNodeCountCache(committed.uuid)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                createdUuid?.let { id ->
                    ProfileNamePolicy.clearPolicy(serviceStore, id)
                    runCatching { withProfile { release(id) } }
                }
                failedNames += displayName
                showFeedback(
                    "订阅「$displayName」重建失败：${sanitizeBackupError(e.message)}",
                    isError = true,
                )
            }
        }
        _state.update { it.copy(profileCommitStatus = null) }
        if (!hadActiveProfile) {
            firstRestored?.let { restored ->
                runCatching { withProfile { setActive(restored) } }
            }
        }
        return BackupProfileRestoreResult(succeeded, skipped, failedNames)
    }

    /** Strips anything link-shaped from an error before it is shown. */
    private fun sanitizeBackupError(message: String?): String {
        val cleaned = message.orEmpty()
            .replace(Regex("(?i)[a-z][a-z0-9+.-]*://\\S+"), "[链接]")
            .trim()
        return cleaned.ifBlank { "请检查网络或配置格式" }
    }

    fun requestCoreGc() {
        viewModelScope.launch {
            runCatching {
                withClash { forceGc() }
                refreshRuntimeStats(force = true)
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
            synchronized(logFileLock) {
                File(app.cacheDir, "logs").deleteRecursively()
                _liveLogs.value = emptyList()
                persistedLogsLoaded.set(true)
            }
            app.sendLogsCleared()
            File(app.cacheDir, "exports").deleteRecursively()
            refreshStorageAndGeo()
            showFeedback("已清理历史日志缓存")
        }
    }

    private fun collectRuntimeSecretsForRedaction(): List<String> {
        val current = _state.value
        val secrets = mutableListOf<String>()
        current.persistOverride.secret?.takeIf { it.isNotBlank() }?.let { secrets.add(it) }
        current.persistOverride.authentication?.forEach { entry ->
            val pass = entry.substringAfter(':', "")
            if (pass.isNotBlank()) secrets.add(pass)
            if (entry.isNotBlank()) secrets.add(entry)
        }
        current.profiles.forEach { profile ->
            if (profile.source.isNotBlank()) secrets.add(profile.source)
            profile.ageSecretKey?.takeIf { it.isNotBlank() }?.let { secrets.add(it) }
        }
        return secrets
    }

    private fun currentAppVersionSummary(): String = runCatching {
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        val name = info.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
        val code = PackageInfoCompat.getLongVersionCode(info)
        "$name ($code)"
    }.getOrElse {
        "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    }

    private fun buildRedactedLogExportText(): String {
        if (_state.value.logRecordingEnabled && !persistedLogsLoaded.get()) {
            loadPersistedLogsBlocking(forceReload = false)
        }
        val s = _state.value
        val logsSnapshot = _liveLogs.value.map { it.message }
        return LogRedactor.buildExportText(
            appVersion = currentAppVersionSummary(),
            coreVersion = s.coreVersion,
            outboundMode = s.outboundMode,
            kernelLogLevel = s.persistOverride.logLevel,
            logRecordingEnabled = s.logRecordingEnabled,
            logRetentionDays = s.logRetention.days,
            liveLogs = logsSnapshot,
            connections = s.connections,
            requestHistory = s.requestHistory,
            extraSecrets = collectRuntimeSecretsForRedaction(),
        )
    }

    fun exportRedactedLogsToUri(destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val content = buildRedactedLogExportText()
                app.contentResolver.openOutputStream(destUri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(content)
                } ?: throw IllegalStateException("无法写入目标文件")
                showFeedback("已保存脱敏日志")
            }.onFailure {
                showFeedback("保存日志失败：${it.message}", isError = true)
            }
        }
    }

    fun prepareRedactedLogsShareFile(onReady: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val exportDir = File(app.cacheDir, "exports").apply { mkdirs() }
                exportDir.listFiles()?.forEach { old -> runCatching { old.delete() } }
                val file = File(exportDir, LogRedactor.suggestedFileName())
                val content = buildRedactedLogExportText()
                writeFileAtomically(file) { output ->
                    output.write(content.toByteArray(Charsets.UTF_8))
                }
                file
            }.onSuccess { file ->
                withContext(Dispatchers.Main) {
                    onReady(file)
                }
            }.onFailure {
                showFeedback("导出日志失败：${it.message}", isError = true)
            }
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

    fun setThemeMode(mode: ClashThemeMode) {
        prefs.themeMode = mode
        _state.update { it.copy(themeMode = mode) }
    }

    fun setPureBlackDark(enabled: Boolean) {
        prefs.pureBlackDark = enabled
        _state.update { it.copy(pureBlackDark = enabled) }
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        prefs.speedUnit = unit
        _state.update { it.copy(speedUnit = unit) }
    }

    fun setDelayTestUrl(url: String) {
        prefs.delayTestUrl = url
        _state.update { it.copy(delayTestUrl = prefs.delayTestUrl) }
    }

    fun setCloseConnectionsOnSwitch(enabled: Boolean) {
        prefs.closeConnectionsOnSwitch = enabled
        _state.update { it.copy(closeConnectionsOnSwitch = enabled) }
    }

    fun setLogRecordingEnabled(enabled: Boolean, silent: Boolean = false) {
        prefs.logRecordingEnabled = enabled
        serviceStore.logRecordingEnabled = enabled
        app.sendLogRecordingChanged()
        _state.update { it.copy(logRecordingEnabled = enabled) }
        if (enabled) {
            ensurePersistedLogsLoaded()
            if (isInForeground && _state.value.isRunning) {
                startLogSubscription()
            }
            if (!silent) showFeedback("已开启日志记录")
        } else {
            stopLogSubscription()
            if (!silent) showFeedback("已关闭日志记录")
        }
    }

    fun setLogRetention(retention: LogRetention, silent: Boolean = false) {
        prefs.logRetention = retention
        serviceStore.logRetentionDays = retention.days
        app.sendLogRecordingChanged()
        _state.update { it.copy(logRetention = retention) }
        pruneAndLoadPersistedLogs(forceReload = true)
        if (!silent) showFeedback("日志保留时长已设为 ${retention.label}")
    }

    fun setLogSeverityFilter(filter: LogSeverityFilter) {
        prefs.logSeverityFilter = filter
        _state.update { it.copy(logSeverityFilter = filter) }
    }

    fun applyAccessControlIfRunning() {
        if (!_state.value.isRunning) return
        viewModelScope.launch {
            app.stopClashService()
            delay(450)
            app.startClashService()
            showFeedback("已应用按应用分流设置")
        }
    }

    fun setKernelLogLevel(level: LogMessage.Level?) {
        val label = localizeKernelLogLevel(level)
        savePersistOverride({ target ->
            target.logLevel = level
        }, feedback = "日志级别已设为「$label」，下次连接时生效")
    }

    companion object {
        const val PROXY_DELAY_FOLLOW_INTERVAL_MS = 10_000L
        const val OVERRIDE_CORRUPTED_FEEDBACK =
            "覆写设置文件（override.json）已损坏，已保留原文件未覆盖，请检查或清空重置。"
        private const val REFRESH_ALL_THROTTLE_MS = 2_000L
        private const val MAX_IN_MEMORY_LOGS = 400
        private const val MAX_BACKUP_READ_BYTES = 16 * 1024 * 1024
        private const val MAX_CONFIG_READ_BYTES = 16 * 1024 * 1024
        private const val LOG_CHANNEL_CAPACITY = 512
        private const val LOG_FLUSH_BATCH_SIZE = 50
        private const val LOG_FLUSH_INTERVAL_MS = 100L
        private val BUILTIN_NON_TESTABLE_NAMES = setOf(
            "DIRECT",
            "REJECT",
            "REJECT-DROP",
            "PASS",
            "PASS-RULE",
            "COMPATIBLE",
        )
        private val BUILTIN_NON_TESTABLE_TYPES = setOf(
            "direct",
            "reject",
            "reject-drop",
            "rejectdrop",
            "pass",
            "pass-rule",
            "passrule",
            "compatible",
        )

        fun isNonTestableBuiltinName(name: String): Boolean =
            name.trim().uppercase() in BUILTIN_NON_TESTABLE_NAMES

        fun isNonTestableBuiltinProxy(proxy: Proxy): Boolean =
            isNonTestableBuiltinName(proxy.name) ||
                proxy.type.trim().lowercase() in BUILTIN_NON_TESTABLE_TYPES

        fun isTestableLeafProxy(proxy: Proxy): Boolean =
            !proxy.isGroup && !isNonTestableBuiltinProxy(proxy)

        fun localizeKernelLogLevel(level: LogMessage.Level?): String = when (level) {
            null -> "跟随配置"
            LogMessage.Level.Silent -> "关闭 (Silent)"
            LogMessage.Level.Error -> "错误 (Error)"
            LogMessage.Level.Warning -> "警告 (Warning)"
            LogMessage.Level.Info -> "信息 (Info)"
            LogMessage.Level.Debug -> "调试 (Debug)"
            LogMessage.Level.Unknown -> "跟随配置"
        }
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

    private fun readBoundedUtf8Text(input: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("文件体积超过 ${maxBytes / (1024 * 1024)} MB 限制")
            }
            out.write(buf, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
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
                            name.startsWith("wlan") || name.startsWith("wifi") -> "Wi-Fi"
                            name.startsWith("ap") || name.startsWith("swlan") -> "个人热点"
                            name.startsWith("eth") -> "以太网"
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
