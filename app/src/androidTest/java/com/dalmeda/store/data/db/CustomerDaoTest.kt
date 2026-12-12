package com.dalmeda.store.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dalmeda.store.data.customer.CustomerName
import com.dalmeda.store.data.customer.CustomerSearch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the real SQL against an in-memory database on a device/emulator:
 *   ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class CustomerDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: CustomerDao

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        dao = db.customerDao()
    }

    @After fun tearDown() = db.close()

    private fun customer(id: String, name: String, phone: String? = null, archived: Boolean = false) = CustomerEntity(
        id = id, name = name, nameNormalized = CustomerName.normalize(name), phone = phone,
        address = null, notes = null, photoFile = null, createdAt = 1L, updatedAt = 1L, archived = archived,
    )

    private suspend fun search(q: String, includeArchived: Boolean = false) =
        dao.observeSearch(CustomerSearch.escapeLike(CustomerName.normalize(q)), CustomerSearch.phoneDigits(q), includeArchived, false)
            .first().map { it.customer.id }

    @Test fun search_by_name_part_case_insensitive_sorted() = runBlocking {
        dao.insert(customer("1", "Ravi Kumar"))
        dao.insert(customer("2", "Anita D'Souza"))
        dao.insert(customer("3", "Kumaran"))
        assertEquals(listOf("2", "3", "1"), search(""))           // sorted by name
        assertEquals(listOf("3", "1"), search("KUMAR"))
        assertEquals(listOf("2"), search("d'souza"))
    }

    @Test fun search_by_phone_digits() = runBlocking {
        dao.insert(customer("1", "Ravi", phone = "9876543210"))
        dao.insert(customer("2", "Sita", phone = "9123456780"))
        assertEquals(listOf("1"), search("98765"))
        assertEquals(listOf("2"), search("6780"))
    }

    @Test fun like_wildcards_are_literal() = runBlocking {
        dao.insert(customer("1", "Ravi"))
        assertTrue(search("%").isEmpty())
        assertTrue(search("_").isEmpty())
    }

    @Test fun archived_hidden_unless_requested_and_listed_last() = runBlocking {
        dao.insert(customer("1", "Zara"))
        dao.insert(customer("2", "Amit", archived = true))
        assertEquals(listOf("1"), search(""))
        assertEquals(listOf("1", "2"), search("", includeArchived = true))
        assertEquals(1, dao.observeActiveCount().first())
        assertEquals(1, dao.observeArchivedCount().first())

        dao.setArchived("2", false, 5L)
        assertEquals(listOf("2", "1"), search(""))
        assertEquals(5L, dao.getById("2")!!.updatedAt)
    }

    @Test fun duplicates_by_name_or_phone_excluding_self() = runBlocking {
        dao.insert(customer("1", "Ravi Kumar", phone = "9876543210"))
        dao.insert(customer("2", "Sita", phone = "9123456780"))

        assertEquals(listOf("1"), dao.findPossibleDuplicates("ravi kumar", null, "").map { it.id })
        assertEquals(listOf("2"), dao.findPossibleDuplicates("someone else", "9123456780", "").map { it.id })
        assertTrue(dao.findPossibleDuplicates("ravi kumar", "9876543210", "1").isEmpty()) // editing self
        assertTrue(dao.findPossibleDuplicates("new person", null, "").isEmpty())
    }

    @Test(expected = android.database.sqlite.SQLiteConstraintException::class)
    fun inserting_same_id_twice_fails() = runBlocking {
        dao.insert(customer("1", "Ravi"))
        dao.insert(customer("1", "Ravi again"))
    }
}
