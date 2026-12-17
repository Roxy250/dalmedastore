package com.dalmeda.store.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks that upgrading keeps existing customers. Needs the exported schema files in app/schemas
 * (Room writes them on every build; keep them in Git).
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun migrate_2_to_3_keeps_customers_and_adds_empty_aadhaar() {
        helper.createDatabase(TEST_DB, 2).apply {
            execSQL(
                "INSERT INTO customers (id, name, name_normalized, phone, address, notes, photo_file, created_at, updated_at, archived) " +
                    "VALUES ('c1', 'Ravi', 'ravi', '9876543210', NULL, NULL, NULL, 1, 1, 0)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(TEST_DB, 3, true, Migrations.MIGRATION_2_3)
        db.query("SELECT name, phone, aadhaar FROM customers WHERE id = 'c1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Ravi", c.getString(0))
            assertEquals("9876543210", c.getString(1))
            assertTrue(c.isNull(2))
        }
    }

    @Test
    fun migrate_1_to_3_in_one_go() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
                "INSERT INTO customers (id, name, name_normalized, phone, address, notes, photo_file, created_at, updated_at, archived) " +
                    "VALUES ('c1', 'Sita', 'sita', NULL, NULL, NULL, NULL, 1, 1, 0)"
            )
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB, 3, true, *Migrations.ALL).close()
    }

    @Test
    fun migrate_3_to_4_adds_bill_tables_and_keeps_customers() {
        helper.createDatabase(TEST_DB, 3).apply {
            execSQL(
                "INSERT INTO customers (id, name, name_normalized, phone, address, notes, photo_file, created_at, updated_at, archived, aadhaar) " +
                    "VALUES ('c1', 'Ravi', 'ravi', NULL, NULL, NULL, NULL, 1, 1, 0, NULL)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(TEST_DB, 4, true, Migrations.MIGRATION_3_4)
        db.query("SELECT COUNT(*) FROM customers").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM bills").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun migrate_4_to_5_adds_bill_columns() {
        helper.createDatabase(TEST_DB, 4).close()
        val db = helper.runMigrationsAndValidate(TEST_DB, 5, true, Migrations.MIGRATION_4_5)
        db.query("SELECT updated_at, deleted_at, pay_upi, pay_note, pay_qr_file FROM bills").use { c ->
            assertEquals(5, c.columnCount)
        }
    }

    @Test
    fun migrate_5_to_6_adds_extra_prices() {
        helper.createDatabase(TEST_DB, 5).close()
        val db = helper.runMigrationsAndValidate(TEST_DB, 6, true, Migrations.MIGRATION_5_6)
        db.query("SELECT extra_prices FROM products").use { c -> assertEquals(1, c.columnCount) }
    }

    @Test
    fun migrate_6_to_7_adds_bulk_and_list_price_columns() {
        helper.createDatabase(TEST_DB, 6).close()
        val db = helper.runMigrationsAndValidate(TEST_DB, 7, true, Migrations.MIGRATION_6_7)
        db.query("SELECT bulk_tiers FROM products").use { c -> assertEquals(1, c.columnCount) }
        db.query("SELECT list_price_paise FROM bill_items").use { c -> assertEquals(1, c.columnCount) }
        db.query("SELECT list_price_paise FROM ledger_entry_items").use { c -> assertEquals(1, c.columnCount) }
    }

    @Test
    fun migrate_7_to_8_turns_prices_into_variants() {
        helper.createDatabase(TEST_DB, 7).apply {
            execSQL(
                "INSERT INTO products (id, category_id, name, name_normalized, price_paise, unit, archived, created_at, updated_at, extra_prices, bulk_tiers) " +
                    "VALUES ('p1', NULL, 'Lux soap', 'lux soap', 1000, 'pc', 0, 1, 1, '3500,2000', '')"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(TEST_DB, 8, true, Migrations.MIGRATION_7_8)
        val prices = ArrayList<Long>()
        db.query("SELECT price_paise FROM product_variants WHERE product_id = 'p1' ORDER BY sort_order").use { c ->
            while (c.moveToNext()) prices += c.getLong(0)
        }
        assertEquals(listOf(1000L, 2000L, 3500L), prices)
        db.query("SELECT extra_prices FROM products WHERE id = 'p1'").use { c -> c.moveToFirst(); assertEquals("", c.getString(0)) }
    }

    @Test
    fun migrate_1_to_8_in_one_go() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(TEST_DB, 8, true, *Migrations.ALL).close()
    }

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
