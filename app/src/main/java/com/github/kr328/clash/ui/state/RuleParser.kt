package com.github.kr328.clash.ui.state

data class ParsedRule(
    val type: String,
    val payload: String,
    val target: String,
    val raw: String,
)

data class RulesSummary(
    val schemeName: String = "原始配置",
    val rules: List<ParsedRule> = emptyList(),
    val ruleProviderCount: Int = 0,
    val topTargets: List<Pair<String, Int>> = emptyList(),
)

object RuleParser {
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

        val topTargets = rules
            .groupingBy { it.target }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        return RulesSummary(
            schemeName = schemeName,
            rules = rules,
            ruleProviderCount = ruleProviderCount,
            topTargets = topTargets,
        )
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
