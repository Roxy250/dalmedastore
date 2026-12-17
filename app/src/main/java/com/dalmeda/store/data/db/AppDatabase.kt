package com.dalmeda.store.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The shop's on-device database: the source of truth for all records.
 *
 * Schema changes MUST bump [version] and add a Migration. Destructive
 * migration is never enabled: losing a customer's ledger is unacceptable.
 * Exported schemas live in app/schemas/ and should be committed.
 *
 * Version history:
 *   1 — customers (Phase 2)
 *   2 — ledger_entries, ledger_entry_items, categories, products (Phases 3-4)
 *   3 — customers.aadhaar (optional)
 *   4 — bills, bill_items (Billing tab)
 *   5 — bills: updated_at, deleted_at, pay_upi, pay_note, pay_qr_file
 *   6 — products.extra_prices · 7 — bulk tiers, list prices
 *   8 — product_variants (each product has >= 1 variant, optional barcode)
 */
@Database(
    entities = [
        CustomerEntity::class,
        LedgerEntryEntity::class,
        LedgerEntryItemEntity::class,
        CategoryEntity::class,
        ProductEntity::class,
        VariantEntity::class,
        BillEntity::class,
        BillItemEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun customerDao(): CustomerDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun productDao(): ProductDao
    abstract fun billDao(): BillDao

    companion object {
        const val NAME = "dalmeda_store.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(*Migrations.ALL)
                .build()
    }
}
