package com.seriee.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchHistoryRulesTest {

    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun event(
        itemId: String = "a",
        season: Int = 1,
        episode: Int = 1,
        watchedAt: Long
    ) = WatchEvent(
        itemId = itemId,
        title = "Title",
        type = MediaType.Series,
        season = season,
        episode = episode,
        watchedAt = watchedAt
    )

    @Test
    fun emptyInputStaysEmpty() {
        assertTrue(WatchHistoryRules.trim(emptyList(), now).isEmpty())
    }

    @Test
    fun newestFirstOrdering() {
        val events = listOf(
            event(episode = 1, watchedAt = now - 2 * day),
            event(episode = 3, watchedAt = now),
            event(episode = 2, watchedAt = now - day)
        )

        assertEquals(listOf(3, 2, 1), WatchHistoryRules.trim(events, now).map { it.episode })
    }

    @Test
    fun capKeepsNewestEvents() {
        val events = (0 until 600).map { index ->
            event(episode = index, watchedAt = now - index * 1_000L)
        }

        val trimmed = WatchHistoryRules.trim(events, now)

        assertEquals(WatchHistoryRules.MAX_EVENTS, trimmed.size)
        assertEquals(now, trimmed.first().watchedAt)
        assertEquals(now - 499_000L, trimmed.last().watchedAt)
    }

    @Test
    fun eventsOlderThanRetentionAreDropped() {
        val events = listOf(
            event(episode = 1, watchedAt = now - 366 * day),
            event(episode = 2, watchedAt = now - 364 * day)
        )

        assertEquals(listOf(2), WatchHistoryRules.trim(events, now).map { it.episode })
    }

    @Test
    fun exactDuplicatesAreRemoved() {
        val events = listOf(
            event(episode = 5, watchedAt = now),
            event(episode = 5, watchedAt = now)
        )

        assertEquals(1, WatchHistoryRules.trim(events, now).size)
    }

    @Test
    fun groupByDay_duplicateTuplesYieldUniqueKeys() {
        val events = listOf(
            event(episode = 5, watchedAt = now),
            event(episode = 5, watchedAt = now),
            event(episode = 6, watchedAt = now)
        )
        val groups = WatchHistoryRules.groupByDay(events, java.time.ZoneId.of("UTC"))
        val keys = groups.flatMap { it.events }
            .map { "${it.itemId}-${it.season}-${it.episode}-${it.watchedAt}" }
        assertEquals(keys.size, keys.distinct().size)
        assertEquals(2, keys.size)
    }

    @Test
    fun groupByDay_emptyInputStaysEmpty() {
        assertTrue(WatchHistoryRules.groupByDay(emptyList(), java.time.ZoneId.of("UTC")).isEmpty())
    }

    @Test
    fun groupByDay_groupsAndOrdersNewestFirst() {
        val zone = java.time.ZoneId.of("UTC")
        // 1_800_000_000_000 ms is 2027-01-15T08:00:00Z; offsets stay inside distinct UTC days.
        val events = listOf(
            event(episode = 1, watchedAt = now - 2 * day),
            event(episode = 3, watchedAt = now),
            event(episode = 2, watchedAt = now - 3_600_000L),
            event(episode = 4, watchedAt = now - day)
        )
        val groups = WatchHistoryRules.groupByDay(events, zone)
        assertEquals(3, groups.size)
        assertEquals(
            listOf(
                java.time.LocalDate.of(2027, 1, 15),
                java.time.LocalDate.of(2027, 1, 14),
                java.time.LocalDate.of(2027, 1, 13)
            ),
            groups.map { it.date }
        )
        assertEquals(listOf(3, 2), groups.first().events.map { it.episode })
        assertEquals(listOf(4), groups[1].events.map { it.episode })
        assertEquals(listOf(1), groups[2].events.map { it.episode })
    }

    @Test
    fun groupByDay_usesTheGivenZoneForDayBoundaries() {
        // 2027-01-15T23:30:00Z is already 2027-01-16 in Asia/Jakarta (UTC+7).
        val lateUtc = now + 15 * 3_600_000L + 1_800_000L
        val events = listOf(event(episode = 1, watchedAt = lateUtc))
        val utc = WatchHistoryRules.groupByDay(events, java.time.ZoneId.of("UTC"))
        val jakarta = WatchHistoryRules.groupByDay(events, java.time.ZoneId.of("Asia/Jakarta"))
        assertEquals(java.time.LocalDate.of(2027, 1, 15), utc.single().date)
        assertEquals(java.time.LocalDate.of(2027, 1, 16), jakarta.single().date)
    }

    @Test
    fun groupByDay_giantTimestampIsSkippedInsteadOfHeadingTheList() {
        val events = listOf(
            event(episode = 1, watchedAt = Long.MAX_VALUE),
            event(episode = 2, watchedAt = now)
        )
        val groups = WatchHistoryRules.groupByDay(events, java.time.ZoneId.of("UTC"))
        assertEquals(listOf(2), groups.flatMap { it.events }.map { it.episode })
    }
}
