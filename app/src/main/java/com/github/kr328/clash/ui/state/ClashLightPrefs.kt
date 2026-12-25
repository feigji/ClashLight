package com.github.kr328.clash.ui.state

import android.content.Context
import com.github.kr328.clash.ui.theme.ClashAccent
import com.github.kr328.clash.ui.theme.ClashThemeMode

enum class SpeedUnit(val label: String) {
    Bytes("字节 (MB/s)"),
    Bits("比特 (Mbps)"),
}

enum class ProxyRowDensity(val label: String) {
    Standard("标准"),
    Compact("紧凑"),
}

class ClashLightPrefs(context: Context) {
    private val sp = context.getSharedPreferences("clashlight_ui", Context.MODE_PRIVATE)

    var accent: ClashAccent
        get() = runCatching {
            ClashAccent.valueOf(sp.getString(KEY_ACCENT, ClashAccent.Blue.name) ?: ClashAccent.Blue.name)
        }.getOrDefault(ClashAccent.Blue)
        set(value) {
            sp.edit().putString(KEY_ACCENT, value.name).apply()
        }

    var themeMode: ClashThemeMode
        get() = runCatching {
            ClashThemeMode.valueOf(sp.getString(KEY_THEME_MODE, ClashThemeMode.System.name) ?: ClashThemeMode.System.name)
        }.getOrDefault(ClashThemeMode.System)
        set(value) {
            sp.edit().putString(KEY_THEME_MODE, value.name).apply()
        }

    var pureBlackDark: Boolean
        get() = sp.getBoolean(KEY_PURE_BLACK, false)
        set(value) {
            sp.edit().putBoolean(KEY_PURE_BLACK, value).apply()
        }

    var speedUnit: SpeedUnit
        get() = runCatching {
            SpeedUnit.valueOf(sp.getString(KEY_SPEED_UNIT, SpeedUnit.Bits.name) ?: SpeedUnit.Bits.name)
        }.getOrDefault(SpeedUnit.Bits)
        set(value) {
            sp.edit().putString(KEY_SPEED_UNIT, value.name).apply()
        }

    var proxyRowDensity: ProxyRowDensity
        get() = runCatching {
            ProxyRowDensity.valueOf(
                sp.getString(KEY_PROXY_DENSITY, ProxyRowDensity.Standard.name) ?: ProxyRowDensity.Standard.name
            )
        }.getOrDefault(ProxyRowDensity.Standard)
        set(value) {
            sp.edit().putString(KEY_PROXY_DENSITY, value.name).apply()
        }

    var delayTestUrl: String
        get() = sp.getString(KEY_DELAY_TEST_URL, DEFAULT_DELAY_TEST_URL)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_DELAY_TEST_URL
        set(value) {
            val clean = value.trim().ifBlank { DEFAULT_DELAY_TEST_URL }
            sp.edit().putString(KEY_DELAY_TEST_URL, clean).apply()
        }

    var closeConnectionsOnSwitch: Boolean
        get() = sp.getBoolean(KEY_CLOSE_ON_SWITCH, true)
        set(value) {
            sp.edit().putBoolean(KEY_CLOSE_ON_SWITCH, value).apply()
        }

    /** Matches iOS ClashLogSettings.defaultRecording = false (ClashLogStore.swift:131-135). */
    var activityRecordingEnabled: Boolean
        get() = sp.getBoolean(KEY_ACTIVITY_RECORDING, false)
        set(value) {
            sp.edit().putBoolean(KEY_ACTIVITY_RECORDING, value).apply()
        }

    companion object {
        const val DEFAULT_DELAY_TEST_URL = "http://www.gstatic.com/generate_204"
        private const val KEY_ACCENT = "accent"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_PURE_BLACK = "pure_black_dark"
        private const val KEY_SPEED_UNIT = "speed_unit"
        private const val KEY_PROXY_DENSITY = "proxy_row_density"
        private const val KEY_DELAY_TEST_URL = "delay_test_url"
        private const val KEY_CLOSE_ON_SWITCH = "close_connections_on_switch"
        private const val KEY_ACTIVITY_RECORDING = "activity_recording_enabled"
    }
}
