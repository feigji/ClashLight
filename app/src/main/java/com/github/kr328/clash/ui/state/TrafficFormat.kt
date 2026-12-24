package com.github.kr328.clash.ui.state

import java.util.Locale

object TrafficFormat {
    fun unpackUploadBytes(packed: Long): Long = unpackHalf(packed ushr 32)

    fun unpackDownloadBytes(packed: Long): Long = unpackHalf(packed and 0xFFFFFFFFL)

    private fun unpackHalf(half: Long): Long {
        val type = (half ushr 30) and 0x3L
        val data = half and 0x3FFFFFFFL
        return when (type) {
            0L -> data
            1L -> data * 1024L / 100L
            2L -> data * 1024L * 1024L / 100L
            3L -> data * 1024L * 1024L * 1024L / 100L
            else -> 0L
        }
    }

    fun formatSpeed(bytesPerSecond: Long, unit: SpeedUnit): String {
        val safe = bytesPerSecond.coerceAtLeast(0L)
        return when (unit) {
            SpeedUnit.Bits -> {
                val bits = safe * 8.0
                when {
                    bits >= 1_000_000_000.0 -> String.format(Locale.US, "%.2f Gbps", bits / 1_000_000_000.0)
                    bits >= 1_000_000.0 -> String.format(Locale.US, "%.1f Mbps", bits / 1_000_000.0)
                    bits >= 1_000.0 -> String.format(Locale.US, "%.0f Kbps", bits / 1_000.0)
                    else -> "0 Kbps"
                }
            }
            SpeedUnit.Bytes -> {
                val b = safe.toDouble()
                when {
                    b >= 1024.0 * 1024.0 * 1024.0 -> String.format(Locale.US, "%.2f GB/s", b / (1024.0 * 1024.0 * 1024.0))
                    b >= 1024.0 * 1024.0 -> String.format(Locale.US, "%.1f MB/s", b / (1024.0 * 1024.0))
                    b >= 1024.0 -> String.format(Locale.US, "%.1f KB/s", b / 1024.0)
                    else -> "$safe B/s"
                }
            }
        }
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        return when {
            safe >= 1024.0 * 1024.0 * 1024.0 -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
            safe >= 1024.0 * 1024.0 -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            safe >= 1024.0 -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            else -> "${bytes.coerceAtLeast(0L)} B"
        }
    }

    fun formatDuration(elapsedMillis: Long): String {
        if (elapsedMillis <= 0L) return "00:00:00"
        val totalSeconds = elapsedMillis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}
