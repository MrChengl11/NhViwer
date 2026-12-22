package com.mangaviewer.app.ui.components.browse

import java.util.Locale

internal val SEARCH_TAG_TYPES = setOf(
    "tag",
    "language",
    "artist",
    "parody",
    "character",
    "group",
    "category",
)

internal data class AutocompleteTarget(
    val type: String,
    val prefix: String,
    val replaceStart: Int,
    val replaceEnd: Int,
)

/**
 * 只对末尾正在编辑的 token 触发补全；带尾随空白时不触发。
 * 整个查询只有一个裸词（无空格、无冒号）时，默认按 tag 类型补全。
 */
internal fun autocompleteTarget(query: String): AutocompleteTarget? {
    if (query.isEmpty() || query.last().isWhitespace()) return null

    var tokenStart = query.length
    while (tokenStart > 0 && !query[tokenStart - 1].isWhitespace()) {
        tokenStart--
    }
    val token = query.substring(tokenStart)
    if (token.isEmpty()) return null

    val colon = token.indexOf(':')
    if (colon >= 0) {
        val type = token.substring(0, colon).lowercase()
        val prefix = token.substring(colon + 1)
        if (type !in SEARCH_TAG_TYPES || prefix.isEmpty() || prefix.contains(':')) return null
        return AutocompleteTarget(
            type = type,
            prefix = prefix,
            replaceStart = tokenStart,
            replaceEnd = query.length,
        )
    }

    if (query.any { it.isWhitespace() } || ':' in query) return null
    return AutocompleteTarget(
        type = "tag",
        prefix = token,
        replaceStart = 0,
        replaceEnd = query.length,
    )
}

internal fun applyTagSuggestion(
    query: String,
    target: AutocompleteTarget,
    tagName: String,
): String {
    val name = tagName.trim()
    if (name.isEmpty()) return query
    val start = target.replaceStart.coerceIn(0, query.length)
    val end = target.replaceEnd.coerceIn(start, query.length)
    return query.replaceRange(start, end, "${target.type}:$name ")
}

/** 每次点击都追加一个新前缀；仅当末尾已经是完全相同的空前缀时不重复追加。 */
internal fun appendQuickFilterPrefix(query: String, prefix: String): String {
    val normalizedPrefix = prefix.trim()
    if (normalizedPrefix.isEmpty()) return query
    val current = query.trimEnd()
    if (current.isEmpty()) return normalizedPrefix
    val lastWhitespace = current.indexOfLast { it.isWhitespace() }
    val lastToken = if (lastWhitespace < 0) current else current.substring(lastWhitespace + 1)
    if (lastToken == normalizedPrefix) return current
    return "$current $normalizedPrefix"
}

internal fun compactTagCount(count: Long?): String {
    val value = count ?: return ""
    return when {
        value >= 1_000_000 -> compactDecimal(value / 1_000_000.0) + "m"
        value >= 1_000 -> compactDecimal(value / 1_000.0) + "k"
        else -> value.toString()
    }
}

private fun compactDecimal(value: Double): String =
    String.format(Locale.US, "%.1f", value).trimEnd('0').trimEnd('.')
