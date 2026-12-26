package com.github.kr328.clash.ui.state

import com.github.kr328.clash.core.model.ConfigurationOverride
import java.util.Locale

internal const val NON_LOOPBACK_SECRET_REQUIRED_MESSAGE =
    "非回环监听地址必须设置访问密钥 (Secret)"

/**
 * Returns true if [rawAddress] is blank (disabled) or targets a loopback interface
 * (127.0.0.0/8, localhost, ::1, or ::ffff:127.0.0.0/8). Non-loopback bindings such as
 * 0.0.0.0:9090, :9090, [::]:9090, or LAN IPs return false and require a non-empty secret.
 */
internal fun isLoopbackExternalController(rawAddress: String): Boolean {
    var s = rawAddress.trim()
    if (s.isEmpty()) return true
    val schemeIdx = s.indexOf("://")
    if (schemeIdx >= 0) {
        s = s.substring(schemeIdx + 3)
    }
    val slashIdx = s.indexOf('/')
    if (slashIdx >= 0) {
        s = s.substring(0, slashIdx)
    }
    if (s.isEmpty()) return false

    val host = when {
        s.startsWith("[") -> {
            val closeIdx = s.indexOf(']')
            if (closeIdx <= 1) return false
            s.substring(1, closeIdx)
        }
        s.startsWith(":") -> return false
        else -> {
            val firstColon = s.indexOf(':')
            val lastColon = s.lastIndexOf(':')
            when {
                firstColon < 0 -> s
                firstColon == lastColon -> s.substring(0, firstColon)
                else -> s
            }
        }
    }.trim().lowercase(Locale.US)

    if (host.isEmpty()) return false
    if (host == "localhost" || host == "localhost.") return true
    if (parseIpv4Octets(host)?.get(0) == 127) return true

    val ipv6 = host.substringBefore('%')
    val hextets = parseIpv6Hextets(ipv6) ?: return false
    val isStandardLoopback =
        hextets[0] == 0 && hextets[1] == 0 && hextets[2] == 0 && hextets[3] == 0 &&
            hextets[4] == 0 && hextets[5] == 0 && hextets[6] == 0 && hextets[7] == 1
    val isIpv4MappedLoopback =
        hextets[0] == 0 && hextets[1] == 0 && hextets[2] == 0 && hextets[3] == 0 &&
            hextets[4] == 0 && hextets[5] == 0xffff && (hextets[6] ushr 8) == 127
    return isStandardLoopback || isIpv4MappedLoopback
}

/**
 * Returns true if [externalController] is a non-empty non-loopback address while [secret] is
 * null or blank, which must be blocked or sanitized before persisting.
 */
internal fun requiresSecretForExternalController(
    externalController: String?,
    secret: String?,
): Boolean {
    val cleanController = externalController?.trim().orEmpty()
    if (cleanController.isEmpty()) return false
    if (isLoopbackExternalController(cleanController)) return false
    return secret.isNullOrBlank()
}

internal fun hasUnsafeExternalController(override: ConfigurationOverride): Boolean {
    return requiresSecretForExternalController(override.externalController, override.secret) ||
        requiresSecretForExternalController(override.externalControllerTLS, override.secret)
}

/**
 * Clears [ConfigurationOverride.externalController] and [ConfigurationOverride.externalControllerTLS]
 * in place when either binds a non-loopback address with an empty/blank secret. Returns true if cleared.
 */
internal fun clearUnsafeExternalControllerIfNeeded(override: ConfigurationOverride): Boolean {
    var cleared = false
    if (requiresSecretForExternalController(override.externalController, override.secret)) {
        override.externalController = null
        cleared = true
    }
    if (requiresSecretForExternalController(override.externalControllerTLS, override.secret)) {
        override.externalControllerTLS = null
        cleared = true
    }
    return cleared
}

private fun parseIpv4Octets(host: String): IntArray? {
    val parts = host.split('.')
    if (parts.size != 4) return null
    val out = IntArray(4)
    for (i in 0 until 4) {
        val p = parts[i]
        if (p.isEmpty() || p.length > 3 || !p.all(Char::isDigit)) return null
        val v = p.toIntOrNull() ?: return null
        if (v !in 0..255) return null
        out[i] = v
    }
    return out
}

private fun parseIpv6Hextets(raw: String): IntArray? {
    if (':' !in raw) return null
    val normalized = if ('.' in raw) {
        val lastColon = raw.lastIndexOf(':')
        if (lastColon < 0) return null
        val v4 = parseIpv4Octets(raw.substring(lastColon + 1)) ?: return null
        val hi = ((v4[0] shl 8) or v4[1]).toString(16)
        val lo = ((v4[2] shl 8) or v4[3]).toString(16)
        raw.substring(0, lastColon + 1) + "$hi:$lo"
    } else {
        raw
    }

    val chunks = normalized.split("::")
    if (chunks.size > 2) return null

    val groups: List<String> = if (chunks.size == 1) {
        val parts = chunks[0].split(':')
        if (parts.size != 8) return null
        parts
    } else {
        val left = if (chunks[0].isEmpty()) emptyList() else chunks[0].split(':')
        val right = if (chunks[1].isEmpty()) emptyList() else chunks[1].split(':')
        val missing = 8 - (left.size + right.size)
        if (missing < 1) return null
        left + List(missing) { "0" } + right
    }

    val out = IntArray(8)
    for (i in 0 until 8) {
        val g = groups[i]
        if (g.isEmpty() || g.length > 4) return null
        val v = g.toIntOrNull(16) ?: return null
        if (v !in 0..0xffff) return null
        out[i] = v
    }
    return out
}
