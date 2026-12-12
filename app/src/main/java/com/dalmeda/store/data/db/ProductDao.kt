package com.dalmeda.store.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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
          AND (:query = '' OR name_normalized LIKE '%' || :query || '%' ESCAPE '\')
        ORDER BY name_normalized ASC
        """
    )
    fun observeProducts(query: String, categoryId: String?): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProduct(id: String): ProductEntity?

    @Query("SELECT * FROM products WHERE archived = 0 AND name_normalized = :nameNormalized AND id != :excludeId LIMIT 1")
    suspend fun findByNormalizedName(nameNormalized: String, excludeId: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: ProductEntity)

    @Update
    suspend fun updateProduct(product: ProductEntity): Int

    @Query("UPDATE products SET archived = 1, updated_at = :now WHERE id = :id")
    suspend fun archiveProduct(id: String, now: Long)
}
