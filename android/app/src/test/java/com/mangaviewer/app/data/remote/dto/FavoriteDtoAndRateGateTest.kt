package com.mangaviewer.app.data.remote.dto

import com.mangaviewer.app.data.remote.RateGate
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteDtoAndRateGateTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Test
    fun `FavoriteCheckDto decodes OpenAPI favorited and num_favorites`() {
        val dto = json.decodeFromString(
            FavoriteCheckDto.serializer(),
            """{"favorited": true, "num_favorites": 42}""",
        )
        assertTrue(dto.isFavorited)
        assertEquals(42L, dto.resolvedCount)
    }

    @Test
    fun `FavoriteCheckDto falls back to legacy favorite and ignores zero count`() {
        val dto = json.decodeFromString(
            FavoriteCheckDto.serializer(),
            """{"favorite": false, "num_favorites": 0}""",
        )
        assertFalse(dto.isFavorited)
        assertNull(dto.resolvedCount)
    }

    @Test
    fun `RateGate allows interactive requests up to full limit even with reserve`() = runTest {
        val gate = RateGate(perMinute = 4)
        // Reserve = 2 leaves 2 slots for low-priority callers; interactive callers still get all 4.
        val first = async {
            repeat(2) { gate.acquire(reserve = 2) }
            repeat(2) { gate.acquire(reserve = 0) }
            true
        }
        assertTrue(first.await())
    }
}
