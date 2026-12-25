package com.github.kr328.clash.service.util

import android.net.Uri
import com.github.kr328.clash.service.store.ServiceStore
import java.util.UUID

/**
 * Subscription profile auto-naming policy aligned with iOS PanelName.swift & ProfileLabelPolicy:
 * - Adopts server-provided title (profile-title / content-disposition filename) when the user did not
 *   manually assign a custom name.
 * - Never overwrites a name that the user explicitly typed or renamed.
 * - Deduplicates collisions using iOS-compatible "Name(1)", "Name(2)" numbering.
 */
object ProfileNamePolicy {
    private val DEFAULT_PLACEHOLDERS = setOf(
        "",
        "新订阅配置",
        "新配置",
        "New Profile",
        "Profile",
        "Profile URL",
        "本地配置",
    )

    fun markAutoNamed(store: ServiceStore, uuid: UUID) {
        val key = uuid.toString()
        store.userNamedProfiles = store.userNamedProfiles - key
        store.autoNamedProfiles = store.autoNamedProfiles + key
    }

    fun markUserNamed(store: ServiceStore, uuid: UUID) {
        val key = uuid.toString()
        store.autoNamedProfiles = store.autoNamedProfiles - key
        store.userNamedProfiles = store.userNamedProfiles + key
    }

    fun clearPolicy(store: ServiceStore, uuid: UUID) {
        val key = uuid.toString()
        if (key in store.userNamedProfiles) {
            store.userNamedProfiles = store.userNamedProfiles - key
        }
        if (key in store.autoNamedProfiles) {
            store.autoNamedProfiles = store.autoNamedProfiles - key
        }
    }

    fun shouldAdoptSuggestedName(
        uuid: UUID,
        currentName: String,
        source: String,
        store: ServiceStore,
    ): Boolean {
        val key = uuid.toString()
        if (key in store.userNamedProfiles) return false
        if (key in store.autoNamedProfiles) return true
        return isGeneratedFallbackName(currentName, source)
    }

    fun isGeneratedFallbackName(name: String, source: String): Boolean {
        val base = withoutDeduplicationSuffix(name.trim())
        if (base in DEFAULT_PLACEHOLDERS) return true
        val host = runCatching { Uri.parse(source).host }.getOrNull()?.trim().orEmpty()
        if (host.isNotEmpty()) {
            if (base.equals(host, ignoreCase = true)) return true
            val strippedHost = host.removePrefix("www.")
            if (base.equals(strippedHost, ignoreCase = true)) return true
        }
        return false
    }

    fun withoutDeduplicationSuffix(label: String): String {
        if (!label.endsWith(")")) return label
        val open = label.lastIndexOf('(')
        if (open < 0 || open + 1 >= label.length - 1) return label
        val digits = label.substring(open + 1, label.length - 1)
        if (digits.isEmpty() || !digits.all { it.isDigit() }) return label
        return label.substring(0, open)
    }

    fun deduplicated(label: String, existing: Collection<String>): String {
        val taken = existing.toSet()
        var candidate = label.trim().take(80)
        if (candidate.isEmpty()) return label
        while (candidate in taken) {
            candidate = incrementCounter(candidate)
        }
        return candidate
    }

    private fun incrementCounter(label: String): String {
        if (label.endsWith(")")) {
            val open = label.lastIndexOf('(')
            if (open >= 0 && open + 1 < label.length - 1) {
                val number = label.substring(open + 1, label.length - 1).toIntOrNull()
                if (number != null && number < Int.MAX_VALUE) {
                    return "${label.substring(0, open)}(${number + 1})"
                }
            }
        }
        return "$label(1)"
    }
}
