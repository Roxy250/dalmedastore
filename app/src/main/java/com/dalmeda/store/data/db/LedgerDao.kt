package com.dalmeda.store.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {

    // ---- Writes (insert only; wrapped in transactions by LedgerRepository) ----

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: LedgerEntryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<LedgerEntryItemEntity>)

    // ---- One customer ----

    @Query("SELECT * FROM ledger_entries WHERE customer_id = :customerId")
    fun observeCustomerEntries(customerId: String): Flow<List<LedgerEntryEntity>>

    @Query(
        """
        SELECT i.* FROM ledger_entry_items i
        JOIN ledger_entries e ON e.id = i.entry_id
        WHERE e.customer_id = :customerId
        ORDER BY i.entry_id, i.position
        """
    )
    fun observeCustomerItems(customerId: String): Flow<List<LedgerEntryItemEntity>>

    @Query("SELECT * FROM ledger_entries WHERE customer_id = :customerId")
    suspend fun getCustomerEntries(customerId: String): List<LedgerEntryEntity>

    @Query(
        """
        SELECT i.* FROM ledger_entry_items i
        JOIN ledger_entries e ON e.id = i.entry_id
        WHERE e.customer_id = :customerId
        ORDER BY i.entry_id, i.position
        """
    )
    suspend fun getCustomerItems(customerId: String): List<LedgerEntryItemEntity>

    @Query("SELECT COALESCE(SUM(delta_paise), 0) FROM ledger_entries WHERE customer_id = :customerId")
    suspend fun getBalance(customerId: String): Long

    @Query("SELECT * FROM ledger_entries WHERE id = :id")
    suspend fun getEntry(id: String): LedgerEntryEntity?

    @Query("SELECT * FROM ledger_entry_items WHERE entry_id = :entryId ORDER BY position")
    suspend fun getItems(entryId: String): List<LedgerEntryItemEntity>

    @Query("SELECT * FROM ledger_entries WHERE reverses_entry_id = :entryId")
    suspend fun getReversalOf(entryId: String): LedgerEntryEntity?

    // ---- Shop-wide (dashboard and reports) ----

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN b > 0 THEN b ELSE 0 END), 0)  AS total_outstanding,
            COALESCE(SUM(CASE WHEN b > 0 THEN 1 ELSE 0 END), 0)  AS customers_owing,
            COALESCE(SUM(CASE WHEN b < 0 THEN -b ELSE 0 END), 0) AS total_advance,
            COALESCE(SUM(CASE WHEN b < 0 THEN 1 ELSE 0 END), 0)  AS customers_in_advance
        FROM (SELECT SUM(delta_paise) AS b FROM ledger_entries GROUP BY customer_id)
        """
    )
    fun observeOutstanding(): Flow<OutstandingRow>

    /** CREDIT/PAYMENT entries in [start, end), newest first, with customer name and reversed flag. */
    @Query(
        """
        SELECT e.*, c.name AS customer_name,
               EXISTS(SELECT 1 FROM ledger_entries r WHERE r.reverses_entry_id = e.id) AS reversed,
               (SELECT COUNT(*) FROM ledger_entry_items i WHERE i.entry_id = e.id) AS item_count
        FROM ledger_entries e
        JOIN customers c ON c.id = e.customer_id
        WHERE e.type != 'REVERSAL' AND e.occurred_at >= :start AND e.occurred_at < :end
        ORDER BY e.occurred_at DESC, e.created_at DESC
        """
    )
    fun observeEntriesBetween(start: Long, end: Long): Flow<List<EntryWithCustomer>>

    /** Most recently recorded CREDIT/PAYMENT entries. */
    @Query(
        """
        SELECT e.*, c.name AS customer_name,
               EXISTS(SELECT 1 FROM ledger_entries r WHERE r.reverses_entry_id = e.id) AS reversed,
               (SELECT COUNT(*) FROM ledger_entry_items i WHERE i.entry_id = e.id) AS item_count
        FROM ledger_entries e
        JOIN customers c ON c.id = e.customer_id
        WHERE e.type != 'REVERSAL'
        ORDER BY e.created_at DESC
        LIMIT :limit
        """
    )
    fun observeRecent(limit: Int): Flow<List<EntryWithCustomer>>

    /** Customers who owe the most. Archived customers are included: their debt is still real. */
    @Query(
        """
        SELECT c.*, SUM(e.delta_paise) AS balance, MAX(e.occurred_at) AS last_entry_at
        FROM customers c
        JOIN ledger_entries e ON e.customer_id = c.id
        GROUP BY c.id
        HAVING balance > 0
        ORDER BY balance DESC
        LIMIT :limit
        """
    )
    fun observeTopBalances(limit: Int): Flow<List<CustomerWithBalance>>
}
