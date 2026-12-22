package com.mangaviewer.app.data.repo

import com.mangaviewer.app.data.model.TagUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagIndexSuggestionsTest {

    @Test
    fun `suggestions filter by prefix ignoring case and sort by count desc`() {
        val tags = listOf(
            TagUi(id = 1, type = "tag", name = "futa small", count = 12),
            TagUi(id = 2, type = "tag", name = "Futanari", count = 98_000),
            TagUi(id = 3, type = "tag", name = "futakuchi", count = 3_200),
            TagUi(id = 4, type = "tag", name = "other", count = 999_999),
            TagUi(id = 5, type = "tag", name = "futanari", count = 98_000),
        )

        val result = filterTagSuggestions(tags, "fut", limit = 8)

        assertEquals(listOf(2L, 5L, 3L, 1L), result.map { it.id })
        assertEquals(98_000L, result.first().count)
    }

    @Test
    fun `suggestions respect limit and hide empty prefix`() {
        val tags = (1..12).map { index ->
            TagUi(id = index.toLong(), type = "tag", name = "tag-$index", count = 100L - index)
        }

        assertEquals(8, filterTagSuggestions(tags, "tag", limit = 8).size)
        assertTrue(filterTagSuggestions(tags, " ", limit = 8).isEmpty())
        assertTrue(filterTagSuggestions(tags, "none", limit = 8).isEmpty())
    }
}
