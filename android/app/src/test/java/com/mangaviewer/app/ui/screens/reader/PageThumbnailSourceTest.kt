package com.mangaviewer.app.ui.screens.reader

import com.mangaviewer.app.data.remote.dto.PageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageThumbnailSourceTest {

    @Test
    fun `page thumbnail paths preserve API thumbnail field`() {
        val thumbnails = pageThumbnailPaths(
            listOf(
                PageInfo(path = "galleries/1/1.webp", thumbnail = "galleries/1/1t.webp"),
                PageInfo(path = "galleries/1/2.webp", thumbnail = ""),
                PageInfo(path = "galleries/1/3.webp", thumbnail = null),
            ),
        )

        assertEquals(listOf("galleries/1/1t.webp", null, null), thumbnails)
    }

    @Test
    fun `online page uses API thumbnail path with thumbnail hosts`() {
        val source = pageThumbnailSource(
            pagePath = "galleries/4411656/1.webp",
            thumbnailPath = "galleries/4411656/1t.webp",
            local = false,
        )

        assertEquals("galleries/4411656/1t.webp", source.path)
        assertTrue(source.useThumbnailHosts)
    }

    @Test
    fun `missing thumbnail falls back to full page path with page hosts`() {
        val source = pageThumbnailSource(
            pagePath = "galleries/4411656/1.webp",
            thumbnailPath = "  ",
            local = false,
        )

        assertEquals("galleries/4411656/1.webp", source.path)
        assertFalse(source.useThumbnailHosts)
    }

    @Test
    fun `local page always uses the local path directly`() {
        val source = pageThumbnailSource(
            pagePath = "/storage/emulated/0/Nhviwer/1.webp",
            thumbnailPath = "galleries/4411656/1t.webp",
            local = true,
        )

        assertEquals("/storage/emulated/0/Nhviwer/1.webp", source.path)
        assertFalse(source.useThumbnailHosts)
    }
}
