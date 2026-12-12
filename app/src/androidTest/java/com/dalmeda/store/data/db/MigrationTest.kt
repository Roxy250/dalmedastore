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

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
