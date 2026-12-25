package com.github.kr328.clash.ui.state

import kotlinx.serialization.Serializable

data class ParsedRule(
    val type: String,
    val payload: String,
    val target: String,
    val raw: String,
    val hitCount: Long = 0L,
    val size: Int = -1,
    val disabled: Boolean = false,
) {
    val isMatchFallback: Boolean
        get() = type.equals("MATCH", ignoreCase = true) || type.equals("FINAL", ignoreCase = true)
}

data class RulesSummary(
    val schemeName: String = "原始配置",
    val rules: List<ParsedRule> = emptyList(),
    val ruleProviderCount: Int = 0,
    val topTargets: List<Pair<String, Int>> = emptyList(),
    val targetBuckets: List<Pair<String, Int>> = emptyList(),
    val fallbackRule: ParsedRule? = null,
    val isLiveFromCore: Boolean = false,
)

@Serializable
data class CoreRuntimeRuleDto(
    val index: Int = 0,
    val type: String = "",
    val payload: String = "",
    val proxy: String = "",
    val size: Int = -1,
    val hitCount: Long = 0L,
    val disabled: Boolean = false,
)

object RuleParser {
    fun buildSummary(
        rules: List<ParsedRule>,
        ruleProviderCount: Int,
        schemeName: String = "原始配置",
        isLiveFromCore: Boolean = false,
    ): RulesSummary {
        val fallback = rules.lastOrNull { it.isMatchFallback }
        val nonFallback = rules.filterNot { it.isMatchFallback }
        val buckets = nonFallback
            .filter { it.target.isNotBlank() }
            .groupingBy { it.target }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        return RulesSummary(
            schemeName = schemeName,
            rules = rules,
            ruleProviderCount = ruleProviderCount,
            topTargets = buckets.take(5),
            targetBuckets = buckets,
            fallbackRule = fallback,
            isLiveFromCore = isLiveFromCore,
        )
    }

    fun fromCoreRules(
        dtoList: List<CoreRuntimeRuleDto>,
        ruleProviderCount: Int,
        schemeName: String = "原始配置",
    ): RulesSummary {
        val mapped = dtoList.map { r ->
            val raw = if (r.payload.isNotBlank()) "${r.type},${r.payload},${r.proxy}" else "${r.type},${r.proxy}"
            ParsedRule(
                type = r.type,
                payload = r.payload,
                target = r.proxy,
                raw = raw,
                hitCount = r.hitCount,
                size = r.size,
                disabled = r.disabled,
            )
        }
        return buildSummary(
            rules = mapped,
            ruleProviderCount = ruleProviderCount,
            schemeName = schemeName,
            isLiveFromCore = true,
        )
    }

    fun parseYaml(yamlText: String, schemeName: String = "原始配置"): RulesSummary {
        val rules = mutableListOf<ParsedRule>()
        var ruleProviderCount = 0
        var section: String? = null
        var providerIndent = -1

        yamlText.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach

            val indent = rawLine.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            if (indent == 0) {
                section = when {
                    trimmed.startsWith("rules:") -> "rules"
                    trimmed.startsWith("rule-providers:") -> {
                        providerIndent = -1
                        "rule-providers"
                    }
                    else -> null
                }
                return@forEach
            }

            when (section) {
                "rules" -> {
                    if (trimmed.startsWith("-")) {
                        val content = trimmed.removePrefix("-")
                            .trim()
                            .trim('\'', '"')
                            .substringBefore(" #")
                            .trim()
                        if (content.isNotEmpty()) {
                            rules.add(parseRuleLine(content))
                        }
                    }
                }
                "rule-providers" -> {
                    if (providerIndent == -1 && trimmed.endsWith(":")) {
                        providerIndent = indent
                    }
                    if (indent == providerIndent && trimmed.endsWith(":") && !trimmed.startsWith("-")) {
                        ruleProviderCount++
                    }
                }
            }
        }

        return buildSummary(
            rules = rules,
            ruleProviderCount = ruleProviderCount,
            schemeName = schemeName,
            isLiveFromCore = false,
        )
    }

    /** Lightweight count of declared nodes under `proxies:` in a Clash YAML file. */
    fun countYamlProxies(yamlText: String): Int {
        var inProxies = false
        var itemIndent = -1
        var count = 0
        yamlText.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
            val indent = rawLine.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            if (indent == 0) {
                inProxies = trimmed.startsWith("proxies:")
                itemIndent = -1
                return@forEach
            }
            if (inProxies && trimmed.startsWith("-")) {
                if (itemIndent == -1) itemIndent = indent
                if (indent == itemIndent) count++
            }
        }
        return count
    }

    /** Localized Chinese rule type label matching iOS ConfigurationRuleWords. */
    fun localizeRuleType(type: String): String = when (type.uppercase()) {
        "DOMAIN" -> "域名完全匹配"
        "DOMAIN-SUFFIX" -> "域名后缀"
        "DOMAIN-KEYWORD" -> "域名关键词"
        "DOMAIN-REGEX" -> "域名正则"
        "GEOSITE" -> "GeoSite"
        "GEOIP" -> "GeoIP"
        "IP-CIDR", "IP-CIDR6" -> "IP 段"
        "SRC-IP-CIDR" -> "来源 IP 段"
        "IP-ASN" -> "IP ASN"
        "DST-PORT" -> "目标端口"
        "SRC-PORT" -> "来源端口"
        "PROCESS-NAME" -> "进程名称"
        "PROCESS-PATH" -> "进程路径"
        "RULE-SET" -> "规则集"
        "AND", "OR", "NOT" -> "逻辑规则 ($type)"
        "MATCH", "FINAL" -> "其余所有流量"
        else -> type
    }

    private fun parseRuleLine(line: String): ParsedRule {
        val parts = line.split(",").map { it.trim() }
        return when {
            parts.size >= 3 -> ParsedRule(
                type = parts[0],
                payload = parts[1],
                target = parts[2],
                raw = line,
            )
            parts.size == 2 -> ParsedRule(
                type = parts[0],
                payload = "",
                target = parts[1],
                raw = line,
            )
            else -> ParsedRule(
                type = "RULE",
                payload = line,
                target = "",
                raw = line,
            )
        }
    }
}
