package com.dalmeda.store.data.customer

import java.io.File

/** A customer as the UI sees it. */
data class Customer(
    val id: String,
    val name: String,
    val phone: String?,          // normalised 10 digits
    val address: String?,
    val notes: String?,
    val photoFileName: String?,
    val photoFile: File?,        // resolved location, null if no photo
    val createdAt: Long,
    val updatedAt: Long,
    val archived: Boolean,
) {
    val initials: String get() = CustomerName.initials(name)
    val phoneDisplay: String? get() = phone?.let(PhoneNumber::display)
}
