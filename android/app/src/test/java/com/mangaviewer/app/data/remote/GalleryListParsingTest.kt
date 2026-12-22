package com.mangaviewer.app.data.remote

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryListParsingTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Test
    fun `page object with results is decoded`() {
        val result = parseGalleryListResponse(
            """
            {
              "result": [
                {
                  "id": 1,
                  "media_id": 123,
                  "thumbnail": "galleries/123/thumb.webp",
                  "num_pages": 10
                }
              ],
              "num_pages": 1,
              "per_page": 25,
              "total": 1
            }
            """.trimIndent(),
            json,
        )

        assertEquals(1, result.size)
        assertEquals(1L, result.single().id)
        assertEquals("galleries/123/thumb.webp", result.single().thumbnail)
    }

    @Test
    fun `page object with empty result returns empty list`() {
        val result = parseGalleryListResponse(
            """{"result":[],"num_pages":0,"per_page":25,"total":0}""",
            json,
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun `top-level array response is still supported`() {
        val result = parseGalleryListResponse(
            """[{"id":2,"media_id":456,"thumbnail":"galleries/456/thumb.webp","num_pages":4}]""",
            json,
        )

        assertEquals(1, result.size)
        assertEquals(2L, result.single().id)
    }

    @Test
    fun `empty top-level array is accepted`() {
        assertTrue(parseGalleryListResponse("[]", json).isEmpty())
    }

    @Test
    fun `object without result key is rejected`() {
        assertThrows(Exception::class.java) {
            parseGalleryListResponse("""{"error":"bad response"}""", json)
        }
    }

    @Test
    fun `object with non-array result is rejected`() {
        assertThrows(Exception::class.java) {
            parseGalleryListResponse("""{"result":null}""", json)
        }
    }

    @Test
    fun `malformed item and malformed JSON are rejected`() {
        assertThrows(Exception::class.java) {
            parseGalleryListResponse("""{"result":[{"id":"not-a-number"}]}""", json)
        }
        assertThrows(Exception::class.java) {
            parseGalleryListResponse("{broken", json)
        }
    }
}
