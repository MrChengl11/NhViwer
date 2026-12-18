package com.mangaviewer.app.data.remote

import java.net.URLEncoder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageProxyInterceptorTest {

    @Test
    fun `thumbnail candidates use reachable hosts and skip invalid tt hosts`() {
        val candidates = ImageProxyInterceptor.candidates(
            "galleries/4411656/thumb.webp",
            thumb = true,
        )

        assertEquals(
            listOf(
                "https://t4.nhentai.net/galleries/4411656/thumb.webp",
                "https://t3.nhentai.net/galleries/4411656/thumb.webp",
                "https://t2.nhentai.net/galleries/4411656/thumb.webp",
                "https://t1.nhentai.net/galleries/4411656/thumb.webp",
            ),
            candidates,
        )
    }

    @Test
    fun `full remote URL keeps its preferred host and is not prefixed twice`() {
        val candidates = ImageProxyInterceptor.candidates(
            "https://t3.nhentai.net/galleries/4411656/thumb.webp",
            thumb = true,
        )

        assertEquals(
            listOf(
                "https://t3.nhentai.net/galleries/4411656/thumb.webp",
                "https://t4.nhentai.net/galleries/4411656/thumb.webp",
                "https://t2.nhentai.net/galleries/4411656/thumb.webp",
                "https://t1.nhentai.net/galleries/4411656/thumb.webp",
            ),
            candidates,
        )
    }

    @Test
    fun `direct candidates fall back from t2 to remaining thumbnail hosts`() {
        val candidates = ImageProxyInterceptor.directCandidates(
            "https://t2.nhentai.net/galleries/4411656/thumb.webp",
        )

        assertEquals(
            listOf(
                "https://t2.nhentai.net/galleries/4411656/thumb.webp",
                "https://t4.nhentai.net/galleries/4411656/thumb.webp",
                "https://t3.nhentai.net/galleries/4411656/thumb.webp",
                "https://t1.nhentai.net/galleries/4411656/thumb.webp",
            ),
            candidates,
        )
    }

    @Test
    fun `reader candidates prefer i4 then keep remaining hosts as fallback`() {
        val candidates = ImageProxyInterceptor.candidates(
            "galleries/4411656/1.jpg",
            thumb = false,
        )

        assertEquals(
            listOf(
                "https://i4.nhentai.net/galleries/4411656/1.jpg",
                "https://i1.nhentai.net/galleries/4411656/1.jpg",
                "https://i3.nhentai.net/galleries/4411656/1.jpg",
                "https://i2.nhentai.net/galleries/4411656/1.jpg",
                "https://t4.nhentai.net/galleries/4411656/1.jpg",
                "https://t3.nhentai.net/galleries/4411656/1.jpg",
                "https://t2.nhentai.net/galleries/4411656/1.jpg",
                "https://t1.nhentai.net/galleries/4411656/1.jpg",
            ),
            candidates,
        )
    }

    @Test
    fun `direct reader host keeps existing caller-managed fallback`() {
        val raw = "https://i2.nhentai.net/galleries/4411656/1.webp"

        assertEquals(listOf(raw), ImageProxyInterceptor.directCandidates(raw))
    }

    @Test
    fun `proxy candidates rewrite every fallback host through img endpoint`() {
        val remote = "https://t1.nhentai.net/galleries/4411656/thumb.webp"
        val candidates = ImageProxyInterceptor.proxyCandidates(
            remote,
            "http://127.0.0.1:8787/",
        )

        assertEquals(4, candidates.size)
        assertEquals(
            "http://127.0.0.1:8787/img?url=" + URLEncoder.encode(remote, "UTF-8"),
            candidates.first(),
        )
        assertTrue(candidates[1].contains(URLEncoder.encode("https://t4.nhentai.net/", "UTF-8")))
    }

    @Test
    fun `legacy tt URL is normalized to reachable thumbnail hosts`() {
        val candidates = ImageProxyInterceptor.candidates(
            "https://tt1.nhentai.net/galleries/4411656/thumb.webp",
            thumb = true,
        )

        assertEquals("https://t4.nhentai.net/galleries/4411656/thumb.webp", candidates.first())
        assertEquals("https://t1.nhentai.net/galleries/4411656/thumb.webp", candidates.last())
    }

    @Test
    fun `stable disk cache key is shared across mirror hosts`() {
        val fromT4 = ImageProxyInterceptor.stableCacheKey(
            "https://t4.nhentai.net/galleries/4411656/thumb.webp",
        )
        val fromT2 = ImageProxyInterceptor.stableCacheKey(
            "https://t2.nhentai.net/galleries/4411656/thumb.webp",
        )

        assertEquals("nhentai-image:galleries/4411656/thumb.webp", fromT4)
        assertEquals(fromT4, fromT2)
        assertNotEquals(
            fromT4,
            ImageProxyInterceptor.stableCacheKey("https://t4.nhentai.net/galleries/4411656/1t.webp"),
        )
    }

    @Test
    fun `explicit refresh cache key always wins`() {
        assertEquals(
            "reader-refresh-7-0-123",
            ImageProxyInterceptor.diskCacheKey(
                "reader-refresh-7-0-123",
                "https://t4.nhentai.net/galleries/4411656/1.jpg",
            ),
        )
        assertNull(ImageProxyInterceptor.stableCacheKey("content://media/external/images/1"))
    }

    @Test
    fun `failover stops at first successful candidate`() = runTest {
        val attempted = mutableListOf<String>()
        val result = ImageProxyInterceptor.firstSuccessful(
            candidates = listOf("t1", "t2", "t3"),
            attempt = { candidate ->
                attempted += candidate
                "result-$candidate"
            },
            isSuccess = { it == "result-t2" },
        )

        assertEquals("result-t2", result)
        assertEquals(listOf("t1", "t2"), attempted)
    }

    @Test
    fun `local and already proxied URLs are not classified as remote images`() {
        assertFalse(ImageProxyInterceptor.isNhentaiImage("content://media/external/images/1"))
        assertFalse(ImageProxyInterceptor.isNhentaiImage("file:///storage/emulated/0/cover.webp"))
        assertFalse(
            ImageProxyInterceptor.isNhentaiImage(
                "http://127.0.0.1:8787/img?url=https%3A%2F%2Ft1.nhentai.net%2Fgalleries%2F1%2Fthumb.webp",
            ),
        )
        assertTrue(ImageProxyInterceptor.isNhentaiImage("https://t1.nhentai.net/galleries/1/thumb.webp"))
    }
}
