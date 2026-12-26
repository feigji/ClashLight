package com.github.kr328.clash.service

import android.content.Context
import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.bridge.Bridge
import com.github.kr328.clash.core.model.*
import com.github.kr328.clash.service.data.Selection
import com.github.kr328.clash.service.data.SelectionDao
import com.github.kr328.clash.service.remote.IClashManager
import com.github.kr328.clash.service.remote.ILogObserver
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.service.util.sendOverrideChanged
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.ReceiveChannel

class ClashManager(private val context: Context) : IClashManager,
    CoroutineScope by CoroutineScope(Dispatchers.IO) {
    private val store = ServiceStore(context)
    private var logReceiver: ReceiveChannel<LogMessage>? = null
    private var logJob: Job? = null

    override fun queryTunnelState(): TunnelState {
        return Clash.queryTunnelState()
    }

    override fun queryTrafficNow(): Long {
        return Clash.queryTrafficNow()
    }

    override fun queryTrafficTotal(): Long {
        return Clash.queryTrafficTotal()
    }

    override fun queryCoreVersion(): String {
        return Bridge.nativeCoreVersion()
    }

    override fun forceGc() {
        Clash.forceGc()
    }

    override fun queryProxyGroupNames(excludeNotSelectable: Boolean): List<String> {
        return Clash.queryGroupNames(excludeNotSelectable)
    }

    override fun queryProxyGroup(name: String, proxySort: ProxySort): ProxyGroup {
        return Clash.queryGroup(name, proxySort)
    }

    override fun queryConfiguration(): UiConfiguration {
        return Clash.queryConfiguration()
    }

    override fun queryProviders(): ProviderList {
        return ProviderList(Clash.queryProviders())
    }

    override fun queryOverride(slot: Clash.OverrideSlot): ConfigurationOverride {
        return Clash.queryOverride(slot)
    }

    override fun isPersistOverrideCorrupted(): Boolean {
        return Clash.isPersistOverrideCorrupted()
    }

    override fun patchSelector(group: String, name: String): Boolean {
        return Clash.patchSelector(group, name).also {
            val current = store.activeProfile ?: return@also

            if (it) {
                SelectionDao().setSelected(Selection(current, group, name))
            } else {
                SelectionDao().removeSelected(current, group)
            }
        }
    }

    override fun patchOverride(slot: Clash.OverrideSlot, configuration: ConfigurationOverride): Boolean {
        val persisted = Clash.patchOverride(slot, configuration)

        // Only Session overrides (e.g. outbound mode switch) trigger an immediate reload while running;
        // Persist overrides are written to disk and take effect on next connection without disconnecting.
        if (persisted && slot == Clash.OverrideSlot.Session && StatusProvider.serviceRunning) {
            context.sendOverrideChanged()
        }
        return persisted
    }

    override fun clearOverride(slot: Clash.OverrideSlot): Boolean {
        return Clash.clearOverride(slot)
    }

    override suspend fun healthCheck(group: String) {
        return Clash.healthCheck(group).await()
    }

    override suspend fun updateProvider(type: Provider.Type, name: String) {
        return Clash.updateProvider(type, name).await()
    }

    override fun queryRulesJson(): String = Clash.queryRulesJson()

    override fun queryConnectionsJson(): String = Clash.queryConnectionsJson()

    override fun closeConnection(id: String): Boolean = Clash.closeConnection(id)

    override fun closeAllConnections() = Clash.closeAllConnections()

    override fun queryRuntimeStatsJson(): String = Clash.queryRuntimeStatsJson()

    override suspend fun urlTestProxy(name: String, url: String, timeoutMs: Int): Int =
        withContext(Dispatchers.IO) { Clash.urlTestProxy(name, url, timeoutMs) }

    override suspend fun queryDnsJson(host: String, recordType: String): String =
        withContext(Dispatchers.IO) { Clash.queryDnsJson(host, recordType) }

    override fun flushDnsCache() = Clash.flushDnsCache()

    override fun setLogObserver(observer: ILogObserver?) {
        synchronized(this) {
            logJob?.cancel()
            logJob = null
            logReceiver?.cancel()
            logReceiver = null

            if (observer != null) {
                val channel = Clash.subscribeLogcat()
                logReceiver = channel
                logJob = launch {
                    try {
                        while (isActive) {
                            observer.newItem(channel.receive())
                        }
                    } catch (e: CancellationException) {
                        // intended behavior
                    } catch (e: Exception) {
                        Log.w("Log observer detached", e)
                    } finally {
                        withContext(NonCancellable) {
                            channel.cancel()
                            synchronized(this@ClashManager) {
                                if (logReceiver === channel) {
                                    logReceiver = null
                                    logJob = null
                                }
                            }
                            Clash.forceGc()
                        }
                    }
                }
            }
        }
    }
}