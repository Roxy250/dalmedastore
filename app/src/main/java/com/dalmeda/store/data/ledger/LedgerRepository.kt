package com.dalmeda.store.data.ledger

import androidx.room.withTransaction
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.customer.CustomerRepository
import com.dalmeda.store.data.customer.CustomerSummary
import com.dalmeda.store.data.db.AppDatabase
import com.dalmeda.store.data.db.EntryWithCustomer
import com.dalmeda.store.data.db.LedgerEntryEntity
import com.dalmeda.store.data.db.LedgerEntryItemEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

/** A credit or payment the user wants to record. */
data class NewEntry(
    /** Generated once when the form opens, so a double-tapped Save cannot record twice. */
    val id: String,
    val customerId: String,
    val type: EntryType,              // CREDIT or PAYMENT
    val amount: Money,
    val note: String?,
    val occurredAt: Long,
    val items: List<EntryItem>,
)

class LedgerRepository(
    private val db: AppDatabase,
    private val customers: CustomerRepository,
    private val time: TimeProvider,
    private val deviceId: () -> String,
) {
    private val dao = db.ledgerDao()

    fun newId(): String = UUID.randomUUID().toString()

    // ---- Reads ----------------------------------------------------------------------------------

    fun observeStatement(customerId: String): Flow<Statement> =
        combine(dao.observeCustomerEntries(customerId), dao.observeCustomerItems(customerId)) { entries, items ->
            LedgerMath.buildStatement(toDomain(entries, items))
        }

    suspend fun getStatement(customerId: String): Statement =
        LedgerMath.buildStatement(toDomain(dao.getCustomerEntries(customerId), dao.getCustomerItems(customerId)))

    suspend fun getBalance(customerId: String): Money = Money(dao.getBalance(customerId))

    suspend fun getEntry(id: String): LedgerEntry? {
        val e = dao.getEntry(id) ?: return null
        return e.toDomain(dao.getItems(id))
    }

    suspend fun isReversed(entryId: String): Boolean = dao.getReversalOf(entryId) != null

    fun observeOutstanding(): Flow<OutstandingSummary> = dao.observeOutstanding().map {
        OutstandingSummary(Money(it.totalOutstanding), it.customersOwing, Money(it.totalAdvance), it.customersInAdvance)
    }

    fun observeEntriesBetween(range: TimeRange): Flow<List<ReportEntry>> =
        dao.observeEntriesBetween(range.start, range.end).map { rows -> rows.map { it.toReportEntry() } }

    fun observeRecent(limit: Int): Flow<List<ReportEntry>> =
        dao.observeRecent(limit).map { rows -> rows.map { it.toReportEntry() } }

    fun observeTopBalances(limit: Int): Flow<List<CustomerSummary>> =
        dao.observeTopBalances(limit).map { rows -> rows.map(customers::toSummary) }

    // ---- Writes (append-only, each in one transaction) ----------------------------------------

    /** Records a credit or payment. Calling again with the same id does nothing. */
    suspend fun add(entry: NewEntry) {
        require(entry.type == EntryType.CREDIT || entry.type == EntryType.PAYMENT)
        require(entry.amount.isPositive && entry.amount <= Money.MAX_ENTRY)
        db.withTransaction {
            if (dao.getEntry(entry.id) != null) return@withTransaction // already saved (double tap)
            insertNew(entry, replacesEntryId = null, reason = null)
        }
    }

    /** Cancels an entry. The original stays visible, marked as reversed with [reason]. */
    suspend fun reverse(entryId: String, reason: String) {
        require(EntryRules.isReasonValid(reason))
        db.withTransaction { insertReversal(entryId, reason.trim()) }
    }

    /**
     * Corrects an entry: reverses the original and records [replacement] in its place,
     * atomically. Both rows keep the reason, so the history shows what changed and why.
     */
    suspend fun correct(originalId: String, replacement: NewEntry, reason: String) {
        require(EntryRules.isReasonValid(reason))
        require(replacement.amount.isPositive && replacement.amount <= Money.MAX_ENTRY)
        db.withTransaction {
            if (dao.getEntry(replacement.id) != null) return@withTransaction // already saved
            insertReversal(originalId, reason.trim())
            insertNew(replacement, replacesEntryId = originalId, reason = reason.trim())
        }
    }

    private suspend fun insertNew(entry: NewEntry, replacesEntryId: String?, reason: String?) {
        dao.insertEntry(
            LedgerEntryEntity(
                id = entry.id,
                customerId = entry.customerId,
                type = entry.type,
                amountPaise = entry.amount.paise,
                deltaPaise = entry.type.deltaFor(entry.amount).paise,
                note = entry.note?.trim()?.ifEmpty { null },
                occurredAt = entry.occurredAt,
                createdAt = time.nowMillis(),
                reversesEntryId = null,
                replacesEntryId = replacesEntryId,
                reason = reason,
                deviceId = deviceId(),
            )
        )
        if (entry.items.isNotEmpty()) {
            dao.insertItems(entry.items.mapIndexed { i, item ->
                LedgerEntryItemEntity(
                    id = UUID.randomUUID().toString(),
                    entryId = entry.id,
                    productId = item.productId,
                    name = item.name,
                    unit = item.unit,
                    unitPricePaise = item.unitPrice.paise,
                    quantityMilli = item.quantityMilli,
                    lineTotalPaise = item.lineTotal.paise,
                    position = i,
                    listPricePaise = item.listPrice.paise,
                )
            })
        }
    }

    private suspend fun insertReversal(entryId: String, reason: String) {
        val original = dao.getEntry(entryId) ?: throw IllegalStateException("Entry not found")
        check(original.type != EntryType.REVERSAL) { "A reversal cannot be reversed" }
        check(dao.getReversalOf(entryId) == null) { "Entry already reversed" }
        val now = time.nowMillis()
        dao.insertEntry(
            LedgerEntryEntity(
                id = UUID.randomUUID().toString(),
                customerId = original.customerId,
                type = EntryType.REVERSAL,
                amountPaise = original.amountPaise,
                deltaPaise = -original.deltaPaise,
                note = null,
                occurredAt = now,
                createdAt = now,
                reversesEntryId = original.id,
                replacesEntryId = null,
                reason = reason,
                deviceId = deviceId(),
            )
        )
    }

    // ---- Mapping ---------------------------------------------------------------------------------

    private fun toDomain(entries: List<LedgerEntryEntity>, items: List<LedgerEntryItemEntity>): List<LedgerEntry> {
        val itemsByEntry = items.groupBy { it.entryId }
        return entries.map { it.toDomain(itemsByEntry[it.id].orEmpty()) }
    }

    private fun LedgerEntryEntity.toDomain(items: List<LedgerEntryItemEntity>) = LedgerEntry(
        id = id,
        customerId = customerId,
        type = type,
        amount = Money(amountPaise),
        delta = Money(deltaPaise),
        note = note,
        occurredAt = occurredAt,
        createdAt = createdAt,
        reversesEntryId = reversesEntryId,
        replacesEntryId = replacesEntryId,
        reason = reason,
        items = items.sortedBy { it.position }.map {
            EntryItem(
                it.productId, it.name, it.unit, Money(it.unitPricePaise), it.quantityMilli, Money(it.lineTotalPaise),
                listPrice = Money(if (it.listPricePaise > 0) it.listPricePaise else it.unitPricePaise),
            )
        },
    )

    private fun EntryWithCustomer.toReportEntry() = ReportEntry(
        id = entry.id,
        customerId = entry.customerId,
        customerName = customerName,
        type = entry.type,
        amount = Money(entry.amountPaise),
        note = entry.note,
        occurredAt = entry.occurredAt,
        reversed = reversed,
        itemCount = itemCount,
    )
}
