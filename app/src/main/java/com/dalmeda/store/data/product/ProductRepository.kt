package com.dalmeda.store.data.product

import androidx.room.withTransaction
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.customer.CustomerSearch
import com.dalmeda.store.data.db.AppDatabase
import com.dalmeda.store.data.db.CategoryEntity
import com.dalmeda.store.data.db.ProductEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

sealed interface ProductSaveResult {
    data object Saved : ProductSaveResult
    data class Invalid(val errors: ProductErrors) : ProductSaveResult
}

sealed interface CategorySaveResult {
    data object Saved : CategorySaveResult
    data object InvalidName : CategorySaveResult
    data object Duplicate : CategorySaveResult
}

class ProductRepository(
    private val db: AppDatabase,
    private val time: TimeProvider,
) {
    private val dao = db.productDao()

    fun observeCategories(): Flow<List<Category>> =
        dao.observeCategories().map { rows -> rows.map { Category(it.id, it.name, it.sortOrder) } }

    fun observeProducts(query: String, categoryId: String?): Flow<List<Product>> =
        dao.observeProducts(CustomerSearch.escapeLike(ProductRules.normalize(query)), categoryId)
            .map { rows -> rows.map { it.toDomain() } }

    suspend fun getProduct(id: String): Product? = dao.getProduct(id)?.toDomain()

    /** Creates ([id] null) or updates a product. Duplicate names are rejected. */
    suspend fun saveProduct(id: String?, input: ProductInput): ProductSaveResult {
        val (valid, errors) = ProductRules.validate(input)
        if (valid == null) return ProductSaveResult.Invalid(errors)
        if (dao.findByNormalizedName(valid.nameNormalized, id ?: "") != null) {
            return ProductSaveResult.Invalid(ProductErrors(name = ProductNameError.DUPLICATE))
        }
        val now = time.nowMillis()
        val existing = id?.let { dao.getProduct(it) }
        if (existing == null) {
            dao.insertProduct(
                ProductEntity(
                    id = id ?: UUID.randomUUID().toString(),
                    categoryId = valid.categoryId,
                    name = valid.name,
                    nameNormalized = valid.nameNormalized,
                    pricePaise = valid.price.paise,
                    unit = valid.unit,
                    archived = false,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        } else {
            dao.updateProduct(
                existing.copy(
                    categoryId = valid.categoryId,
                    name = valid.name,
                    nameNormalized = valid.nameNormalized,
                    pricePaise = valid.price.paise,
                    unit = valid.unit,
                    updatedAt = now,
                )
            )
        }
        return ProductSaveResult.Saved
    }

    /** "Remove" keeps the row (old credit entries hold their own copy of name and price anyway). */
    suspend fun removeProduct(id: String) = dao.archiveProduct(id, time.nowMillis())

    suspend fun addCategory(name: String): CategorySaveResult {
        val clean = ProductRules.cleanCategoryName(name) ?: return CategorySaveResult.InvalidName
        if (dao.findCategoryByName(clean, "") != null) return CategorySaveResult.Duplicate
        val now = time.nowMillis()
        dao.insertCategory(CategoryEntity(UUID.randomUUID().toString(), clean, dao.maxCategorySortOrder() + 1, false, now, now))
        return CategorySaveResult.Saved
    }

    suspend fun renameCategory(id: String, name: String): CategorySaveResult {
        val clean = ProductRules.cleanCategoryName(name) ?: return CategorySaveResult.InvalidName
        if (dao.findCategoryByName(clean, id) != null) return CategorySaveResult.Duplicate
        dao.renameCategory(id, clean, time.nowMillis())
        return CategorySaveResult.Saved
    }

    /** Removes a category; its products stay, without a category. */
    suspend fun removeCategory(id: String) {
        val now = time.nowMillis()
        db.withTransaction {
            dao.clearCategory(id, now)
            dao.archiveCategory(id, now)
        }
    }

    private fun ProductEntity.toDomain() = Product(id, categoryId, name, Money(pricePaise), unit)
}
