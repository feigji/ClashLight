package com.github.kr328.clash.ui.state

import android.content.Context
import com.github.kr328.clash.ui.theme.ClashAccent

enum class SpeedUnit(val label: String) {
    Bytes("B/s (KB/s, MB/s)"),
    Bits("bps (Kbps, Mbps)"),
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

    var speedUnit: SpeedUnit
        get() = runCatching {
            SpeedUnit.valueOf(sp.getString(KEY_SPEED_UNIT, SpeedUnit.Bits.name) ?: SpeedUnit.Bits.name)
        }.getOrDefault(SpeedUnit.Bits)
        set(value) {
            sp.edit().putString(KEY_SPEED_UNIT, value.name).apply()
        }

    companion object {
        private const val KEY_ACCENT = "accent"
        private const val KEY_SPEED_UNIT = "speed_unit"
    }
}
