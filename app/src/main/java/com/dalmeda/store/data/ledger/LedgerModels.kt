package com.dalmeda.store.data.ledger

import com.dalmeda.store.core.money.Money

/**
 * Ledger domain model. Pure Kotlin (no Android), so all balance maths is unit-tested on the JVM.
 *
 * Rules (see ARCHITECTURE.md ADR-014):
 *  - Entries are append-only. Nothing is ever updated or deleted.
 *  - CREDIT increases what the customer owes, PAYMENT decreases it.
 *  - A mistake is cancelled by a REVERSAL entry that points at it (with a reason).
 *    A correction = reversal + a new entry that "replaces" the original.
 *  - Balance = sum of all deltas. It is never stored.
 */
enum class EntryType {
    CREDIT,
    PAYMENT,
    REVERSAL;

    /** Sign applied to the amount for a fresh CREDIT/PAYMENT. */
    fun deltaFor(amount: Money): Money = when (this) {
        CREDIT -> amount
        PAYMENT -> -amount
        REVERSAL -> error("A reversal's delta comes from the entry it reverses")
    }
}

/** One product line on a credit entry. Name and price are snapshots taken at the time of sale. */
data class EntryItem(
    val productId: String?,
    val name: String,
    val unit: String?,
    val unitPrice: Money,
    val quantityMilli: Long,      // 1000 = quantity 1; 1500 = 1.5 (kg, L, ...)
    val lineTotal: Money,
    /** The price-list price at the time. [unitPrice] is what was charged; the difference is the discount. */
    val listPrice: Money = unitPrice,
) {
    val discount: Money get() = PriceEngine.discount(listPrice, unitPrice, quantityMilli)
}

data class LedgerEntry(
    val id: String,
    val customerId: String,
    val type: EntryType,
    val amount: Money,            // always positive
    val delta: Money,             // signed effect on the balance
    val note: String?,
    val occurredAt: Long,         // when it happened (may be back-dated)
    val createdAt: Long,          // when it was recorded
    val reversesEntryId: String?, // set on REVERSAL entries
    val replacesEntryId: String?, // set on an entry that corrects an earlier one
    val reason: String?,          // why it was reversed / corrected
    val items: List<EntryItem> = emptyList(),
)

/** One visible row of a customer's statement. */
data class StatementLine(
    val entry: LedgerEntry,
    /** Non-null if this entry was cancelled; holds the reversal (reason, time). */
    val reversal: LedgerEntry?,
    /** Running balance after this entry; null for reversed entries (they don't count). */
    val balanceAfter: Money?,
) {
    val isReversed: Boolean get() = reversal != null
}

data class Statement(
    /** Newest first. Reversal entries are not listed separately; they mark the entry they cancel. */
    val lines: List<StatementLine>,
    val balance: Money,
    val totalCredit: Money,
    val totalPaid: Money,
    val lastActivityAt: Long?,
) {
    /** Lines that still count, oldest first (used for the PDF statement). */
    val effectiveLinesOldestFirst: List<StatementLine> get() = lines.filter { !it.isReversed }.asReversed()

    companion object {
        val EMPTY = Statement(emptyList(), Money.ZERO, Money.ZERO, Money.ZERO, null)
    }
}
