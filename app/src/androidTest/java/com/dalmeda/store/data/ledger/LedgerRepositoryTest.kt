package com.dalmeda.store.data.ledger

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.time.FixedTimeProvider
import com.dalmeda.store.data.customer.CustomerRepository
import com.dalmeda.store.data.customer.ValidCustomer
import com.dalmeda.store.data.db.AppDatabase
import com.dalmeda.store.data.photo.PhotoStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/** Runs the ledger against a real in-memory Room database: ./gradlew connectedDebugAndroidTest */
@RunWith(AndroidJUnit4::class)
class LedgerRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var ledger: LedgerRepository
    private val time = FixedTimeProvider(1_765_000_000_000L, ZoneId.of("Asia/Kolkata"))

    @Before fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val customers = CustomerRepository(db.customerDao(), PhotoStore(context), time)
        ledger = LedgerRepository(db, customers, time) { "test-device" }
        customers.create("ravi", ValidCustomer("Ravi", "ravi", null, null, null), null)
    }

    @After fun tearDown() = db.close()

    private fun entry(id: String, type: EntryType, rupees: Long) =
        NewEntry(id, "ravi", type, Money.ofRupees(rupees), null, time.nowMillis(), emptyList())

    @Test fun balance_follows_the_example_from_the_spec() = runBlocking {
        ledger.add(entry("a", EntryType.CREDIT, 500))
        ledger.add(entry("b", EntryType.CREDIT, 300))
        ledger.add(entry("c", EntryType.PAYMENT, 200))
        assertEquals(Money.ofRupees(600), ledger.getBalance("ravi"))
    }

    @Test fun saving_twice_with_same_id_records_once() = runBlocking {
        ledger.add(entry("a", EntryType.CREDIT, 500))
        ledger.add(entry("a", EntryType.CREDIT, 500))
        assertEquals(Money.ofRupees(500), ledger.getBalance("ravi"))
        assertEquals(1, ledger.getStatement("ravi").lines.size)
    }

    @Test fun reverse_cancels_but_keeps_history() = runBlocking {
        ledger.add(entry("a", EntryType.CREDIT, 500))
        ledger.reverse("a", "wrong customer")
        assertEquals(Money.ZERO, ledger.getBalance("ravi"))
        val lines = ledger.getStatement("ravi").lines
        assertEquals(1, lines.size)
        assertTrue(lines[0].isReversed)
        assertTrue(ledger.isReversed("a"))
    }

    @Test fun correct_replaces_amount() = runBlocking {
        ledger.add(entry("a", EntryType.CREDIT, 500))
        ledger.correct("a", entry("b", EntryType.CREDIT, 50), "typed extra zero")
        assertEquals(Money.ofRupees(50), ledger.getBalance("ravi"))
        assertTrue(ledger.isReversed("a"))
    }
}
