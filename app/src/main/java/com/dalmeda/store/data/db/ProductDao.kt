package com.dalmeda.store.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {

    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sort_order ASC, name COLLATE NOCASE ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM categories")
    suspend fun maxCategorySortOrder(): Int

    @Query("SELECT * FROM categories WHERE archived = 0 AND name = :name COLLATE NOCASE AND id != :excludeId LIMIT 1")
    suspend fun findCategoryByName(name: String, excludeId: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: CategoryEntity)

    @Query("UPDATE categories SET name = :name, updated_at = :now WHERE id = :id")
    suspend fun renameCategory(id: String, name: String, now: Long)

    @Query("UPDATE categories SET archived = 1, updated_at = :now WHERE id = :id")
    suspend fun archiveCategory(id: String, now: Long)

    @Query("UPDATE products SET category_id = NULL, updated_at = :now WHERE category_id = :categoryId")
    suspend fun clearCategory(categoryId: String, now: Long)

    /**
     * Active products. [categoryId] null = all categories. [query] must be normalised and LIKE-escaped.
     */
    @Query(
        """
        SELECT * FROM products
        WHERE archived = 0
          AND (:categoryId IS NULL OR category_id = :categoryId)
          AND (:query = '' OR name_normalized LIKE '%' || :query || '%' ESCAPE '\'
               OR id IN (SELECT product_id FROM product_variants WHERE barcode LIKE '%' || :query || '%' ESCAPE '\'))
        ORDER BY name_normalized ASC
        """
    )
    @Transaction
    fun observeProducts(query: String, categoryId: String?): Flow<List<ProductWithVariants>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProduct(id: String): ProductEntity?

    @Query("SELECT * FROM products WHERE id = :id")
    @Transaction
    suspend fun getProductWithVariants(id: String): ProductWithVariants?

    /** The active product that owns [barcode], if any. */
    @Query(
        """
        SELECT p.* FROM products p JOIN product_variants v ON v.product_id = p.id
        WHERE v.barcode = :barcode AND p.archived = 0 LIMIT 1
        """
    )
    @Transaction
    suspend fun findProductByBarcode(barcode: String): ProductWithVariants?

    /** An active product other than [excludeProductId] that already uses [barcode]. */
    @Query(
        """
        SELECT p.* FROM products p JOIN product_variants v ON v.product_id = p.id
        WHERE v.barcode = :barcode AND p.archived = 0 AND p.id != :excludeProductId LIMIT 1
        """
    )
    suspend fun findBarcodeOwner(barcode: String, excludeProductId: String): ProductEntity?

    @Query("DELETE FROM product_variants WHERE product_id = :productId")
    suspend fun deleteVariants(productId: String)

    /** Frees the barcodes of a removed product so they can be used again. */
    @Query("UPDATE product_variants SET barcode = NULL WHERE product_id = :productId")
    suspend fun clearBarcodes(productId: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVariants(variants: List<VariantEntity>)

    @Query("SELECT * FROM products WHERE archived = 0 AND name_normalized = :nameNormalized AND id != :excludeId LIMIT 1")
    suspend fun findByNormalizedName(nameNormalized: String, excludeId: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: ProductEntity)

    @Update
    suspend fun updateProduct(product: ProductEntity): Int

    @Query("UPDATE products SET archived = 1, updated_at = :now WHERE id = :id")
    suspend fun archiveProduct(id: String, now: Long)
}
