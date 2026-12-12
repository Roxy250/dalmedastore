package com.dalmeda.store.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Schema migrations. Each SQL statement must match what Room generates for the
 * entities exactly (see app/schemas/…/N.json), otherwise Room refuses to open
 * the database. MigrationTest checks this on a device.
 */
object Migrations {

    /** v1 → v2: ledger, ledger items, categories, products. Existing customers are kept. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `ledger_entries` (" +
                    "`id` TEXT NOT NULL, `customer_id` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                    "`amount_paise` INTEGER NOT NULL, `delta_paise` INTEGER NOT NULL, `note` TEXT, " +
                    "`occurred_at` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
                    "`reverses_entry_id` TEXT, `replaces_entry_id` TEXT, `reason` TEXT, `device_id` TEXT NOT NULL, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`customer_id`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_ledger_entries_customer_id` ON `ledger_entries` (`customer_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_ledger_entries_occurred_at` ON `ledger_entries` (`occurred_at`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_ledger_entries_reverses_entry_id` ON `ledger_entries` (`reverses_entry_id`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `ledger_entry_items` (" +
                    "`id` TEXT NOT NULL, `entry_id` TEXT NOT NULL, `product_id` TEXT, `name` TEXT NOT NULL, `unit` TEXT, " +
                    "`unit_price_paise` INTEGER NOT NULL, `quantity_milli` INTEGER NOT NULL, " +
                    "`line_total_paise` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`entry_id`) REFERENCES `ledger_entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_ledger_entry_items_entry_id` ON `ledger_entry_items` (`entry_id`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `categories` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sort_order` INTEGER NOT NULL, `archived` INTEGER NOT NULL, " +
                    "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_archived` ON `categories` (`archived`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `products` (" +
                    "`id` TEXT NOT NULL, `category_id` TEXT, `name` TEXT NOT NULL, `name_normalized` TEXT NOT NULL, " +
                    "`price_paise` INTEGER NOT NULL, `unit` TEXT, `archived` INTEGER NOT NULL, " +
                    "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_category_id` ON `products` (`category_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_name_normalized` ON `products` (`name_normalized`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_archived` ON `products` (`archived`)")
        }
    }

    /** v2 → v3: optional Aadhaar column. Existing customers get NULL (no Aadhaar). */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `customers` ADD COLUMN `aadhaar` TEXT")
        }
    }

    val ALL = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
