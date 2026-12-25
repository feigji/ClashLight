package com.github.kr328.clash.ui.state

import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.core.model.TunnelState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Sanitizes exported kernel logs and activity snapshots so subscription URLs, node URIs,
 * tokens, passwords, UUIDs, auth headers, and runtime secrets are never leaked.
 */
object LogRedactor {
    private val PROXY_URI_REGEX = Regex(
        """\b(vmess|vless|trojan|ss|ssr|hysteria|hysteria2|hy2|tuic|wireguard|wg|socks|socks5|snell|anytls)://[^\s"'<>]+""",
        RegexOption.IGNORE_CASE,
    )

    private val URL_USERINFO_REGEX = Regex(
        """((?:https?|wss?|socks5?)://)([^/\s:@"'<>]+):([^/\s@"'<>]+)@""",
        RegexOption.IGNORE_CASE,
    )

    private val URL_QUERY_REGEX = Regex(
        """((?:https?|wss?)://[^\s"'<>?#]+)\?[^\s"'<>#]+""",
        RegexOption.IGNORE_CASE,
    )

    private val SUBSCRIPTION_PATH_TOKEN_REGEX = Regex(
        """((?:https?|wss?)://[^/\s"'<>?#]+/(?:api/v\d+/client/subscribe|sub|subscribe|link|download|clash|profile|config)/)([A-Za-z0-9._~%+-]{8,})""",
        RegexOption.IGNORE_CASE,
    )

    private val AUTH_HEADER_REGEX = Regex(
        """\b(Authorization|Proxy-Authorization|Cookie|Set-Cookie|X-Api-Key|X-Auth-Token)\s*([:=])\s*([^\r\n,;]+)""",
        RegexOption.IGNORE_CASE,
    )

    private val BEARER_BASIC_REGEX = Regex(
        """\b(Bearer|Basic)\s+[A-Za-z0-9._~+/=-]{6,}""",
        RegexOption.IGNORE_CASE,
    )

    private val SENSITIVE_KV_REGEX = Regex(
        """("?(?:password|passwd|pwd|secret|token|access_token|refresh_token|api_key|apikey|auth[_-]?key|auth|authorization|uuid|private[_-]?key|public[_-]?key|preshared[_-]?key|psk|server[_-]?key|age[_-]?secret[_-]?key|short[_-]?id|passphrase|credential|obfs[_-]?password|sni[_-]?key)"?\s*[:=]\s*)(?:"[^"\r\n]*"|'[^'\r\n]*'|[^\s,;}\]\r\n]+)""",
        RegexOption.IGNORE_CASE,
    )

    private val AGE_SECRET_KEY_REGEX = Regex(
        """\bAGE-SECRET-KEY-(?:PQ-)?[0-9A-Za-z]{16,}\b""",
        RegexOption.IGNORE_CASE,
    )

    private val UUID_REGEX = Regex(
        """\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\b""",
    )

    fun redact(
        raw: String,
        extraSecrets: Collection<String> = emptyList(),
    ): String {
        if (raw.isEmpty()) return raw
        var out = raw

        // 1. Defense-in-depth: mask known runtime secrets / subscription URLs first
        extraSecrets
            .asSequence()
            .map { it.trim() }
            .filter { it.length >= 4 }
            .sortedByDescending { it.length }
            .distinct()
            .forEach { secret ->
                if (out.contains(secret)) {
                    out = out.replace(secret, "***")
                }
            }

        // 2. Proxy node share URIs (vmess/vless/trojan/ss/hy2/tuic/...)
        out = PROXY_URI_REGEX.replace(out) { m -> "${m.groupValues[1]}://***" }

        // 3. Embedded credentials in URLs (http://user:pass@host)
        out = URL_USERINFO_REGEX.replace(out) { m -> "${m.groupValues[1]}***@" }

        // 4. Query strings in HTTP(S)/WS(S) URLs (subscription tokens / query params)
        out = URL_QUERY_REGEX.replace(out) { m -> "${m.groupValues[1]}?***" }

        // 5. Subscription endpoint path tokens (/subscribe/<token>, /link/<token>, ...)
        out = SUBSCRIPTION_PATH_TOKEN_REGEX.replace(out) { m -> "${m.groupValues[1]}***" }

        // 6. Auth/Cookie/API-Key HTTP headers
        out = AUTH_HEADER_REGEX.replace(out) { m -> "${m.groupValues[1]}${m.groupValues[2]} ***" }

        // 7. Bearer / Basic tokens
        out = BEARER_BASIC_REGEX.replace(out) { m -> "${m.groupValues[1]} ***" }

        // 8. Key-value secret fields (password/uuid/token/secret/psk/private-key/auth-key/short-id/...)
        out = SENSITIVE_KV_REGEX.replace(out) { m -> "${m.groupValues[1]}***" }

        // 9. Bare age secret keys (AGE-SECRET-KEY-1... / AGE-SECRET-KEY-PQ-1...)
        out = AGE_SECRET_KEY_REGEX.replace(out, "AGE-SECRET-KEY-***")

        // 10. Standalone UUID strings
        out = UUID_REGEX.replace(out, "***-UUID-***")

        return out
    }

    /** Matches iOS LogExportName.current (LogsView.swift:217-222): clash-logs-yyyy-MM-dd-HHmm.log */
    fun suggestedFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US)
        return "clash-logs-${fmt.format(Date(nowMillis))}.log"
    }

    fun buildExportText(
        appVersion: String,
        coreVersion: String,
        outboundMode: TunnelState.Mode,
        kernelLogLevel: LogMessage.Level?,
        logRecordingEnabled: Boolean,
        logRetentionDays: Int = 7,
        liveLogs: List<LogMessage>,
        connections: List<CoreConnectionItem>,
        requestHistory: List<CoreRequestHistoryItem>,
        extraSecrets: Collection<String> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val headerTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US)
        val lineTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        val sb = StringBuilder(4096)

        sb.appendLine("# Clash Light Diagnostic Log Export (Redacted)")
        sb.appendLine("exported_at: ${headerTimeFmt.format(Date(nowMillis))}")
        sb.appendLine("app_version: $appVersion")
        sb.appendLine("core_version: $coreVersion")
        sb.appendLine("outbound_mode: ${outboundMode.name}")
        sb.appendLine("kernel_log_level: ${kernelLogLevel?.name ?: "FollowProfile"}")
        sb.appendLine("log_recording: $logRecordingEnabled")
        sb.appendLine("log_retention_days: $logRetentionDays")
        sb.appendLine("kernel_log_entries: ${liveLogs.size}")
        sb.appendLine("active_connections: ${connections.size}")
        sb.appendLine("request_history_entries: ${requestHistory.size}")
        sb.appendLine()

        sb.appendLine("=== KERNEL LOGS ===")
        if (liveLogs.isEmpty()) {
            sb.appendLine("(no kernel logs captured in current session)")
        } else {
            for (log in liveLogs) {
                val ts = lineTimeFmt.format(log.time)
                val safeMsg = redact(log.message, extraSecrets)
                sb.appendLine("[$ts] [${log.level.name.uppercase()}] $safeMsg")
            }
        }
        sb.appendLine()

        sb.appendLine("=== ACTIVITY SNAPSHOT (ACTIVE CONNECTIONS) ===")
        if (connections.isEmpty()) {
            sb.appendLine("(none)")
        } else {
            for (conn in connections) {
                sb.appendLine(formatConnectionLine(conn, isActive = true, closedAtMillis = null, lineTimeFmt, extraSecrets))
            }
        }
        sb.appendLine()

        sb.appendLine("=== ACTIVITY SNAPSHOT (REQUEST HISTORY) ===")
        if (requestHistory.isEmpty()) {
            sb.appendLine("(none)")
        } else {
            for (req in requestHistory) {
                sb.appendLine(
                    formatConnectionLine(
                        conn = req.connection,
                        isActive = req.isActive,
                        closedAtMillis = req.closedAtMillis,
                        timeFmt = lineTimeFmt,
                        extraSecrets = extraSecrets,
                    )
                )
            }
        }

        return sb.toString()
    }

    private fun formatConnectionLine(
        conn: CoreConnectionItem,
        isActive: Boolean,
        closedAtMillis: Long?,
        timeFmt: SimpleDateFormat,
        extraSecrets: Collection<String>,
    ): String {
        val status = if (isActive) {
            "ACTIVE"
        } else {
            val closed = closedAtMillis?.let { timeFmt.format(Date(it)) } ?: "CLOSED"
            "CLOSED@$closed"
        }
        val target = conn.host.ifBlank { conn.dstIP }.ifBlank { "-" }
        val port = if (conn.dstPort > 0) ":${conn.dstPort}" else ""
        val chain = conn.chains.asReversed().joinToString(" -> ").ifBlank { "DIRECT" }
        val ruleText = listOf(conn.rule, conn.rulePayload).filter { it.isNotBlank() }.joinToString(":")
            .ifBlank { "-" }
        val line = "[$status] ${conn.network.uppercase()}/${conn.type} $target$port | rule=$ruleText | chain=$chain | down=${conn.download}B up=${conn.upload}B"
        return redact(line, extraSecrets)
    }
}
