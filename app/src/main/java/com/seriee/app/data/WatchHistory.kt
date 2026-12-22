package com.seriee.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * A compact log of explicit watch actions.
 *
 * [title] and [type] are snapshots so the timeline survives a rename or a
 * delete. When the item still exists the UI shows its current title; the
 * snapshot is only the fallback.
 */
data class WatchEvent(
    val itemId: String,
    val title: String,
    val type: MediaType,
    val season: Int,
    val episode: Int,
    /** Episodes covered by this action: 1 for a normal +, the delta for a jump. */
    val count: Int = 1,
    val watchedAt: Long
)

/** One local day of watch history: the date plus its events, newest first. */
data class WatchDayGroup(
    val date: LocalDate,
    val events: List<WatchEvent>
)

/** Caps and retention for [WatchEvent] storage. Pure so it is JVM-testable. */
object WatchHistoryRules {
    const val MAX_EVENTS = 500
    const val RETENTION_DAYS = 365

    /**
     * Drops duplicate (item, season, episode, watchedAt) tuples, keeping the
     * first occurrence. Stored history from an older version or an edited
     * backup can carry duplicates into the UI, where the tuple doubles as the
     * LazyColumn key - a duplicate key crashes the full history view.
     */
    fun dedupe(events: List<WatchEvent>): List<WatchEvent> =
        events.distinctBy { listOf(it.itemId, it.season, it.episode, it.watchedAt) }

    /**
     * Groups [events] by local day in [zone] for the full history view:
     * newest day first, newest event first inside each day. The input does
     * not need to be pre-sorted.
     */
    fun groupByDay(
        events: List<WatchEvent>,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<WatchDayGroup> = dedupe(events)
        .sortedByDescending { it.watchedAt }
        // Defence in depth: an event already in memory with an absurd
        // timestamp (Long.MAX_VALUE lands in year 292278994 - no throw,
        // just nonsense) degrades to "not shown" instead of heading the list.
        .mapNotNull { event ->
            runCatching {
                Instant.ofEpochMilli(event.watchedAt).atZone(zone).toLocalDate()
            }.getOrNull()
                ?.takeIf { date -> date.year in 1..9999 }
                ?.let { date -> date to event }
        }
        .groupBy({ it.first }, { it.second })
        .entries
        .sortedByDescending { it.key }
        .map { (date, dayEvents) -> WatchDayGroup(date, dayEvents) }

    fun trim(events: List<WatchEvent>, now: Long = System.currentTimeMillis()): List<WatchEvent> {
        val cutoff = now - RETENTION_DAYS * 86_400_000L
        return events
            .filter { it.watchedAt >= cutoff }
            .sortedByDescending { it.watchedAt }
            .distinctBy { it.itemId to (it.season to (it.episode to it.watchedAt)) }
            .take(MAX_EVENTS)
    }

    /** Appends an event and applies the usual trim/retention rules. */
    fun append(
        events: List<WatchEvent>,
        event: WatchEvent,
        now: Long = System.currentTimeMillis(),
    ): List<WatchEvent> = trim(events + event, now)
}
