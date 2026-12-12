package com.dalmeda.store.core.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TimeFormatTest {

    private val ist: ZoneId = ZoneId.of("Asia/Kolkata")
    private fun millis(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        LocalDateTime.of(y, mo, d, h, mi).atZone(ist).toInstant().toEpochMilli()

    // "Now" = 11 Dec 2026, 1:04 PM IST
    private val clock = FixedTimeProvider(millis(2026, 12, 11, 13, 4), ist)

    @Test fun absolute_formats() {
        val t = millis(2026, 12, 11, 16, 15)
        assertEquals("11 Dec 2026", TimeFormat.date(t, ist))
        assertEquals("4:15 PM", TimeFormat.time(t, ist))
        assertEquals("11 Dec 2026, 4:15 PM", TimeFormat.dateTime(t, ist))
    }

    @Test fun relative_labels() {
        assertEquals("Today, 9:30 AM", TimeFormat.relative(millis(2026, 12, 11, 9, 30), clock))
        assertEquals("Yesterday, 11:59 PM", TimeFormat.relative(millis(2026, 12, 10, 23, 59), clock))
        assertEquals("3 Dec, 11:40 AM", TimeFormat.relative(millis(2026, 12, 3, 11, 40), clock))
        assertEquals("3 Dec 2025", TimeFormat.relative(millis(2025, 12, 3, 11, 40), clock))
    }

    @Test fun today_uses_the_provider_zone() {
        // 11 Dec 00:30 IST is still 10 Dec in UTC; the ledger must use shop time.
        val earlyMorning = FixedTimeProvider(millis(2026, 12, 11, 0, 30), ist)
        assertEquals(java.time.LocalDate.of(2026, 12, 11), earlyMorning.today())
    }
}
