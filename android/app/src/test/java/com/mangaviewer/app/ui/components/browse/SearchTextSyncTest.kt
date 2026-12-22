package com.mangaviewer.app.ui.components.browse

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTextSyncTest {

    @Test
    fun `stale parent echo does not overwrite newer input`() {
        assertFalse(
            shouldApplyExternalSearchText(
                current = "language:chinese tag:futanari",
                incoming = "language:chinese tag:futan",
                sentTexts = listOf("language:chinese tag:futan", "language:chinese tag:futanari"),
            ),
        )
    }

    @Test
    fun `identical text is not reapplied`() {
        assertFalse(
            shouldApplyExternalSearchText(
                current = "language:chinese",
                incoming = "language:chinese",
                sentTexts = emptyList(),
            ),
        )
    }

    @Test
    fun `external clear or quick filter update is applied`() {
        assertTrue(
            shouldApplyExternalSearchText(
                current = "language:chinese",
                incoming = "",
                sentTexts = listOf("language:chinese"),
            ),
        )
        assertTrue(
            shouldApplyExternalSearchText(
                current = "language:",
                incoming = "language: tag:",
                sentTexts = listOf("language:"),
            ),
        )
    }
}
