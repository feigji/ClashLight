package com.github.kr328.clash.service.remote

import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.*
import com.github.kr328.kaidl.BinderInterface

@BinderInterface
interface IClashManager {
    fun queryTunnelState(): TunnelState
    fun queryTrafficNow(): Long
    fun queryTrafficTotal(): Long
    fun queryCoreVersion(): String
    fun forceGc()
    fun queryProxyGroupNames(excludeNotSelectable: Boolean): List<String>
    fun queryProxyGroup(name: String, proxySort: ProxySort): ProxyGroup
    fun queryConfiguration(): UiConfiguration
    fun queryProviders(): ProviderList

    fun patchSelector(group: String, name: String): Boolean

    suspend fun healthCheck(group: String)
    suspend fun updateProvider(type: Provider.Type, name: String)

    fun queryOverride(slot: Clash.OverrideSlot): ConfigurationOverride
    fun isPersistOverrideCorrupted(): Boolean
    fun patchOverride(slot: Clash.OverrideSlot, configuration: ConfigurationOverride): Boolean
    fun clearOverride(slot: Clash.OverrideSlot): Boolean

    fun setLogObserver(observer: ILogObserver?)

    fun queryRulesJson(): String
    fun queryConnectionsJson(): String
    fun closeConnection(id: String): Boolean
    fun closeAllConnections()
    fun queryRuntimeStatsJson(): String
    suspend fun urlTestProxy(name: String, url: String, timeoutMs: Int): Int
    suspend fun queryDnsJson(host: String, recordType: String): String
    fun flushDnsCache()
}