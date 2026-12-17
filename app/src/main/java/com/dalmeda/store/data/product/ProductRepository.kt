package com.dalmeda.store.data.product

import androidx.room.withTransaction
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.customer.CustomerSearch
import com.dalmeda.store.data.db.AppDatabase
import com.dalmeda.store.data.db.CategoryEntity
import com.dalmeda.store.data.db.ProductEntity
import com.dalmeda.store.data.db.ProductWithVariants
import com.dalmeda.store.data.db.VariantEntity
import com.dalmeda.store.data.ledger.PriceEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

sealed interface ProductSaveResult {
    /** [id] is the saved product, so a bill line can point at it. */
    data class Saved(val id: String) : ProductSaveResult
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

    suspend fun getProduct(id: String): Product? = dao.getProductWithVariants(id)?.toDomain()

    /** The product and variant that own a scanned or typed barcode, or null when the shop has none. */
    suspend fun findByBarcode(raw: String): Pair<Product, Variant>? {
        val code = Barcode.normalise(raw) ?: return null
        val product = dao.findProductByBarcode(code)?.toDomain() ?: return null
        val variant = product.variantWithBarcode(code) ?: return null
        return product to variant
    }

    /** Creates ([id] null) or updates a product with its variants. Duplicate names and barcodes are rejected. */
    suspend fun saveProduct(id: String?, input: ProductInput): ProductSaveResult {
        val (valid, errors) = ProductRules.validate(input)
        if (valid == null) return ProductSaveResult.Invalid(errors)
        if (dao.findByNormalizedName(valid.nameNormalized, id ?: "") != null) {
            return ProductSaveResult.Invalid(ProductErrors(name = ProductNameError.DUPLICATE))
        }
        for (v in valid.variants) {
            val code = v.barcode ?: continue
            dao.findBarcodeOwner(code, id ?: "")?.let { return ProductSaveResult.Invalid(ProductErrors(barcodeUsedBy = it.name)) }
        }
        val now = time.nowMillis()
        val savedId = id ?: UUID.randomUUID().toString()
        db.withTransaction {
            val existing = id?.let { dao.getProduct(it) }
            if (existing == null) {
                dao.insertProduct(
                    ProductEntity(
                        id = savedId,
                        categoryId = valid.categoryId,
                        name = valid.name,
                        nameNormalized = valid.nameNormalized,
                        pricePaise = valid.price.paise,
                        unit = valid.unit,
                        archived = false,
                        createdAt = now,
                        updatedAt = now,
                        bulkTiers = PriceEngine.encodeTiers(valid.bulkTiers),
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
                        extraPrices = "",
                        bulkTiers = PriceEngine.encodeTiers(valid.bulkTiers),
                    )
                )
            }
            // Old rows are removed first so a barcode moving between variants of this product never clashes.
            dao.deleteVariants(savedId)
            dao.insertVariants(valid.variants.mapIndexed { i, v ->
                VariantEntity(UUID.randomUUID().toString(), savedId, v.label, v.price.paise, v.barcode, i, now, now)
            })
        }
        return ProductSaveResult.Saved(savedId)
    }

    /**
     * For an item typed while billing. A new name becomes a new product. A name that is already in the list is
     * not refused: a different price is added to that product as another variant (₹10 and ₹35 soap), so the
     * shopkeeper never has to leave the bill. [barcode] (from a scan that matched nothing) goes on the new item,
     * or on the added variant.
     */
    suspend fun saveOrAddPrice(input: ProductInput): ProductSaveResult {
        val (valid, errors) = ProductRules.validate(input)
        if (valid == null) return ProductSaveResult.Invalid(errors)
        val existing = dao.findByNormalizedName(valid.nameNormalized, "") ?: return saveProduct(null, input)
        val product = dao.getProductWithVariants(existing.id)?.toDomain() ?: return saveProduct(null, input)
        val code = valid.variants.first().barcode
        if (code != null) dao.findBarcodeOwner(code, "")?.let { return ProductSaveResult.Invalid(ProductErrors(barcodeUsedBy = it.name)) }
        val known = product.variants.any { it.price == valid.price }
        if ((!known || code != null) && product.variants.size < ProductRules.MAX_VARIANTS) {
            val now = time.nowMillis()
            dao.insertVariants(listOf(VariantEntity(UUID.randomUUID().toString(), existing.id, "", valid.price.paise, code, product.variants.size, now, now)))
            dao.updateProduct(existing.copy(updatedAt = now))
        }
        return ProductSaveResult.Saved(existing.id)
    }

    /** "Remove" keeps the row (old credit entries hold their own copy of name and price anyway). */
    suspend fun removeProduct(id: String) {
        db.withTransaction {
            dao.archiveProduct(id, time.nowMillis())
            dao.clearBarcodes(id)
        }
    }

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

    private fun ProductWithVariants.toDomain(): Product {
        val vs = variants.sortedBy { it.sortOrder }.map { Variant(it.id, it.label, Money(it.pricePaise), it.barcode) }
        // A product with no variant rows (cannot happen after v8) still sells at its own price.
        val all = vs.ifEmpty { listOf(Variant(product.id, "", Money(product.pricePaise), null)) }
        return Product(product.id, product.categoryId, product.name, all.first().price, product.unit, all, PriceEngine.decodeTiers(product.bulkTiers))
    }
}
