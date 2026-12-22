package com.seriee.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The watch-history view derives "today" from the ticking clock via
 * [todayAt], so a frozen today/zone at first composition breaks these.
 */
class TodayAtTest {

    private fun millisAt(zone: ZoneId, date: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(date, LocalTime.of(hour, minute))
            .atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `today advances when now crosses local midnight`() {
        val jakarta = ZoneId.of("Asia/Jakarta")
        val day = LocalDate.of(2026, 12, 10)
        assertEquals(day, todayAt(millisAt(jakarta, day, 23, 59), jakarta))
        assertEquals(day.plusDays(1), todayAt(millisAt(jakarta, day.plusDays(1), 0, 1), jakarta))
    }

    @Test
    fun `same instant is a different today after a timezone change`() {
        val day = LocalDate.of(2026, 12, 10)
        // 01:00 on the 11th in Jakarta is 18:00 on the 10th in UTC.
        val instant = millisAt(ZoneId.of("Asia/Jakarta"), day.plusDays(1), 1)
        assertEquals(day.plusDays(1), todayAt(instant, ZoneId.of("Asia/Jakarta")))
        assertEquals(day, todayAt(instant, ZoneId.of("UTC")))
    }

    @Test
    fun `today follows the zone across a DST transition`() {
        val newYork = ZoneId.of("America/New_York")
        // Spring forward 2026: clocks jump 02:00 -> 03:00 on 8 March.
        val day = LocalDate.of(2026, 3, 8)
        assertEquals(day, todayAt(millisAt(newYork, day, 1, 59), newYork))
        assertEquals(day, todayAt(millisAt(newYork, day, 3, 0), newYork))
        assertEquals(day.plusDays(1), todayAt(millisAt(newYork, day.plusDays(1), 0, 1), newYork))
    }
}
