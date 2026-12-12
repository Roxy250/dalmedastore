package com.dalmeda.store.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {

    /**
     * Customer list with search and each customer's balance (sum of ledger deltas).
     * [nameQuery] must already be normalised and LIKE-escaped; [phoneDigits] is "" to
     * skip phone matching. [onlyOwing] keeps customers with balance > 0.
     * Active customers first, then by name.
     */
    @Query(
        """
        SELECT c.*, COALESCE(SUM(e.delta_paise), 0) AS balance, MAX(e.occurred_at) AS last_entry_at
        FROM customers c
        LEFT JOIN ledger_entries e ON e.customer_id = c.id
        WHERE (:includeArchived OR c.archived = 0)
          AND (
                :nameQuery = ''
                OR c.name_normalized LIKE '%' || :nameQuery || '%' ESCAPE '\'
                OR (:phoneDigits != '' AND c.phone LIKE '%' || :phoneDigits || '%')
              )
        GROUP BY c.id
        HAVING (:onlyOwing = 0 OR balance > 0)
        ORDER BY c.archived ASC, c.name_normalized ASC
        """
    )
    fun observeSearch(
        nameQuery: String,
        phoneDigits: String,
        includeArchived: Boolean,
        onlyOwing: Boolean,
    ): Flow<List<CustomerWithBalance>>

    @Query("SELECT COUNT(*) FROM customers WHERE archived = 0")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM customers WHERE archived = 1")
    fun observeArchivedCount(): Flow<Int>

    @Query("SELECT * FROM customers WHERE id = :id")
    fun observeById(id: String): Flow<CustomerEntity?>

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: String): CustomerEntity?

    /** Possible duplicates: same normalised name, or same phone. */
    @Query(
        """
        SELECT * FROM customers
        WHERE id != :excludeId
          AND (name_normalized = :nameNormalized OR (:phone IS NOT NULL AND phone = :phone))
        ORDER BY archived ASC, name_normalized ASC
        """
    )
    suspend fun findPossibleDuplicates(nameNormalized: String, phone: String?, excludeId: String): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(customer: CustomerEntity)

    @Update
    suspend fun update(customer: CustomerEntity): Int

    @Query("UPDATE customers SET archived = :archived, updated_at = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean, updatedAt: Long): Int
}
