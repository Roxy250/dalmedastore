package com.dalmeda.store.data.ledger

import com.dalmeda.store.core.money.Money
import java.math.BigDecimal
import java.math.RoundingMode

object LedgerMath {

    private val chronological = compareBy<LedgerEntry>({ it.occurredAt }, { it.createdAt }, { it.id })

    /**
     * Builds a statement from every entry of one customer (any order, reversals included).
     * Running balances are computed oldest → newest so a back-dated entry slots into place.
     */
    fun buildStatement(entries: List<LedgerEntry>): Statement {
        if (entries.isEmpty()) return Statement.EMPTY
        val reversalsByTarget = entries
            .filter { it.type == EntryType.REVERSAL && it.reversesEntryId != null }
            .associateBy { it.reversesEntryId!! }

        var running = Money.ZERO
        var totalCredit = Money.ZERO
        var totalPaid = Money.ZERO
        val lines = ArrayList<StatementLine>()

        entries.filter { it.type != EntryType.REVERSAL }.sortedWith(chronological).forEach { entry ->
            val reversal = reversalsByTarget[entry.id]
            if (reversal == null) {
                running += entry.delta
                when (entry.type) {
                    EntryType.CREDIT -> totalCredit += entry.amount
                    EntryType.PAYMENT -> totalPaid += entry.amount
                    EntryType.REVERSAL -> Unit
                }
                lines += StatementLine(entry, null, running)
            } else {
                lines += StatementLine(entry, reversal, null)
            }
        }

        // The true balance is the sum of every delta. It equals `running` unless a reversal
        // points at an entry this device doesn't have yet (possible mid-sync); never crash on that.
        val balance = Money.sum(entries.map { it.delta })

        return Statement(
            lines = lines.asReversed().toList(),
            balance = balance,
            totalCredit = totalCredit,
            totalPaid = totalPaid,
            lastActivityAt = entries.maxOf { it.occurredAt },
        )
    }
}

/** Quantities are stored in thousandths so "1.5 kg" stays exact. */
object Quantity {
    const val ONE = 1_000L
    const val MAX = 9_999_000L // 9999 units

    /** "2" -> 2000, "1.5" -> 1500, "0.25" -> 250. Null if invalid, zero or > MAX. */
    fun parse(input: String): Long? {
        val s = input.trim()
        if (s.isEmpty() || s.count { it == '.' } > 1 || !s.all { it.isDigit() || it == '.' }) return null
        val whole = s.substringBefore('.')
        val frac = if (s.contains('.')) s.substringAfter('.') else ""
        if (frac.length > 3 || (whole.isEmpty() && frac.isEmpty())) return null
        if (whole.length > 4) return null
        val value = (whole.ifEmpty { "0" }.toLong() * ONE) + (frac.padEnd(3, '0').ifEmpty { "0" }.toLong())
        return if (value in 1..MAX) value else null
    }

    /** 1500 -> "1.5", 2000 -> "2", 250 -> "0.25" */
    fun format(milli: Long): String {
        val whole = milli / ONE
        val frac = (milli % ONE).toString().padStart(3, '0').trimEnd('0')
        return if (frac.isEmpty()) "$whole" else "$whole.$frac"
    }

    /** Line total = price × quantity, rounded half-up to the nearest paisa. */
    fun lineTotal(unitPrice: Money, quantityMilli: Long): Money {
        val paise = BigDecimal.valueOf(unitPrice.paise)
            .multiply(BigDecimal.valueOf(quantityMilli))
            .divide(BigDecimal.valueOf(ONE), 0, RoundingMode.HALF_UP)
        return Money(paise.longValueExact())
    }
}

/** Checks done before an entry is saved. */
object EntryRules {
    /** Amounts at or above this ask "Are you sure?" to catch an extra zero. */
    val LARGE_AMOUNT: Money = Money.ofRupees(50_000)
    const val MIN_REASON_LENGTH = 3
    /** Allowed clock skew when checking for future dates. */
    const val FUTURE_TOLERANCE_MS = 5 * 60 * 1000L

    enum class AmountError { REQUIRED, INVALID, ZERO, TOO_LARGE }

    sealed interface Warning {
        /** Payment is more than what the customer owes; the extra becomes an advance. */
        data class Overpayment(val outstanding: Money, val advance: Money) : Warning
        data class LargeAmount(val amount: Money) : Warning
    }

    fun parseAmount(text: String): Pair<Money?, AmountError?> {
        if (text.isBlank()) return null to AmountError.REQUIRED
        val money = Money.parse(text) ?: return null to (if (text.filter { it.isDigit() }.length > 10) AmountError.TOO_LARGE else AmountError.INVALID)
        if (money.isZero) return null to AmountError.ZERO
        return money to null
    }

    fun checkTotal(total: Money): AmountError? = when {
        total.isZero || total.isNegative -> AmountError.ZERO
        total > Money.MAX_ENTRY -> AmountError.TOO_LARGE
        else -> null
    }

    /**
     * @param balanceBefore the customer's balance *without* this entry (for a correction,
     *        without the entry being replaced).
     */
    fun warnings(type: EntryType, amount: Money, balanceBefore: Money): List<Warning> {
        val list = ArrayList<Warning>()
        if (type == EntryType.PAYMENT && amount > balanceBefore) {
            val outstanding = if (balanceBefore.isPositive) balanceBefore else Money.ZERO
            list += Warning.Overpayment(outstanding = outstanding, advance = amount - outstanding)
        }
        if (amount >= LARGE_AMOUNT) list += Warning.LargeAmount(amount)
        return list
    }

    fun isReasonValid(reason: String): Boolean = reason.trim().length >= MIN_REASON_LENGTH

    fun isInFuture(occurredAt: Long, now: Long): Boolean = occurredAt > now + FUTURE_TOLERANCE_MS
}
