package com.dalmeda.store.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Single source of "now" for the whole app. Transactions are stamped through
 * this so tests can use a fixed clock and every record uses the same zone.
 */
interface TimeProvider {
    fun nowMillis(): Long
    fun zone(): ZoneId
    fun today(): LocalDate = Instant.ofEpochMilli(nowMillis()).atZone(zone()).toLocalDate()
}

object SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}

class FixedTimeProvider(private val millis: Long, private val zoneId: ZoneId) : TimeProvider {
    override fun nowMillis(): Long = millis
    override fun zone(): ZoneId = zoneId
}

/** Display formatting for dates and times shown in the ledger. */
object TimeFormat {
    private val locale: Locale = Locale.forLanguageTag("en-IN")
    private val dateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", locale)
    private val dayMonthFmt = DateTimeFormatter.ofPattern("d MMM", locale)

    fun date(epochMillis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).format(dateFmt)

    fun time(epochMillis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).format(timeFmt).uppercase(locale)

    fun dateTime(epochMillis: Long, zone: ZoneId): String =
        "${date(epochMillis, zone)}, ${time(epochMillis, zone)}"

    /**
     * Short label for lists: "Today, 4:15 PM", "Yesterday, 9:02 AM",
     * "3 Dec, 11:40 AM" (this year) or "3 Dec 2025" (older).
     */
    fun relative(epochMillis: Long, time: TimeProvider): String {
        val zone = time.zone()
        val then = Instant.ofEpochMilli(epochMillis).atZone(zone)
        val today = time.today()
        val day = then.toLocalDate()
        return when {
            day == today -> "Today, ${time(epochMillis, zone)}"
            day == today.minusDays(1) -> "Yesterday, ${time(epochMillis, zone)}"
            day.year == today.year -> "${then.format(dayMonthFmt)}, ${time(epochMillis, zone)}"
            else -> then.format(dateFmt)
        }
    }
}
