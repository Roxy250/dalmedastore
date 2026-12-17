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

    /** v3 → v4: bills and bill items. Nothing existing is touched. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `bills` (" +
                    "`id` TEXT NOT NULL, `bill_number` INTEGER NOT NULL, `customer_id` TEXT NOT NULL, " +
                    "`customer_name` TEXT NOT NULL, `customer_phone` TEXT, `created_at` INTEGER NOT NULL, " +
                    "`total_paise` INTEGER NOT NULL, `shop_name` TEXT NOT NULL, `shop_phone` TEXT NOT NULL, " +
                    "`shop_address` TEXT NOT NULL, `shop_address2` TEXT NOT NULL, `shop_email` TEXT NOT NULL, " +
                    "`pdf_file` TEXT NOT NULL, `ledger_entry_id` TEXT, `device_id` TEXT NOT NULL, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`customer_id`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bills_customer_id` ON `bills` (`customer_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bills_created_at` ON `bills` (`created_at`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bills_bill_number` ON `bills` (`bill_number`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `bill_items` (" +
                    "`id` TEXT NOT NULL, `bill_id` TEXT NOT NULL, `position` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                    "`unit` TEXT, `unit_price_paise` INTEGER NOT NULL, `quantity_milli` INTEGER NOT NULL, " +
                    "`line_total_paise` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`bill_id`) REFERENCES `bills`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_items_bill_id` ON `bill_items` (`bill_id`)")
        }
    }

    /** v4 → v5: bill edit/delete markers and the payment details printed on a bill. */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `updated_at` INTEGER")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `deleted_at` INTEGER")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `pay_upi` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `pay_note` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `pay_qr_file` TEXT NOT NULL DEFAULT ''")
        }
    }

    /** v5 → v6: products can have more than one price. */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `products` ADD COLUMN `extra_prices` TEXT NOT NULL DEFAULT ''")
        }
    }

    /** v6 → v7: bulk prices on products; list price on bill and ledger lines so discounts are visible. */
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `products` ADD COLUMN `bulk_tiers` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `bill_items` ADD COLUMN `list_price_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `ledger_entry_items` ADD COLUMN `list_price_paise` INTEGER NOT NULL DEFAULT 0")
        }
    }

    /**
     * v7 → v8: variants. Every product gets a default variant holding its price; each old extra price becomes a
     * further variant. products.extra_prices is emptied (the column stays; SQLite cannot drop it cheaply).
     */
    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `product_variants` (`id` TEXT NOT NULL, `product_id` TEXT NOT NULL, " +
                    "`label` TEXT NOT NULL DEFAULT '', `price_paise` INTEGER NOT NULL, `barcode` TEXT, " +
                    "`sort_order` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_product_id` ON `product_variants` (`product_id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_product_variants_barcode` ON `product_variants` (`barcode`)")
            val rows = ArrayList<Triple<String, Long, String>>()
            db.query("SELECT id, price_paise, extra_prices FROM products").use { c ->
                while (c.moveToNext()) rows += Triple(c.getString(0), c.getLong(1), c.getString(2) ?: "")
            }
            val now = System.currentTimeMillis()
            for ((id, price, extras) in rows) {
                com.dalmeda.store.data.product.ProductRules.legacyPrices(price, extras).forEachIndexed { i, paise ->
                    db.execSQL(
                        "INSERT INTO `product_variants` (`id`, `product_id`, `label`, `price_paise`, `barcode`, `sort_order`, `created_at`, `updated_at`) " +
                            "VALUES (?, ?, '', ?, NULL, ?, ?, ?)",
                        arrayOf<Any>(java.util.UUID.randomUUID().toString(), id, paise, i, now, now),
                    )
                }
            }
            db.execSQL("UPDATE `products` SET `extra_prices` = ''")
        }
    }

    val ALL = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
}
