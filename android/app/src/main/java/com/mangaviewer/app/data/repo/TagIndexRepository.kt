package com.mangaviewer.app.data.repo

import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.model.TagUi
import com.mangaviewer.app.data.model.toUi
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * tag 字母索引。nhentai v2 的 /api/v2/tags/{type} 响应尾部自带 alphabet：
 *   {"#":[1,1],"A":[1,3],"B":[3,4], ... "Z":[40,40]}
 * 值为 [起始页, 结束页]（1 基、闭区间）；空桶在服务端可能返回 null。
 *
 * 取某字母的 tag = 拉该区间内所有页，再按名字首字母过滤（区间边界会混入相邻字母）。
 * 同一字母使用 Mutex 串行加载，取消中的调用会释放锁，等待方可以重新加载而不会死循环。
 */
class TagIndexRepository(private val container: AppContainer) {

    private class Index(val type: String) {
        @Volatile var alphabet: Map<String, List<Int>> = emptyMap()
        @Volatile var total: Int = 0
        @Volatile var alphabetLoaded: Boolean = false
        @Volatile var firstPage: List<TagUi>? = null
        val byLetter = ConcurrentHashMap<String, List<TagUi>>()
        val partialByLetter = ConcurrentHashMap<String, List<TagUi>>()
    }

    private val indexes = ConcurrentHashMap<String, Index>()
    private val alphabetLocks = ConcurrentHashMap<String, Mutex>()
    private val letterLocks = ConcurrentHashMap<String, Mutex>()
    private val partialLocks = ConcurrentHashMap<String, Mutex>()

    private suspend fun api() = container.api(container.settings.current().effectiveBase)

    private fun indexFor(type: String): Index =
        indexes.computeIfAbsent(type) { Index(it) }

    private fun alphabetLock(type: String): Mutex =
        alphabetLocks.computeIfAbsent(type) { Mutex() }

    private fun letterLock(type: String, letter: String): Mutex =
        letterLocks.computeIfAbsent("$type:$letter") { Mutex() }

    private fun partialLock(type: String, letter: String): Mutex =
        partialLocks.computeIfAbsent("$type:$letter") { Mutex() }

    /** 首次访问某类型时拉第一页，拿到 alphabet 与 total。 */
    private suspend fun loadAlphabetIfEmpty(type: String): Index {
        val idx = indexFor(type)
        if (idx.alphabetLoaded) return idx
        return alphabetLock(type).withLock {
            if (idx.alphabetLoaded) return@withLock idx
            val page = api().tags(type = type, page = 1, perPage = PER_PAGE, sort = "name")
            idx.firstPage = page.result.map { it.toUi() }
            idx.alphabet = page.alphabet.mapNotNull { (letter, range) ->
                range?.let { letter.uppercase() to it }
            }.toMap()
            idx.total = page.total ?: 0
            idx.alphabetLoaded = true
            idx
        }
    }

    suspend fun alphabet(type: String): Map<String, List<Int>> =
        loadAlphabetIfEmpty(type).alphabet

    suspend fun totalTags(type: String): Int = loadAlphabetIfEmpty(type).total

    /**
     * 取某字母下的全部 tag（按 count 降序，count 相同按名字升序）。
     * @param letter "#" 或 "A".."Z"（大小写不敏感）
     */
    suspend fun tagsForLetter(type: String, letter: String): List<TagUi> {
        val key = letter.uppercase()
        val idx = loadAlphabetIfEmpty(type)
        idx.byLetter[key]?.let { return it }

        return letterLock(type, key).withLock {
            idx.byLetter[key]?.let { return@withLock it }
            val range = idx.alphabet[key]
            if (range == null || range.size < 2) {
                idx.byLetter[key] = emptyList()
                return@withLock emptyList()
            }

            val from = range[0].coerceAtLeast(1)
            val to = range[1].coerceAtLeast(from)
            val collected = mutableListOf<TagUi>()
            for (pageNo in from..to) {
                val items = if (pageNo == 1 && idx.firstPage != null) {
                    idx.firstPage.orEmpty()
                } else {
                    api().tags(type = type, page = pageNo, perPage = PER_PAGE, sort = "name")
                        .result
                        .map { it.toUi() }
                }
                if (items.isEmpty()) break
                collected += items.filter { letterOf(it.name) == key }
            }

            val sorted = sortTags(collected)
            idx.byLetter[key] = sorted
            sorted
        }
    }

    /**
     * 自动补全：按首字母桶找候选，过滤前缀并按 count 降序取前 limit 条。
     * 字母桶过大（artist/character/group）时只读取该桶前几页并缓存，避免 12/min 限流下等待数分钟。
     */
    suspend fun suggest(
        type: String,
        prefix: String,
        limit: Int = DEFAULT_SUGGESTION_LIMIT,
    ): List<TagUi> {
        val normalizedType = type.trim().lowercase()
        val query = prefix.trim()
        if (normalizedType.isEmpty() || query.isEmpty() || limit <= 0) return emptyList()

        val idx = loadAlphabetIfEmpty(normalizedType)
        val letter = letterOf(query)
        val range = idx.alphabet[letter] ?: return emptyList()
        val pages = if (range.size >= 2) range[1] - range[0] + 1 else 0
        val source = if (pages <= AUTOCOMPLETE_FULL_BUCKET_PAGES) {
            tagsForLetter(normalizedType, letter)
        } else {
            partialLetterTags(normalizedType, idx, letter, range)
        }
        return filterTagSuggestions(source, query, limit)
    }

    private suspend fun partialLetterTags(
        type: String,
        idx: Index,
        letter: String,
        range: List<Int>,
    ): List<TagUi> {
        idx.partialByLetter[letter]?.let { return it }
        return partialLock(type, letter).withLock {
            idx.partialByLetter[letter]?.let { return@withLock it }
            val from = range.getOrNull(0)?.coerceAtLeast(1) ?: 1
            val to = (range.getOrNull(1) ?: from)
                .coerceAtLeast(from)
                .coerceAtMost(from + AUTOCOMPLETE_FULL_BUCKET_PAGES - 1)
            val collected = mutableListOf<TagUi>()
            for (pageNo in from..to) {
                val items = if (pageNo == 1 && idx.firstPage != null) {
                    idx.firstPage.orEmpty()
                } else {
                    api().tags(type = type, page = pageNo, perPage = PER_PAGE, sort = "name")
                        .result
                        .map { it.toUi() }
                }
                if (items.isEmpty()) break
                collected += items.filter { letterOf(it.name) == letter }
            }
            val sorted = collected
                .distinctBy { it.id }
                .sortedWith(
                    compareByDescending<TagUi> { it.count ?: -1L }
                        .thenBy { it.name.lowercase() },
                )
            idx.partialByLetter[letter] = sorted
            sorted
        }
    }

    /** 已缓存的字母列表（null 表示尚未加载）。 */
    fun cached(type: String, letter: String): List<TagUi>? =
        indexes[type]?.byLetter?.get(letter.uppercase())

    companion object {
        const val PER_PAGE = 100
        const val DEFAULT_SUGGESTION_LIMIT = 8
        private const val AUTOCOMPLETE_FULL_BUCKET_PAGES = 6

        /** nhentai 的字母表键：# A..Z */
        val LETTERS: List<String> = listOf("#") + ('A'..'Z').map { it.toString() }

        /** tag 名首字母；非 A-Z 归到 "#"。 */
        fun letterOf(name: String): String {
            val c = name.trim().firstOrNull() ?: return "#"
            val up = c.uppercaseChar()
            return if (up in 'A'..'Z') up.toString() else "#"
        }

        private fun sortTags(tags: List<TagUi>): List<TagUi> =
            tags.asSequence()
                .distinctBy { it.id }
                .sortedWith(
                    compareByDescending<TagUi> { it.count ?: -1L }
                        .thenBy { it.name.lowercase() },
                )
                .toList()
    }
}

/** 自动补全候选的纯过滤/排序逻辑，便于单测。 */
internal fun filterTagSuggestions(
    tags: List<TagUi>,
    prefix: String,
    limit: Int = TagIndexRepository.DEFAULT_SUGGESTION_LIMIT,
): List<TagUi> {
    val query = prefix.trim()
    if (query.isEmpty() || limit <= 0) return emptyList()
    return tags.asSequence()
        .filter { it.name.startsWith(query, ignoreCase = true) }
        .distinctBy { it.id }
        .sortedWith(
            compareByDescending<TagUi> { it.count ?: -1L }
                .thenBy { it.name.lowercase() },
        )
        .take(limit)
        .toList()
}
