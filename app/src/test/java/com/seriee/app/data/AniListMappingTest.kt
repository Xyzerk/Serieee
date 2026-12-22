package com.seriee.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AniListMappingTest {

    private fun media(extra: String = ""): JSONObject = JSONObject(
        """{"id": 1, "title": {"english": "X"}, "coverImage": {"large": "u"},
            "format": "TV", "popularity": 42, "averageScore": 87 $extra}"""
    )

    @Test
    fun `maps popularity score and format`() {
        val r = mapAniListMedia(media(), "")!!
        assertEquals(42, r.popularity)
        assertEquals(87, r.averageScore)
        assertEquals("TV", r.format)
    }

    @Test
    fun `missing chart fields default to zero and null`() {
        val r = mapAniListMedia(JSONObject("""{"id": 2, "title": {"romaji": "Y"}}"""), "")!!
        assertEquals(0, r.popularity)
        assertEquals(0, r.averageScore)
        assertEquals(null, r.format)
    }

    @Test
    fun `page info reports whether more pages exist`() {
        val json = JSONObject("""{"data":{"Page":{"pageInfo":{"hasNextPage":true},"media":[]}}}""")
        val (rows, hasNext) = parseAniListPageWithInfo(json, "")
        assertTrue(hasNext)
        assertTrue(rows.isEmpty())
    }

    @Test
    fun `missing page info means no next page`() {
        val json = JSONObject("""{"data":{"Page":{"media":[]}}}""")
        assertFalse(parseAniListPageWithInfo(json, "").second)
    }
}
