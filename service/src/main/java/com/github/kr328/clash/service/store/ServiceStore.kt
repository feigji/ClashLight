package com.github.kr328.clash.service.store

import android.content.Context
import android.content.SharedPreferences
import com.github.kr328.clash.common.store.Store
import com.github.kr328.clash.common.store.asStoreProvider
import com.github.kr328.clash.service.PreferenceProvider
import com.github.kr328.clash.service.model.AccessControlMode
import java.util.*

class ServiceStore(context: Context) {
    private val preferences: SharedPreferences =
        PreferenceProvider.createSharedPreferencesFromContext(context)

    private val store = Store(preferences.asStoreProvider())

    init {
        ensureR14RecoveryApplied(preferences)
    }

    var activeProfile: UUID? by store.typedString(
        key = "active_profile",
        from = { if (it.isBlank()) null else UUID.fromString(it) },
        to = { it?.toString() ?: "" }
    )

    var bypassPrivateNetwork: Boolean by store.boolean(
        key = "bypass_private_network",
        defaultValue = true
    )

    var accessControlMode: AccessControlMode by store.enum(
        key = "access_control_mode",
        defaultValue = AccessControlMode.AcceptAll,
        values = AccessControlMode.values()
    )

    var accessControlPackages by store.stringSet(
        key = "access_control_packages",
        defaultValue = emptySet()
    )

    var dnsHijacking by store.boolean(
        key = "dns_hijacking",
        defaultValue = true
    )

    var systemProxy by store.boolean(
        key = "system_proxy",
        defaultValue = true
    )

    var allowBypass by store.boolean(
        key = "allow_bypass",
        defaultValue = true
    )

    var allowIpv6 by store.boolean(
        key = KEY_ALLOW_IPV6,
        defaultValue = false
    )

    var tunStackMode by store.string(
        key = KEY_TUN_STACK_MODE,
        defaultValue = DEFAULT_TUN_STACK_MODE
    )

    var userNamedProfiles by store.stringSet(
        key = "user_named_profiles",
        defaultValue = emptySet()
    )

    var autoNamedProfiles by store.stringSet(
        key = "auto_named_profiles",
        defaultValue = emptySet()
    )

    var logRecordingEnabled by store.boolean(
        key = "log_recording_enabled",
        defaultValue = false
    )

    var logRetentionDays by store.int(
        key = "log_retention_days",
        defaultValue = 7
    )

    companion object {
        private const val KEY_ALLOW_IPV6 = "allow_ipv6"
        private const val KEY_TUN_STACK_MODE = "tun_stack_mode"
        private const val KEY_R13_HOTFIX_APPLIED = "r13_hotfix_applied"
        private const val KEY_R14_RECOVERY_APPLIED = "r14_network_recovery_applied"
        private const val DEFAULT_TUN_STACK_MODE = "mips"

        private val r14RecoveryLock = Any()

        @Volatile
        private var r14RecoveryVerified = false

        /**
         * R14 一次性恢复迁移（v1.1.1 / 211051）：
         *
         * R12（v1.0.9）与 R13（v1.1.0）历史故障诊断结论：
         * 1. 当时主根因在 Go 侧 core/src/main/golang/native/config/process.go 曾添加的 patchInbound()：
         *    R12 曾将 cfg.LanAllowedIPs 误置为 nil，导致 mihomo adapter/inbound/ipfilter.go 的
         *    IsRemoteAddrDisAllowed()（prefixesContains(nil, addr) 恒返回 false）拒绝全部默认
         *    HTTP/SOCKS/Mixed 入站连接，直接秒断 Android VPN 本地系统 HTTP 代理（127.x.y.z:port）
         *    及局域网共享代理；R13 未触及该行，故 1.1.0 真机故障依旧。R14 曾将其恢复为
         *    config.DefaultRawConfig().LanAllowedIPs（[0.0.0.0/0, ::/0]）；R15 已撤除整套
         *    patchInbound() 剥离逻辑，恢复底子 CMFA 原有行为。
         * 2. R12 同时改动了 allow_ipv6=true、tun_stack_mode="system"；用户在 1.0.9/1.1.0 排障期间
         *    可能反复拨动「允许 IPv6」或切换 TUN 协议栈并已显式落盘，且 1.1.0 设备已置位
         *    r13_hotfix_applied=true。
         *
         * 本迁移使用全新标记键 r14_network_recovery_applied：未置位时通过单次原子 commit
         * 恢复 1.0.8 已验证实际运行形态（allow_ipv6=false、tun_stack_mode="mips"）并置位
         * r14_network_recovery_applied=true 与 r13_hotfix_applied=true：
         * - 跨进程安全：:background 进程内 PreferenceProvider 与 TunService/BaseService 共用同一
         *   SharedPreferences("service") 与本锁；app 进程经 MultiProcessPreference 同步路由至
         *   :background 的 PreferenceProvider.onCreatePreference()。
         * - 幂等与不回写用户改动：校验 commit() 返回值，置位后永不再覆盖用户后续手动修改。
         */
        internal fun ensureR14RecoveryApplied(preferences: SharedPreferences) {
            if (r14RecoveryVerified) return
            synchronized(r14RecoveryLock) {
                if (r14RecoveryVerified) return
                if (!preferences.getBoolean(KEY_R14_RECOVERY_APPLIED, false)) {
                    val committed = preferences.edit()
                        .putBoolean(KEY_ALLOW_IPV6, false)
                        .putString(KEY_TUN_STACK_MODE, DEFAULT_TUN_STACK_MODE)
                        .putBoolean(KEY_R13_HOTFIX_APPLIED, true)
                        .putBoolean(KEY_R14_RECOVERY_APPLIED, true)
                        .commit()
                    if (!committed) return
                }
                r14RecoveryVerified = true
            }
        }
    }
}