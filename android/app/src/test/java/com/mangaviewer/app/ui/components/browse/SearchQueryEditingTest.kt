package com.mangaviewer.app.ui.components.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchQueryEditingTest {

    @Test
    fun `typed token exposes type and prefix with replacement range`() {
        val query = "language:chinese tag:fu"
        val target = autocompleteTarget(query)

        assertEquals("tag", target?.type)
        assertEquals("fu", target?.prefix)
        assertEquals(query.indexOf("tag:"), target?.replaceStart)
        assertEquals(query.length, target?.replaceEnd)
    }

    @Test
    fun `single bare word defaults to tag autocomplete`() {
        val target = autocompleteTarget("futa")

        assertEquals("tag", target?.type)
        assertEquals("futa", target?.prefix)
        assertEquals(0, target?.replaceStart)
        assertEquals(4, target?.replaceEnd)
    }

    @Test
    fun `trailing whitespace empty prefix and unknown type do not trigger`() {
        assertNull(autocompleteTarget("tag:fu "))
        assertNull(autocompleteTarget("tag:"))
        assertNull(autocompleteTarget("unknown:fu"))
        assertNull(autocompleteTarget("language:chinese futa"))
    }

    @Test
    fun `suggestion replaces only the active token and appends trailing space`() {
        val query = "language:chinese tag:fu"
        val target = autocompleteTarget(query)!!

        assertEquals(
            "language:chinese tag:futanari ",
            applyTagSuggestion(query, target, "futanari"),
        )
    }

    @Test
    fun `bare suggestion replaces whole query`() {
        val target = autocompleteTarget("futa")!!

        assertEquals(
            "tag:futanari ",
            applyTagSuggestion("futa", target, "futanari"),
        )
    }

    @Test
    fun `quick filter prefixes append repeatedly except identical trailing prefix`() {
        assertEquals("tag:", appendQuickFilterPrefix("", "tag:"))
        assertEquals("tag:futanari tag:", appendQuickFilterPrefix("tag:futanari", "tag:"))
        assertEquals(
            "tag:futanari tag:",
            appendQuickFilterPrefix("tag:futanari tag:", "tag:"),
        )
        assertEquals(
            "tag:futanari tag:",
            appendQuickFilterPrefix("tag:futanari tag:   ", "tag:"),
        )
        assertEquals("language: tag:", appendQuickFilterPrefix("language:", "tag:"))
    }

    @Test
    fun `compact tag counts use readable suffix`() {
        assertEquals("999", compactTagCount(999))
        assertEquals("41.9k", compactTagCount(41_900))
        assertEquals("529k", compactTagCount(528_972))
        assertEquals("1.3m", compactTagCount(1_250_000))
    }
}
