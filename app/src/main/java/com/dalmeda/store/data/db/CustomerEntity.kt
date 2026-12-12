package com.dalmeda.store.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One row per customer. Customers are archived, never deleted, because
 * ledger entries (Phase 3) reference them.
 *
 * Aadhaar (added in schema v3) is optional, stored as 12 digits and never exported or shared.
 */
@Entity(
    tableName = "customers",
    indices = [
        Index("name_normalized"),
        Index("phone"),
        Index("archived"),
    ],
)
data class CustomerEntity(
    @PrimaryKey val id: String,                                   // UUID, created on device
    val name: String,                                             // as shown
    @ColumnInfo(name = "name_normalized") val nameNormalized: String, // search + duplicate check
    val phone: String?,                                           // 10-digit mobile or null
    val address: String?,
    val notes: String?,
    @ColumnInfo(name = "photo_file") val photoFile: String?,      // file name in app-private customer_photos/
    @ColumnInfo(name = "created_at") val createdAt: Long,         // registration date (epoch millis)
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val archived: Boolean,
    val aadhaar: String? = null,                                  // 12 digits, optional, sensitive
)
