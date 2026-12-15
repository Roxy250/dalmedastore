package com.dalmeda.store.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A generated bill. Everything printed on it is copied here (customer name, shop letterhead, items),
 * so editing a customer, the price list or the shop details later never changes an old bill.
 * Editing a bill replaces its items (and its credit entry is corrected, never overwritten);
 * deleting a bill hides it and reverses its credit entry. The ledger keeps the full history.
 */
@Entity(
    tableName = "bills",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("customer_id"),
        Index("created_at"),
        Index(value = ["bill_number"], unique = true),
    ],
)
data class BillEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "bill_number") val billNumber: Long,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "customer_phone") val customerPhone: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "total_paise") val totalPaise: Long,
    @ColumnInfo(name = "shop_name") val shopName: String,
    @ColumnInfo(name = "shop_phone") val shopPhone: String,
    @ColumnInfo(name = "shop_address") val shopAddress: String,
    @ColumnInfo(name = "shop_address2") val shopAddress2: String,
    @ColumnInfo(name = "shop_email") val shopEmail: String,
    @ColumnInfo(name = "pdf_file") val pdfFile: String,
    @ColumnInfo(name = "ledger_entry_id") val ledgerEntryId: String?,
    @ColumnInfo(name = "device_id") val deviceId: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long? = null,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "pay_upi", defaultValue = "''") val payUpi: String = "",
    @ColumnInfo(name = "pay_note", defaultValue = "''") val payNote: String = "",
    @ColumnInfo(name = "pay_qr_file", defaultValue = "''") val payQrFile: String = "",
)

@Entity(
    tableName = "bill_items",
    foreignKeys = [
        ForeignKey(
            entity = BillEntity::class,
            parentColumns = ["id"],
            childColumns = ["bill_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bill_id")],
)
data class BillItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "bill_id") val billId: String,
    val position: Int,
    val name: String,
    val unit: String?,
    @ColumnInfo(name = "unit_price_paise") val unitPricePaise: Long,
    @ColumnInfo(name = "quantity_milli") val quantityMilli: Long,
    @ColumnInfo(name = "line_total_paise") val lineTotalPaise: Long,
    /** Price-list price at the time; 0 on rows made before discounts existed (= same as the price charged). */
    @ColumnInfo(name = "list_price_paise", defaultValue = "0") val listPricePaise: Long = 0,
)
