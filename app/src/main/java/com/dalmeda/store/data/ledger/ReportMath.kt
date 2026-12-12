package com.dalmeda.store.data.ledger

import com.dalmeda.store.core.money.Money
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class ReportPeriod { TODAY, YESTERDAY, THIS_WEEK, THIS_MONTH, LAST_MONTH }

/** [start] inclusive, [end] exclusive, both epoch millis in the shop's zone. */
data class TimeRange(val start: Long, val end: Long, val firstDay: LocalDate, val lastDay: LocalDate) {
    val isSingleDay: Boolean get() = firstDay == lastDay
}

/** A ledger entry as reports see it. */
data class ReportEntry(
    val id: String,
    val customerId: String,
    val customerName: String,
    val type: EntryType,
    val amount: Money,
    val note: String?,
    val occurredAt: Long,
    val reversed: Boolean,
    val itemCount: Int = 0,
)

data class PeriodSummary(
    val creditTotal: Money,
    val creditCount: Int,
    val paymentTotal: Money,
    val paymentCount: Int,
) {
    /** Positive = more credit given than collected. */
    val net: Money get() = creditTotal - paymentTotal

    companion object {
        val EMPTY = PeriodSummary(Money.ZERO, 0, Money.ZERO, 0)
    }
}

data class DaySummary(val date: LocalDate, val summary: PeriodSummary)

data class OutstandingSummary(
    val totalOutstanding: Money,
    val customersOwing: Int,
    val totalAdvance: Money,
    val customersInAdvance: Int,
) {
    companion object {
        val EMPTY = OutstandingSummary(Money.ZERO, 0, Money.ZERO, 0)
    }
}

object ReportMath {

    fun dayRange(day: LocalDate, zone: ZoneId): TimeRange = rangeOf(day, day, zone)

    fun range(period: ReportPeriod, today: LocalDate, zone: ZoneId): TimeRange = when (period) {
        ReportPeriod.TODAY -> rangeOf(today, today, zone)
        ReportPeriod.YESTERDAY -> today.minusDays(1).let { rangeOf(it, it, zone) }
        ReportPeriod.THIS_WEEK -> rangeOf(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), today, zone)
        ReportPeriod.THIS_MONTH -> rangeOf(today.withDayOfMonth(1), today, zone)
        ReportPeriod.LAST_MONTH -> {
            val first = today.withDayOfMonth(1).minusMonths(1)
            rangeOf(first, first.with(TemporalAdjusters.lastDayOfMonth()), zone)
        }
    }

    private fun rangeOf(first: LocalDate, last: LocalDate, zone: ZoneId) = TimeRange(
        start = first.atStartOfDay(zone).toInstant().toEpochMilli(),
        end = last.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        firstDay = first,
        lastDay = last,
    )

    /** Totals of CREDIT and PAYMENT entries; reversed entries are left out. */
    fun summarize(entries: List<ReportEntry>): PeriodSummary {
        var credit = Money.ZERO; var creditCount = 0
        var paid = Money.ZERO; var paidCount = 0
        for (e in entries) {
            if (e.reversed) continue
            when (e.type) {
                EntryType.CREDIT -> { credit += e.amount; creditCount++ }
                EntryType.PAYMENT -> { paid += e.amount; paidCount++ }
                EntryType.REVERSAL -> Unit
            }
        }
        return PeriodSummary(credit, creditCount, paid, paidCount)
    }

    /** One summary per day that has activity, newest day first. */
    fun byDay(entries: List<ReportEntry>, zone: ZoneId): List<DaySummary> =
        entries.groupBy { Instant.ofEpochMilli(it.occurredAt).atZone(zone).toLocalDate() }
            .map { (day, list) -> DaySummary(day, summarize(list)) }
            .filter { it.summary.creditCount + it.summary.paymentCount > 0 }
            .sortedByDescending { it.date }
}
