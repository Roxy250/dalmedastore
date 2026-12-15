package com.dalmeda.store.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BillDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBill(bill: BillEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<BillItemEntity>)

    /** Next bill number: one more than the highest used so far. Call inside the same transaction as the insert. */
    @Query("SELECT COALESCE(MAX(bill_number), 0) + 1 FROM bills")
    suspend fun nextBillNumber(): Long

    @Query("SELECT * FROM bills WHERE id = :id")
    suspend fun getBill(id: String): BillEntity?

    @Query("SELECT * FROM bills WHERE id = :id")
    fun observeBill(id: String): Flow<BillEntity?>

    @Query("SELECT * FROM bill_items WHERE bill_id = :billId ORDER BY position")
    suspend fun getItems(billId: String): List<BillItemEntity>

    @Query("UPDATE bills SET total_paise = :totalPaise, ledger_entry_id = :ledgerEntryId, updated_at = :now WHERE id = :id")
    suspend fun updateBill(id: String, totalPaise: Long, ledgerEntryId: String?, now: Long)

    @Query("DELETE FROM bill_items WHERE bill_id = :billId")
    suspend fun deleteItems(billId: String)

    @Query("UPDATE bills SET deleted_at = :now WHERE id = :id")
    suspend fun markDeleted(id: String, now: Long)

    /** Newest first. [query] matches the customer's name or the bill number; blank = all. */
    @Query(
        "SELECT * FROM bills WHERE deleted_at IS NULL AND (:query = '' OR customer_name LIKE '%' || :query || '%' ESCAPE '\\' " +
            "OR CAST(bill_number AS TEXT) LIKE '%' || :query || '%' ESCAPE '\\') " +
            "ORDER BY created_at DESC, bill_number DESC"
    )
    fun observeBills(query: String): Flow<List<BillEntity>>
}
