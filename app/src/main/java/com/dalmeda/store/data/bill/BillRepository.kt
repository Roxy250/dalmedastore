package com.dalmeda.store.data.bill

import androidx.room.withTransaction
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.customer.CustomerSearch
import com.dalmeda.store.data.db.AppDatabase
import com.dalmeda.store.data.db.BillEntity
import com.dalmeda.store.data.db.BillItemEntity
import com.dalmeda.store.data.ledger.EntryItem
import com.dalmeda.store.data.ledger.EntryType
import com.dalmeda.store.data.ledger.LedgerRepository
import com.dalmeda.store.data.ledger.NewEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** One row in the bills list. */
data class BillSummary(
    val id: String,
    val numberLabel: String,
    val customerName: String,
    val createdAt: Long,
    val total: Money,
    val addedToCredit: Boolean,
    val edited: Boolean = false,
)

/**
 * Creates and reads bills. Making a bill (and, if chosen, the matching credit entry in the customer's
 * ledger) is one database transaction: either everything is saved or nothing is.
 */
class BillRepository(
    private val db: AppDatabase,
    private val ledger: LedgerRepository,
    private val time: TimeProvider,
    private val deviceId: () -> String,
) {
    private val dao = db.billDao()

    fun newId(): String = UUID.randomUUID().toString()

    fun observeBills(query: String): Flow<List<BillSummary>> =
        dao.observeBills(CustomerSearch.escapeLike(query.trim())).map { rows ->
            rows.map {
                BillSummary(
                    id = it.id,
                    numberLabel = it.billNumber.toString().padStart(4, '0'),
                    customerName = it.customerName,
                    createdAt = it.createdAt,
                    total = Money(it.totalPaise),
                    addedToCredit = it.ledgerEntryId != null,
                    edited = it.updatedAt != null,
                )
            }
        }

    suspend fun getBill(id: String): Bill? = dao.getBill(id)?.let { toDomain(it) }

    /**
     * Saves the bill. Safe to call twice with the same [NewBill.id]: the second call returns the first bill.
     * Throws if the customer no longer exists or the items are empty.
     */
    suspend fun create(newBill: NewBill): Bill = db.withTransaction {
        dao.getBill(newBill.id)?.let { return@withTransaction toDomain(it) }
        require(newBill.items.isNotEmpty()) { "A bill needs at least one item" }

        val customer = db.customerDao().getById(newBill.customerId) ?: error("Customer not found")
        val total = Money.sum(newBill.items.map { it.lineTotal })
        val number = dao.nextBillNumber()
        val now = time.nowMillis()
        val label = number.toString().padStart(4, '0')

        val ledgerEntryId = if (newBill.addToCredit) {
            val entryId = ledger.newId()
            ledger.add(
                NewEntry(
                    id = entryId,
                    customerId = customer.id,
                    type = EntryType.CREDIT,
                    amount = total,
                    note = "Bill No. $label",
                    occurredAt = now,
                    items = newBill.items.map { EntryItem(it.productId, it.name, it.unit, it.unitPrice, it.quantityMilli, it.lineTotal, it.listPrice) },
                )
            )
            entryId
        } else null

        val shop = newBill.shop
        dao.insertBill(
            BillEntity(
                id = newBill.id,
                billNumber = number,
                customerId = customer.id,
                customerName = customer.name,
                customerPhone = customer.phone,
                createdAt = now,
                totalPaise = total.paise,
                shopName = shop.name,
                shopPhone = shop.phone,
                shopAddress = shop.address,
                shopAddress2 = shop.address2,
                shopEmail = shop.email,
                payUpi = shop.upiId,
                payNote = shop.payNote,
                payQrFile = shop.payQrFile,
                pdfFile = "Bill_${label}_${newBill.id.take(8)}.pdf",
                ledgerEntryId = ledgerEntryId,
                deviceId = deviceId(),
            )
        )
        dao.insertItems(newBill.items.toEntities(newBill.id))
        toDomain(dao.getBill(newBill.id)!!)
    }

    /**
     * Changes a bill's items. If the bill was added to the customer's credit, that credit entry is corrected
     * (the old one is reversed and a new one recorded), so the customer's history shows what changed.
     * Bill number, date, customer and letterhead stay as they were.
     */
    suspend fun update(billId: String, items: List<BillItem>): Bill = db.withTransaction {
        val e = dao.getBill(billId) ?: error("Bill not found")
        check(e.deletedAt == null) { "Bill was deleted" }
        require(items.isNotEmpty()) { "A bill needs at least one item" }
        val total = Money.sum(items.map { it.lineTotal })
        val now = time.nowMillis()
        val label = e.billNumber.toString().padStart(4, '0')

        var ledgerEntryId = e.ledgerEntryId
        if (ledgerEntryId != null) {
            val replacement = NewEntry(
                id = ledger.newId(),
                customerId = e.customerId,
                type = EntryType.CREDIT,
                amount = total,
                note = "Bill No. $label (edited)",
                occurredAt = e.createdAt,
                items = items.map { EntryItem(it.productId, it.name, it.unit, it.unitPrice, it.quantityMilli, it.lineTotal, it.listPrice) },
            )
            if (ledger.isReversed(ledgerEntryId)) ledger.add(replacement)
            else ledger.correct(ledgerEntryId, replacement, "Bill $label edited")
            ledgerEntryId = replacement.id
        }
        dao.updateBill(billId, total.paise, ledgerEntryId, now)
        dao.deleteItems(billId)
        dao.insertItems(items.toEntities(billId))
        toDomain(dao.getBill(billId)!!)
    }

    /** Hides the bill and, if it was on credit, reverses that credit entry. The bill number is never reused. */
    suspend fun delete(billId: String) = db.withTransaction {
        val e = dao.getBill(billId) ?: return@withTransaction
        if (e.deletedAt != null) return@withTransaction
        val label = e.billNumber.toString().padStart(4, '0')
        e.ledgerEntryId?.let { if (!ledger.isReversed(it)) ledger.reverse(it, "Bill $label deleted") }
        dao.markDeleted(billId, time.nowMillis())
    }

    private fun List<BillItem>.toEntities(billId: String) = mapIndexed { index, item ->
        BillItemEntity(
            id = UUID.randomUUID().toString(),
            billId = billId,
            position = index,
            name = item.name,
            unit = item.unit,
            unitPricePaise = item.unitPrice.paise,
            quantityMilli = item.quantityMilli,
            lineTotalPaise = item.lineTotal.paise,
            listPricePaise = item.listPrice.paise,
        )
    }

    private suspend fun toDomain(e: BillEntity): Bill = Bill(
        id = e.id,
        number = e.billNumber,
        customerId = e.customerId,
        customerName = e.customerName,
        customerPhone = e.customerPhone,
        createdAt = e.createdAt,
        total = Money(e.totalPaise),
        shop = ShopDetails(e.shopName, e.shopPhone, e.shopAddress, e.shopAddress2, e.shopEmail, e.payUpi, e.payNote, e.payQrFile),
        updatedAt = e.updatedAt,
        pdfFileName = e.pdfFile,
        ledgerEntryId = e.ledgerEntryId,
        items = dao.getItems(e.id).map {
            BillItem(
                null, it.name, it.unit, Money(it.unitPricePaise), it.quantityMilli, Money(it.lineTotalPaise),
                listPrice = Money(if (it.listPricePaise > 0) it.listPricePaise else it.unitPricePaise),
            )
        },
    )
}
