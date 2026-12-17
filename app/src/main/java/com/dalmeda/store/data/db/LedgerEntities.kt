package com.dalmeda.store.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.dalmeda.store.data.ledger.EntryType

/**
 * Append-only ledger. Rows are only ever INSERTed.
 * Any change here must be mirrored exactly in [Migrations] (Room validates the schema on open).
 */
@Entity(
    tableName = "ledger_entries",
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
        Index("occurred_at"),
        Index(value = ["reverses_entry_id"], unique = true), // an entry can be reversed only once
    ],
)
data class LedgerEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    val type: EntryType,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "delta_paise") val deltaPaise: Long,
    val note: String?,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "reverses_entry_id") val reversesEntryId: String?,
    @ColumnInfo(name = "replaces_entry_id") val replacesEntryId: String?,
    val reason: String?,
    @ColumnInfo(name = "device_id") val deviceId: String,
)

@Entity(
    tableName = "ledger_entry_items",
    foreignKeys = [
        ForeignKey(
            entity = LedgerEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entry_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("entry_id")],
)
data class LedgerEntryItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "entry_id") val entryId: String,
    @ColumnInfo(name = "product_id") val productId: String?,
    val name: String,
    val unit: String?,
    @ColumnInfo(name = "unit_price_paise") val unitPricePaise: Long,
    @ColumnInfo(name = "quantity_milli") val quantityMilli: Long,
    @ColumnInfo(name = "line_total_paise") val lineTotalPaise: Long,
    val position: Int,
    /** Price-list price at the time; 0 on rows made before discounts existed (= same as the price charged). */
    @ColumnInfo(name = "list_price_paise", defaultValue = "0") val listPricePaise: Long = 0,
)

@Entity(tableName = "categories", indices = [Index("archived")])
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    val archived: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "products",
    indices = [Index("category_id"), Index("name_normalized"), Index("archived")],
)
data class ProductEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "category_id") val categoryId: String?,
    val name: String,
    @ColumnInfo(name = "name_normalized") val nameNormalized: String,
    @ColumnInfo(name = "price_paise") val pricePaise: Long,
    val unit: String?,
    val archived: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** Old (v6/v7) extra prices. Since v8 prices live in product_variants; this stays empty. */
    @ColumnInfo(name = "extra_prices", defaultValue = "''") val extraPrices: String = "",
    /** Bulk prices, "3000:4800;5000:4600" (quantity in thousandths : paise). */
    @ColumnInfo(name = "bulk_tiers", defaultValue = "''") val bulkTiers: String = "",
)

/**
 * A way an item is sold (v8). The variant with the lowest [sortOrder] is the product's default; its price is
 * cached in products.price_paise. [barcode] is NULL (never '') when there is none, and unique across variants.
 */
@Entity(
    tableName = "product_variants",
    indices = [Index("product_id"), Index(value = ["barcode"], unique = true)],
)
data class VariantEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(defaultValue = "''") val label: String,
    @ColumnInfo(name = "price_paise") val pricePaise: Long,
    val barcode: String?,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

data class ProductWithVariants(
    @Embedded val product: ProductEntity,
    @Relation(parentColumn = "id", entityColumn = "product_id") val variants: List<VariantEntity>,
)

// ---- Query results ----------------------------------------------------------------------------

data class CustomerWithBalance(
    @Embedded val customer: CustomerEntity,
    @ColumnInfo(name = "balance") val balancePaise: Long,
    @ColumnInfo(name = "last_entry_at") val lastEntryAt: Long?,
)

data class EntryWithCustomer(
    @Embedded val entry: LedgerEntryEntity,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "reversed") val reversed: Boolean,
    @ColumnInfo(name = "item_count") val itemCount: Int,
)

data class OutstandingRow(
    @ColumnInfo(name = "total_outstanding") val totalOutstanding: Long,
    @ColumnInfo(name = "customers_owing") val customersOwing: Int,
    @ColumnInfo(name = "total_advance") val totalAdvance: Long,
    @ColumnInfo(name = "customers_in_advance") val customersInAdvance: Int,
)
