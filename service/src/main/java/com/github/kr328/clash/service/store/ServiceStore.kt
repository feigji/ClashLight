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
        ensureR13HotfixApplied(preferences)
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

    companion object {
        private const val KEY_ALLOW_IPV6 = "allow_ipv6"
        private const val KEY_TUN_STACK_MODE = "tun_stack_mode"
        private const val KEY_R13_HOTFIX_APPLIED = "r13_hotfix_applied"
        private const val DEFAULT_TUN_STACK_MODE = "mips"

        private val r13HotfixLock = Any()

        @Volatile
        private var r13HotfixVerified = false

        /**
         * R13 紧急热修复一次性迁移（v1.1.0 / 211050）：
         *
         * R12（v1.0.9）真机故障根因：
         * 1. R12 误判 "mips" 不被内核识别会回退 system，将 tun_stack_mode 默认值从 "mips" 改为
         *    "system"。实际上 core constant/tun.go 的 StackTypeMapping 包含 "mips" -> TunMips，
         *    "mips" 是此前稳定运行的合法协议栈；切换为 "system" 属于真实运行时变更，导致 UDP/QUIC
         *    转发异常（如 TikTok 评论加载失败、Google 搜索无响应）。
         * 2. R12 将 allow_ipv6 默认值从 false 改为 true。既有用户若曾在旧覆写页持久化顶层
         *    ipv6: false，会导致 TUN 接管 IPv6 而内核拒绝转发形成黑洞；且排障期间手动拨动开关后
         *    allow_ipv6 已被显式落盘为 true，仅改回 defaultValue 无法恢复。
         *
         * 本迁移在 r13_hotfix_applied 未置位时，以单次原子 commit 强制恢复 allow_ipv6=false、
         * tun_stack_mode="mips" 并置位 r13_hotfix_applied=true：
         * - 跨进程安全：:background 经 PreferenceProvider 与直读共用同一 SharedPreferences 及本锁，
         *   app 进程经 MultiProcessPreference 同步路由至 :background 的 PreferenceProvider。
         * - 幂等：重复实例化仅在首次校验，置位后不再覆盖用户后续手动修改。
         */
        internal fun ensureR13HotfixApplied(preferences: SharedPreferences) {
            if (r13HotfixVerified) return
            synchronized(r13HotfixLock) {
                if (r13HotfixVerified) return
                if (!preferences.getBoolean(KEY_R13_HOTFIX_APPLIED, false)) {
                    val committed = preferences.edit()
                        .putBoolean(KEY_ALLOW_IPV6, false)
                        .putString(KEY_TUN_STACK_MODE, DEFAULT_TUN_STACK_MODE)
                        .putBoolean(KEY_R13_HOTFIX_APPLIED, true)
                        .commit()
                    if (!committed) return
                }
                r13HotfixVerified = true
            }
        }
    }
}