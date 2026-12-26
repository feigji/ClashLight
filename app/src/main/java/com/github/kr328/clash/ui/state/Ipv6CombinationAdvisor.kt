package com.github.kr328.clash.ui.state

/**
 * Effective IPv6-related facts parsed from the active profile's YAML.
 * Any null field means the value could not be determined reliably (e.g., no active profile,
 * encrypted config, or dynamic YAML merge/anchor), in which case callers must not emit a
 * false-positive warning.
 */
data class ProfileIpv6Facts(
    val coreIpv6: Boolean?,
    val dnsEnable: Boolean?,
    val dnsIpv6: Boolean?,
)

enum class Ipv6MisconfigKind {
    /** VPN allowIpv6=true while core top-level ipv6=false -> IPv6 enters tunnel but core drops it. */
    TunnelWithoutCore,

    /** Core dns.ipv6=true (returns AAAA) while VPN allowIpv6=false -> IPv6 may bypass tunnel. */
    DnsAaaaWithoutTunnel,
}

data class Ipv6Warning(
    val kind: Ipv6MisconfigKind,
    val title: String,
    val message: String,
)

object Ipv6CombinationAdvisor {
    /**
     * Parses top-level `ipv6` and `dns.enable` / `dns.ipv6` from a plain Clash YAML text.
     * Matches mihomo DefaultRawConfig() defaults when plain YAML omits a key:
     * - top-level `ipv6` defaults to `true`
     * - `dns.enable` defaults to `false`
     * - `dns.ipv6` defaults to `false`
     * Returns all-null facts if [yamlText] is null/blank, age-encrypted, or uses anchors/merges
     * in a way that cannot be statically resolved with certainty.
     */
    fun parseProfileIpv6Facts(yamlText: String?): ProfileIpv6Facts {
        if (yamlText.isNullOrBlank()) return ProfileIpv6Facts(null, null, null)
        val normalizedYaml = yamlText.trimStart('\uFEFF')
        val trimmedHead = normalizedYaml.trimStart { it == '\uFEFF' || it.isWhitespace() }
        if (trimmedHead.isEmpty()) return ProfileIpv6Facts(null, null, null)
        if (
            trimmedHead.startsWith("-----BEGIN AGE ENCRYPTED FILE-----") ||
            trimmedHead.startsWith("age-encryption.org/")
        ) {
            return ProfileIpv6Facts(null, null, null)
        }

        var topIpv6: Boolean? = null
        var topIpv6Uncertain = false
        var dnsSeen = false
        var dnsEnable: Boolean? = null
        var dnsIpv6: Boolean? = null
        var dnsUncertain = false

        var inDns = false
        var dnsChildIndent = -1

        normalizedYaml.lineSequence().forEach { rawLine ->
            val clean = stripYamlComment(rawLine)
            val trimmed = clean.trim()
            if (trimmed.isEmpty()) return@forEach

            val indent = rawLine.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            if (indent == 0) {
                inDns = false
                dnsChildIndent = -1
                val colonIdx = trimmed.indexOf(':')
                if (colonIdx <= 0) return@forEach
                val key = trimmed.substring(0, colonIdx).trim().trim('\'', '"')
                val valuePart = trimmed.substring(colonIdx + 1).trim()
                when (key) {
                    "ipv6" -> {
                        val parsed = parseYamlBoolean(valuePart)
                        if (parsed != null) {
                            topIpv6 = parsed
                        } else {
                            topIpv6Uncertain = true
                        }
                    }
                    "dns" -> {
                        dnsSeen = true
                        if (valuePart.isEmpty()) {
                            inDns = true
                        } else if (valuePart.startsWith("{") && valuePart.endsWith("}")) {
                            val inline = parseInlineFlowMap(valuePart)
                            if (inline == null) {
                                dnsUncertain = true
                            } else {
                                if ("enable" in inline) {
                                    val b = parseYamlBoolean(inline["enable"].orEmpty())
                                    if (b != null) dnsEnable = b else dnsUncertain = true
                                }
                                if ("ipv6" in inline) {
                                    val b = parseYamlBoolean(inline["ipv6"].orEmpty())
                                    if (b != null) dnsIpv6 = b else dnsUncertain = true
                                }
                            }
                        } else {
                            // Alias such as `dns: *dns_anchor` or unexpected scalar
                            dnsUncertain = true
                        }
                    }
                }
                return@forEach
            }

            if (inDns) {
                if (dnsChildIndent == -1) {
                    dnsChildIndent = indent
                }
                if (indent == dnsChildIndent) {
                    if (trimmed.startsWith("<<:")) {
                        dnsUncertain = true
                        return@forEach
                    }
                    val colonIdx = trimmed.indexOf(':')
                    if (colonIdx <= 0) return@forEach
                    val key = trimmed.substring(0, colonIdx).trim().trim('\'', '"')
                    val valuePart = trimmed.substring(colonIdx + 1).trim()
                    when (key) {
                        "enable" -> {
                            val parsed = parseYamlBoolean(valuePart)
                            if (parsed != null) dnsEnable = parsed else dnsUncertain = true
                        }
                        "ipv6" -> {
                            val parsed = parseYamlBoolean(valuePart)
                            if (parsed != null) dnsIpv6 = parsed else dnsUncertain = true
                        }
                    }
                }
            }
        }

        val resolvedCoreIpv6 = when {
            topIpv6Uncertain -> null
            topIpv6 != null -> topIpv6
            else -> true // mihomo DefaultRawConfig().IPv6 = true
        }
        val resolvedDnsEnable = when {
            dnsUncertain -> null
            !dnsSeen -> false // mihomo DefaultRawConfig().DNS.Enable = false
            else -> dnsEnable ?: false
        }
        val resolvedDnsIpv6 = when {
            dnsUncertain -> null
            !dnsSeen -> false // mihomo DefaultRawConfig().DNS.IPv6 = false
            else -> dnsIpv6 ?: false
        }

        return ProfileIpv6Facts(
            coreIpv6 = resolvedCoreIpv6,
            dnsEnable = resolvedDnsEnable,
            dnsIpv6 = resolvedDnsIpv6,
        )
    }

    /**
     * Pure evaluation of IPv6 misconfiguration warnings from the three switches plus optional
     * active-profile facts for "follow config" (null) overrides.
     *
     * Rules:
     * 1. VPN allowIpv6 == true && effectiveCoreIpv6 == false -> TunnelWithoutCore (may break network)
     * 2. VPN allowIpv6 == false && effectiveDnsIpv6 == true -> DnsAaaaWithoutTunnel (may leak IPv6)
     *
     * When an override is null ("follow config") and [profileFacts] cannot determine the effective
     * value, that check is skipped rather than emitting a false positive.
     */
    fun evaluateWarnings(
        allowIpv6: Boolean,
        overrideCoreIpv6: Boolean?,
        overrideDnsEnable: Boolean?,
        overrideDnsIpv6: Boolean?,
        profileFacts: ProfileIpv6Facts?,
    ): List<Ipv6Warning> {
        val effectiveCoreIpv6: Boolean? = overrideCoreIpv6 ?: profileFacts?.coreIpv6

        // In Go process.go:patchDns, if after patchOverride cfg.DNS.Enable is false,
        // cfg.DNS is replaced with DefaultRawConfig().DNS (where DNS.IPv6 == false).
        val effectiveDnsEnable: Boolean? = overrideDnsEnable ?: profileFacts?.dnsEnable
        val effectiveDnsIpv6: Boolean? = when (effectiveDnsEnable) {
            true -> overrideDnsIpv6 ?: profileFacts?.dnsIpv6
            false -> false
            null -> null
        }

        val warnings = mutableListOf<Ipv6Warning>()

        if (allowIpv6 && effectiveCoreIpv6 == false) {
            warnings += Ipv6Warning(
                kind = Ipv6MisconfigKind.TunnelWithoutCore,
                title = "当前 IPv6 组合可能导致断网",
                message = "VPN 已开启「允许 IPv6」，但内核「IPv6 流量支持」当前为关闭：IPv6 流量会进入隧道却不被内核处理，容易导致网页打不开或连接超时。请按需调整，应用不会自动改动您的开关。",
            )
        }

        if (!allowIpv6 && effectiveDnsIpv6 == true) {
            warnings += Ipv6Warning(
                kind = Ipv6MisconfigKind.DnsAaaaWithoutTunnel,
                title = "当前 IPv6 DNS 组合可能导致泄漏",
                message = "DNS 已允许返回 IPv6 (AAAA) 地址，但 VPN 未开启「允许 IPv6」：解析出的 IPv6 地址不会进入隧道，可能绕过代理直连并造成泄漏。请按需调整，应用不会自动改动您的开关。",
            )
        }

        return warnings
    }

    private fun stripYamlComment(line: String): String {
        var inSingle = false
        var inDouble = false
        for (i in line.indices) {
            val c = line[i]
            when {
                c == '\'' && !inDouble -> inSingle = !inSingle
                c == '"' && !inSingle -> inDouble = !inDouble
                c == '#' && !inSingle && !inDouble -> {
                    if (i == 0 || line[i - 1].isWhitespace()) {
                        return line.substring(0, i)
                    }
                }
            }
        }
        return line
    }

    private fun parseYamlBoolean(raw: String): Boolean? {
        val v = raw.trim().trim('\'', '"').lowercase()
        return when (v) {
            "true", "yes", "on" -> true
            "false", "no", "off" -> false
            else -> null
        }
    }

    private fun parseInlineFlowMap(raw: String): Map<String, String>? {
        val inner = raw.removePrefix("{").removeSuffix("}").trim()
        if (inner.isEmpty()) return emptyMap()
        if (inner.contains('{') || inner.contains('[') || inner.contains('*')) return null
        val out = LinkedHashMap<String, String>()
        for (part in inner.split(',')) {
            val p = part.trim()
            if (p.isEmpty()) continue
            val colon = p.indexOf(':')
            if (colon <= 0) return null
            val k = p.substring(0, colon).trim().trim('\'', '"')
            val v = p.substring(colon + 1).trim()
            if (k == "<<") return null
            out[k] = v
        }
        return out
    }
}
