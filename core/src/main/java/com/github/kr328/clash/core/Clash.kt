package com.github.kr328.clash.core

import com.github.kr328.clash.core.bridge.*
import com.github.kr328.clash.core.model.*
import com.github.kr328.clash.core.util.parseInetSocketAddress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.InetSocketAddress

object Clash {
    enum class OverrideSlot {
        Persist, Session
    }

    private val ConfigurationOverrideJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun reset() {
        Bridge.nativeReset()
    }

    fun forceGc() {
        Bridge.nativeForceGc()
    }

    fun suspendCore(suspended: Boolean) {
        Bridge.nativeSuspend(suspended)
    }

    fun queryTunnelState(): TunnelState {
        val json = Bridge.nativeQueryTunnelState()

        return Json.decodeFromString(TunnelState.serializer(), json)
    }

    fun queryTrafficNow(): Traffic {
        return Bridge.nativeQueryTrafficNow()
    }

    fun queryTrafficTotal(): Traffic {
        return Bridge.nativeQueryTrafficTotal()
    }

    fun notifyDnsChanged(dns: List<String>) {
        Bridge.nativeNotifyDnsChanged(dns.toSet().joinToString(separator = ","))
    }

    fun notifyTimeZoneChanged(name: String, offset: Int) {
        Bridge.nativeNotifyTimeZoneChanged(name, offset)
    }

    fun notifyInstalledAppsChanged(uids: List<Pair<Int, String>>) {
        val uidList = uids.joinToString(separator = ",") { "${it.first}:${it.second}" }

        Bridge.nativeNotifyInstalledAppChanged(uidList)
    }

    fun startTun(
        fd: Int,
        stack: String,
        gateway: String,
        portal: String,
        dns: String,
        markSocket: (Int) -> Boolean,
        querySocketUid: (protocol: Int, source: InetSocketAddress, target: InetSocketAddress) -> Int
    ) {
        Bridge.nativeStartTun(fd, stack, gateway, portal, dns, object : TunInterface {
            override fun markSocket(fd: Int) {
                markSocket(fd)
            }

            override fun querySocketUid(protocol: Int, source: String, target: String): Int {
                return querySocketUid(
                    protocol,
                    parseInetSocketAddress(source),
                    parseInetSocketAddress(target)
                )
            }
        })
    }

    fun stopTun() {
        Bridge.nativeStopTun()
    }

    fun startHttp(listenAt: String): String? {
        return Bridge.nativeStartHttp(listenAt)
    }

    fun stopHttp() {
        Bridge.nativeStopHttp()
    }

    fun queryGroupNames(excludeNotSelectable: Boolean): List<String> {
        val names = Json.Default.decodeFromString(
            JsonArray.serializer(),
            Bridge.nativeQueryGroupNames(excludeNotSelectable)
        )

        return names.map {
            require(it.jsonPrimitive.isString)

            it.jsonPrimitive.content
        }
    }

    fun queryGroup(name: String, sort: ProxySort): ProxyGroup {
        return Bridge.nativeQueryGroup(name, sort.name)
            ?.let { Json.Default.decodeFromString(ProxyGroup.serializer(), it) }
            ?: ProxyGroup("Unknown", emptyList(), "")
    }

    fun healthCheck(name: String): CompletableDeferred<Unit> {
        return CompletableDeferred<Unit>().apply {
            Bridge.nativeHealthCheck(this, name)
        }
    }

    fun healthCheckAll() {
        Bridge.nativeHealthCheckAll()
    }

    fun patchSelector(selector: String, name: String): Boolean {
        return Bridge.nativePatchSelector(selector, name)
    }

    fun fetchAndValid(
        path: File,
        url: String,
        force: Boolean,
        reportStatus: (FetchStatus) -> Unit
    ): CompletableDeferred<Unit> {
        return CompletableDeferred<Unit>().apply {
            Bridge.nativeFetchAndValid(
                object : FetchCallback {
                    override fun report(statusJson: String) {
                        reportStatus(
                            Json.Default.decodeFromString(
                                FetchStatus.serializer(),
                                statusJson
                            )
                        )
                    }

                    override fun complete(error: String?) {
                        if (error != null)
                            completeExceptionally(ClashException(error))
                        else
                            complete(Unit)
                    }
                },
                path.absolutePath,
                url,
                force
            )
        }
    }

    fun load(path: File): CompletableDeferred<Unit> {
        return CompletableDeferred<Unit>().apply {
            Bridge.nativeLoad(this, path.absolutePath)
        }
    }

    fun queryProviders(): List<Provider> {
        val providers =
            Json.Default.decodeFromString(JsonArray.serializer(), Bridge.nativeQueryProviders())

        return List(providers.size) {
            Json.Default.decodeFromJsonElement(Provider.serializer(), providers[it])
        }
    }

    fun queryRulesJson(): String = Bridge.nativeQueryRules()

    fun queryConnectionsJson(): String = Bridge.nativeQueryConnections()

    fun closeConnection(id: String): Boolean = Bridge.nativeCloseConnection(id)

    fun closeAllConnections() = Bridge.nativeCloseAllConnections()

    fun queryRuntimeStatsJson(): String = Bridge.nativeQueryRuntimeStats()

    fun urlTestProxy(name: String, url: String, timeoutMs: Int): Int =
        Bridge.nativeUrlTestProxy(name, url, timeoutMs)

    fun queryDnsJson(host: String, recordType: String): String =
        Bridge.nativeQueryDns(host, recordType)

    fun flushDnsCache() = Bridge.nativeFlushDnsCache()

    fun updateProvider(type: Provider.Type, name: String): CompletableDeferred<Unit> {
        return CompletableDeferred<Unit>().apply {
            Bridge.nativeUpdateProvider(this, type.toString(), name)
        }
    }

    private val persistOverrideLock = Any()

    @Volatile
    private var persistOverrideCorrupted: Boolean = false

    fun isPersistOverrideCorrupted(): Boolean = persistOverrideCorrupted

    fun queryOverride(slot: OverrideSlot): ConfigurationOverride {
        if (slot == OverrideSlot.Persist) {
            synchronized(persistOverrideLock) {
                return queryOverrideInternal(slot)
            }
        }
        return queryOverrideInternal(slot)
    }

    private fun queryOverrideInternal(slot: OverrideSlot): ConfigurationOverride {
        val raw = Bridge.nativeReadOverride(slot.ordinal)
        return try {
            val decoded = ConfigurationOverrideJson.decodeFromString(
                ConfigurationOverride.serializer(),
                raw
            )
            if (slot == OverrideSlot.Persist) {
                persistOverrideCorrupted = false
            }
            decoded
        } catch (e: Exception) {
            if (slot == OverrideSlot.Persist) {
                persistOverrideCorrupted = true
            }
            ConfigurationOverride()
        }
    }

    fun patchOverride(slot: OverrideSlot, configuration: ConfigurationOverride): Boolean {
        val encoded = ConfigurationOverrideJson.encodeToString(
            ConfigurationOverride.serializer(),
            configuration
        )
        if (slot == OverrideSlot.Persist) {
            synchronized(persistOverrideLock) {
                Bridge.nativeWriteOverride(slot.ordinal, encoded)
                // Re-verify persisted file is now valid JSON and matches what we wrote.
                // Detects both aborted corrupt-backup writes (stillCorrupted=true) and
                // atomic write failures on previously valid files (e.g. ENOSPC).
                val raw = Bridge.nativeReadOverride(slot.ordinal)
                val decoded = runCatching {
                    ConfigurationOverrideJson.decodeFromString(
                        ConfigurationOverride.serializer(),
                        raw
                    )
                }
                persistOverrideCorrupted = decoded.isFailure
                if (decoded.isFailure) {
                    return false
                }
                return raw == encoded && decoded.getOrNull() == configuration
            }
        }
        Bridge.nativeWriteOverride(slot.ordinal, encoded)
        return true
    }

    fun clearOverride(slot: OverrideSlot): Boolean {
        if (slot == OverrideSlot.Persist) {
            synchronized(persistOverrideLock) {
                Bridge.nativeClearOverride(slot.ordinal)
                val raw = Bridge.nativeReadOverride(slot.ordinal)
                if (raw.trim() == "{}") {
                    persistOverrideCorrupted = false
                    return true
                }
                val decoded = runCatching {
                    ConfigurationOverrideJson.decodeFromString(
                        ConfigurationOverride.serializer(),
                        raw
                    )
                }
                persistOverrideCorrupted = decoded.isFailure
                return false
            }
        }
        Bridge.nativeClearOverride(slot.ordinal)
        return true
    }

    fun queryConfiguration(): UiConfiguration {
        return Json.Default.decodeFromString(
            UiConfiguration.serializer(),
            Bridge.nativeQueryConfiguration()
        )
    }

    fun subscribeLogcat(): ReceiveChannel<LogMessage> {
        return Channel<LogMessage>(32).apply {
            Bridge.nativeSubscribeLogcat(object : LogcatInterface {
                override fun received(jsonPayload: String) {
                    if (isClosedForSend) {
                        throw kotlinx.coroutines.CancellationException("Logcat subscriber closed")
                    }
                    trySend(Json.decodeFromString(LogMessage.serializer(), jsonPayload))
                }
            })
        }
    }

    fun setAgeSecretKey(key: String?) {
        Bridge.nativeSetAgeSecretKey(key)
    }

    fun genX25519KeyPair(): AgeKeyPair {
        return parseAgeKeyPair(checkNotNull(Bridge.nativeGenX25519KeyPair()))
    }

    fun genHybridKeyPair(): AgeKeyPair {
        return parseAgeKeyPair(checkNotNull(Bridge.nativeGenHybridKeyPair()))
    }

    fun veritySecretKeys(vararg secretKeys: String): Boolean {
        return Bridge.nativeVeritySecretKeys(secretKeys.firstOrNull() ?: "")
    }

    fun toPublicKeys(vararg secretKeys: String): List<String> {
        return Bridge.nativeToPublicKeys(secretKeys.firstOrNull() ?: "")
            ?.let { Json.Default.decodeFromString(ListSerializer(String.serializer()), it) }
            ?: emptyList()
    }

    fun verityPublicKeys(vararg publicKeys: String): Boolean {
        return Bridge.nativeVerityPublicKeys(publicKeys.firstOrNull() ?: "")
    }

    private fun parseAgeKeyPair(value: String): AgeKeyPair {
        return Json.Default.decodeFromString(AgeKeyPair.serializer(), value)
    }
}