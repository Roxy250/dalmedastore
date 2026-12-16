package com.dalmeda.store.data.customer

import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.db.CustomerDao
import com.dalmeda.store.data.db.CustomerEntity
import com.dalmeda.store.data.db.CustomerWithBalance
import com.dalmeda.store.data.photo.PhotoStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Result of adding a customer from just a typed name (rush-hour shortcut). */
sealed interface QuickCustomerResult {
    data class Created(val customer: Customer) : QuickCustomerResult
    /** Someone with exactly this name already exists, so no duplicate was made. */
    data class Existing(val customer: Customer) : QuickCustomerResult
    data object Invalid : QuickCustomerResult
}

/**
 * All customer reads and writes go through here. Screens never touch the DAO.
 */
class CustomerRepository(
    private val dao: CustomerDao,
    private val photoStore: PhotoStore,
    private val time: TimeProvider,
) {

    fun newId(): String = UUID.randomUUID().toString()

    /** Customers with their balances, filtered by name / mobile search. */
    fun observeCustomers(query: String, includeArchived: Boolean, onlyOwing: Boolean = false): Flow<List<CustomerSummary>> {
        val nameQuery = CustomerSearch.escapeLike(CustomerName.normalize(query))
        val digits = CustomerSearch.phoneDigits(query)
        return dao.observeSearch(nameQuery, digits, includeArchived, onlyOwing).map { rows -> rows.map(::toSummary) }
    }

    fun toSummary(row: CustomerWithBalance): CustomerSummary =
        CustomerSummary(row.customer.toDomain(), Money(row.balancePaise), row.lastEntryAt)

    fun observeActiveCount(): Flow<Int> = dao.observeActiveCount()
    fun observeArchivedCount(): Flow<Int> = dao.observeArchivedCount()

    fun observeCustomer(id: String): Flow<Customer?> = dao.observeById(id).map { it?.toDomain() }

    suspend fun getCustomer(id: String): Customer? = dao.getById(id)?.toDomain()

    suspend fun findPossibleDuplicates(valid: ValidCustomer, excludeId: String?): List<Customer> =
        dao.findPossibleDuplicates(valid.nameNormalized, valid.phone, excludeId ?: "")
            .map { it.toDomain() }

    /**
     * Adds a customer from a typed name only; phone, photo and the rest can be added later.
     * An existing (not archived) customer with the same name is returned instead of making a duplicate.
     */
    suspend fun quickCreate(rawName: String): QuickCustomerResult {
        if (rawName.none { it.isLetter() }) return QuickCustomerResult.Invalid
        val valid = CustomerValidator.validate(CustomerInput(rawName, "", "", "")).first ?: return QuickCustomerResult.Invalid
        val same = dao.findPossibleDuplicates(valid.nameNormalized, null, "")
            .firstOrNull { !it.archived && it.nameNormalized == valid.nameNormalized }
        if (same != null) return QuickCustomerResult.Existing(same.toDomain())
        val id = newId()
        create(id, valid, null)
        return QuickCustomerResult.Created(getCustomer(id)!!)
    }

    /** Inserts a new customer with a pre-generated [id] (so a photo can be filed under it first). */
    suspend fun create(id: String, valid: ValidCustomer, photoFileName: String?) {
        val now = time.nowMillis()
        dao.insert(
            CustomerEntity(
                id = id,
                name = valid.name,
                nameNormalized = valid.nameNormalized,
                phone = valid.phone,
                address = valid.address,
                notes = valid.notes,
                photoFile = photoFileName,
                createdAt = now,
                updatedAt = now,
                archived = false,
                aadhaar = valid.aadhaar,
            )
        )
    }

    /** Updates details; keeps registration date and archive state. */
    suspend fun update(id: String, valid: ValidCustomer, photoFileName: String?) {
        val existing = dao.getById(id) ?: throw IllegalStateException("Customer $id not found")
        dao.update(
            existing.copy(
                name = valid.name,
                nameNormalized = valid.nameNormalized,
                phone = valid.phone,
                address = valid.address,
                notes = valid.notes,
                photoFile = photoFileName,
                aadhaar = valid.aadhaar,
                updatedAt = time.nowMillis(),
            )
        )
    }

    suspend fun setArchived(id: String, archived: Boolean) {
        dao.setArchived(id, archived, time.nowMillis())
    }

    private fun CustomerEntity.toDomain() = Customer(
        id = id,
        name = name,
        phone = phone,
        address = address,
        notes = notes,
        photoFileName = photoFile,
        photoFile = photoFile?.let(photoStore::fileFor),
        createdAt = createdAt,
        updatedAt = updatedAt,
        archived = archived,
        aadhaar = aadhaar,
    )
}
