package com.seriee.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SeasonalChartTest {

    private fun result(
        id: String,
        popularity: Int = 0,
        score: Int = 0,
        nextAirAt: Long? = null,
        releaseAt: Long? = null,
    ) = MetadataResult(
        source = "AniList", sourceId = id, title = id, posterUrl = "",
        description = "", tags = emptyList(), seasonEpisodeCounts = emptyList(),
        streamCandidates = emptyList(),
        popularity = popularity, averageScore = score,
        nextAirAt = nextAirAt, releaseAt = releaseAt
    )

    @Test
    fun `current season follows AniList boundaries`() {
        assertEquals(SeasonalSelection(AnimeSeason.WINTER, 2027), SeasonalSelection.current(LocalDate.of(2026, 12, 13)))
        assertEquals(SeasonalSelection(AnimeSeason.WINTER, 2026), SeasonalSelection.current(LocalDate.of(2026, 1, 15)))
        assertEquals(SeasonalSelection(AnimeSeason.SPRING, 2026), SeasonalSelection.current(LocalDate.of(2026, 4, 1)))
        assertEquals(SeasonalSelection(AnimeSeason.SUMMER, 2026), SeasonalSelection.current(LocalDate.of(2026, 7, 1)))
        assertEquals(SeasonalSelection(AnimeSeason.FALL, 2026), SeasonalSelection.current(LocalDate.of(2026, 10, 1)))
    }

    @Test
    fun `shifting crosses year boundaries both ways`() {
        val fall = SeasonalSelection(AnimeSeason.FALL, 2026)
        assertEquals(SeasonalSelection(AnimeSeason.WINTER, 2027), fall.shifted(1))
        assertEquals(SeasonalSelection(AnimeSeason.SUMMER, 2026), fall.shifted(-1))
        assertEquals(fall, fall.shifted(4).shifted(-4))
    }

    @Test
    fun `popularity sort is descending`() {
        val sorted = SeasonalSort.POPULARITY.sorted(
            listOf(result("a", popularity = 10), result("b", popularity = 99), result("c"))
        )
        assertEquals(listOf("b", "a", "c"), sorted.map { it.sourceId })
    }

    @Test
    fun `score sort sinks unrated and breaks ties by popularity`() {
        val sorted = SeasonalSort.SCORE.sorted(
            listOf(
                result("a", popularity = 500, score = 0),
                result("b", popularity = 10, score = 85),
                result("c", popularity = 50, score = 85),
                result("d", popularity = 1, score = 92),
            )
        )
        assertEquals(listOf("d", "c", "b", "a"), sorted.map { it.sourceId })
    }

    @Test
    fun `airing sort is soonest first with unknown times last`() {
        val now = 1_000_000L
        val sorted = SeasonalSort.AIRING.sorted(
            listOf(
                result("a", popularity = 999),
                result("b", nextAirAt = now + 2_000L),
                result("c", releaseAt = now + 1_000L),
                result("d", nextAirAt = now + 500L),
            ),
            nowMillis = now
        )
        assertEquals(listOf("d", "c", "b", "a"), sorted.map { it.sourceId })
    }

    @Test
    fun `airing sort sinks past releases below future episodes`() {
        val now = 1_000_000L
        val sorted = SeasonalSort.AIRING.sorted(
            listOf(
                result("old", popularity = 999, releaseAt = now - 500_000L),
                result("soon", popularity = 1, nextAirAt = now + 60_000L),
                result("past-next", popularity = 500, nextAirAt = now - 1_000L),
            ),
            nowMillis = now
        )
        assertEquals(listOf("soon", "old", "past-next"), sorted.map { it.sourceId })
    }

    @Test
    fun `series filter is TV only and excludes OVA ONA SPECIAL MUSIC`() {
        val tv = result("tv").copy(format = "TV")
        val tvShort = result("tvs").copy(format = "TV_SHORT")
        val ova = result("ova").copy(format = "OVA")
        val ona = result("ona").copy(format = "ONA")
        val special = result("sp").copy(format = "SPECIAL")
        val music = result("mu").copy(format = "MUSIC")
        val movie = result("mv").copy(format = "MOVIE", type = MediaType.Movie)
        val unknown = result("un")
        val all = listOf(tv, ova, movie, tvShort, ona, special, music, unknown)
        assertEquals(
            listOf("tv", "tvs", "un"),
            filterChartResults(all, ChartTypeFilter.SERIES, null).map { it.sourceId }
        )
        assertEquals(listOf("mv"), filterChartResults(all, ChartTypeFilter.MOVIE, null).map { it.sourceId })
        assertEquals(all, filterChartResults(all, ChartTypeFilter.ALL, null))
    }

    @Test
    fun `tag options are distinct sorted and filter case-insensitively`() {
        val items = listOf(
            result("a").copy(tags = listOf("Drama", "", "Action")),
            result("b").copy(tags = listOf("Action", "Drama")),
        )
        assertEquals(listOf("Action", "Drama"), chartTagOptions(items))
        assertEquals(listOf("a"), filterChartResults(
            listOf(result("a").copy(tags = listOf("Action")), result("b").copy(tags = listOf("Drama"))),
            ChartTypeFilter.ALL, "action"
        ).map { it.sourceId })
    }

    @Test
    fun `tag options stay stable while the grid is filtered`() {
        val all = listOf(
            result("a", popularity = 10).copy(tags = listOf("Action")),
            result("b", popularity = 9).copy(type = MediaType.Movie, tags = listOf("Drama")),
        )
        val (grid, options) = chartView(all, SeasonalSort.POPULARITY, ChartTypeFilter.MOVIE, "Drama")
        assertEquals(listOf("b"), grid.map { it.sourceId })
        assertEquals(listOf("Action", "Drama"), options)
    }

    @Test
    fun `merge chart pages dedupes overlap and keeps order`() {
        val page1 = listOf(result("a"), result("b"))
        val page2 = listOf(result("b"), result("c"), result("").copy(title = "blank"))
        assertEquals(listOf("a", "b", "c", ""), mergeChartPages(listOf(page1, page2)).map { it.sourceId })
        assertEquals(emptyList<MetadataResult>(), mergeChartPages(emptyList()))
    }

    @Test
    fun `score label formats out of ten only when rated`() {
        assertEquals("★ 8.4", chartScoreLabel(84))
        assertEquals(null, chartScoreLabel(0))
    }

    @Test
    fun `later page failure keeps earlier pages`() {
        val pages = collectChartPages(3) { page ->
            if (page == 1) listOf(result("a"), result("b")) to true
            else throw IllegalStateException("boom")
        }
        assertEquals(listOf("a", "b"), pages.map { it.sourceId })
    }

    @Test
    fun `first page failure propagates`() {
        assertThrows(IllegalStateException::class.java) {
            collectChartPages(3) { throw IllegalStateException("boom") }
        }
    }

    @Test
    fun `stale chart response is dropped after a season change`() {
        val winter = SeasonalSelection(AnimeSeason.WINTER, 2026)
        val spring = SeasonalSelection(AnimeSeason.SPRING, 2026)
        assertTrue(isCurrentChartResponse(winter, winter))
        assertFalse(isCurrentChartResponse(winter, spring))
    }

    @Test
    fun `stepping season clears the tag filter`() {
        val state = ChartQueryState(
            selection = SeasonalSelection(AnimeSeason.WINTER, 2026),
            sort = SeasonalSort.SCORE,
            type = ChartTypeFilter.MOVIE,
            tag = "Action"
        )
        val next = SeasonalSelection(AnimeSeason.SPRING, 2026)
        assertEquals(
            ChartQueryState(
                selection = next,
                sort = SeasonalSort.SCORE,
                type = ChartTypeFilter.MOVIE,
                tag = null
            ),
            state.steppedTo(next)
        )
    }

    @Test
    fun `empty page or last page stops the loop`() {
        var calls = 0
        val pages = collectChartPages(3) { page ->
            calls++
            when (page) {
                1 -> listOf(result("a")) to true
                else -> emptyList<MetadataResult>() to true
            }
        }
        assertEquals(listOf("a"), pages.map { it.sourceId })
        assertEquals(2, calls)
    }
}
