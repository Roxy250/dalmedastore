package com.dalmeda.store.data.customer

import com.dalmeda.store.core.money.Money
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
    /** 12 digits, no spaces. Sensitive: never share or export. */
    val aadhaar: String? = null,
) {
    val initials: String get() = CustomerName.initials(name)
    val phoneDisplay: String? get() = phone?.let(PhoneNumber::display)
}

/** A customer with their current balance (positive = owes the shop, negative = advance). */
data class CustomerSummary(
    val customer: Customer,
    val balance: Money,
    val lastEntryAt: Long?,
)
