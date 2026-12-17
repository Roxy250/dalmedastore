package com.dalmeda.store.feature.pricelist

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dalmeda.store.core.settings.AppSettings
import com.dalmeda.store.data.product.Category
import com.dalmeda.store.data.product.CategorySaveResult
import com.dalmeda.store.data.product.Product
import com.dalmeda.store.data.product.ProductErrors
import com.dalmeda.store.data.product.ProductInput
import com.dalmeda.store.data.product.ProductRepository
import com.dalmeda.store.data.product.ProductRules
import com.dalmeda.store.data.product.ProductSaveResult
import com.dalmeda.store.data.product.Barcode
import com.dalmeda.store.data.product.TierInput
import com.dalmeda.store.data.product.VariantInput
import com.dalmeda.store.data.ledger.Quantity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The product add/edit dialog. [id] is null when adding. */
data class ProductForm(
    val id: String?,
    val name: String = "",
    val price: String = "",
    val unit: String = "",
    /** Label and barcode of the default variant (the main price above). */
    val label: String = "",
    val barcode: String = "",
    /** Further variants. */
    val variants: List<VariantInput> = emptyList(),
    val tiers: List<TierInput> = emptyList(),
    val categoryId: String? = null,
    val errors: ProductErrors = ProductErrors(),
    val isSaving: Boolean = false,
)

enum class CategoryError { INVALID, DUPLICATE }

class PriceListViewModel(
    private val repository: ProductRepository,
    private val settings: AppSettings,
) : ViewModel() {

    /** While locked, nothing in the list can be added, changed or removed. */
    val locked: StateFlow<Boolean> = settings.priceListLocked

    fun setLocked(value: Boolean) = settings.setPriceListLocked(value)


    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _category = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _category.asStateFlow()

    val categories: StateFlow<List<Category>> = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** null until the first load, so the screen doesn't flash "no products". */
    @OptIn(ExperimentalCoroutinesApi::class)
    val products: StateFlow<List<Product>?> = combine(_query, _category) { q, c -> q to c }
        .flatMapLatest { (q, c) -> repository.observeProducts(q, c) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var form by mutableStateOf<ProductForm?>(null)
        private set

    var categoryError by mutableStateOf<CategoryError?>(null)
        private set

    var actionFailed by mutableStateOf(false)
        private set

    fun onQueryChange(value: String) {
        _query.value = value.take(60)
    }

    fun selectCategory(id: String?) {
        _category.value = id
    }

    // ---- Product form ----

    fun startAdd() {
        form = ProductForm(id = null, categoryId = _category.value)
    }

    fun startEdit(product: Product) {
        form = ProductForm(
            id = product.id,
            name = product.name,
            price = product.price.toPlainString(),
            unit = product.unit.orEmpty(),
            label = product.variants.firstOrNull()?.label.orEmpty(),
            barcode = product.variants.firstOrNull()?.barcode.orEmpty(),
            variants = product.variants.drop(1).map { VariantInput(it.label, it.price.toPlainString(), it.barcode.orEmpty()) },
            tiers = product.bulkTiers.map { TierInput(Quantity.format(it.minQuantityMilli), it.price.toPlainString()) },
            categoryId = product.categoryId,
        )
    }

    fun updateForm(transform: (ProductForm) -> ProductForm) {
        val f = form ?: return
        form = transform(f).let { it.copy(errors = clearChangedErrors(f, it)) }
    }

    private fun clearChangedErrors(old: ProductForm, new: ProductForm): ProductErrors = ProductErrors(
        name = if (old.name != new.name) null else new.errors.name,
        price = if (old.price != new.price) null else new.errors.price,
        variants = if (old.variants != new.variants || old.label != new.label || old.barcode != new.barcode || old.price != new.price) false else new.errors.variants,
        barcodeUsedBy = if (old.variants != new.variants || old.barcode != new.barcode) null else new.errors.barcodeUsedBy,
        tiers = if (old.tiers != new.tiers || old.unit != new.unit) false else new.errors.tiers,
    )

    fun addVariantRow() = updateForm {
        if (it.variants.size + 1 >= ProductRules.MAX_VARIANTS) it else it.copy(variants = it.variants + VariantInput("", ""))
    }

    fun changeVariantRow(index: Int, row: VariantInput) = updateForm { f ->
        f.copy(variants = f.variants.mapIndexed { i, r -> if (i == index) row else r })
    }

    fun removeVariantRow(index: Int) = updateForm { f -> f.copy(variants = f.variants.filterIndexed { i, _ -> i != index }) }

    /** A scanned or typed barcode for the default variant ([index] -1) or for further variant [index]. */
    fun setBarcode(index: Int, code: String) {
        val clean = Barcode.normalise(code).orEmpty()
        if (index < 0) updateForm { it.copy(barcode = clean) } else changeVariantRowBarcode(index, clean)
    }

    private fun changeVariantRowBarcode(index: Int, clean: String) = updateForm { f ->
        f.copy(variants = f.variants.mapIndexed { i, r -> if (i == index) r.copy(barcode = clean) else r })
    }

    fun addTierRow() = updateForm { if (it.tiers.size >= ProductRules.MAX_TIERS) it else it.copy(tiers = it.tiers + TierInput("", "")) }

    fun changeTierRow(index: Int, row: TierInput) = updateForm { f ->
        f.copy(tiers = f.tiers.mapIndexed { i, r -> if (i == index) row else r })
    }

    fun removeTierRow(index: Int) = updateForm { f -> f.copy(tiers = f.tiers.filterIndexed { i, _ -> i != index }) }

    fun cancelForm() {
        form = null
    }

    fun saveForm() {
        val f = form ?: return
        if (f.isSaving) return
        form = f.copy(isSaving = true)
        viewModelScope.launch {
            try {
                when (val r = repository.saveProduct(f.id, ProductInput(f.name, f.price, f.unit, f.categoryId, f.variants, f.tiers, f.label, f.barcode))) {
                    is ProductSaveResult.Saved -> form = null
                    is ProductSaveResult.Invalid -> form = f.copy(errors = r.errors, isSaving = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                form = f.copy(isSaving = false)
                actionFailed = true
            }
        }
    }

    fun removeProduct(id: String) {
        form = null
        launchSafely { repository.removeProduct(id) }
    }

    // ---- Categories ----

    /** "Add" in the product form's category menu: creates the category and selects it for the product being edited. */
    fun addCategoryAndSelect(name: String, onDone: () -> Unit) {
        categoryError = null
        viewModelScope.launch {
            try {
                when (repository.addCategory(name)) {
                    CategorySaveResult.Saved -> {
                        val clean = ProductRules.cleanCategoryName(name)
                        val created = repository.observeCategories().first().firstOrNull { it.name == clean }
                        if (created != null) updateForm { it.copy(categoryId = created.id) }
                        onDone()
                    }
                    CategorySaveResult.InvalidName -> categoryError = CategoryError.INVALID
                    CategorySaveResult.Duplicate -> categoryError = CategoryError.DUPLICATE
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionFailed = true
            }
        }
    }

    fun addCategory(name: String, onDone: () -> Unit) = saveCategory(onDone) { repository.addCategory(name) }

    fun renameCategory(id: String, name: String, onDone: () -> Unit) = saveCategory(onDone) { repository.renameCategory(id, name) }

    fun removeCategory(id: String) {
        if (_category.value == id) _category.value = null
        launchSafely { repository.removeCategory(id) }
    }

    fun clearCategoryError() {
        categoryError = null
    }

    fun dismissActionFailed() {
        actionFailed = false
    }

    private fun saveCategory(onDone: () -> Unit, block: suspend () -> CategorySaveResult) {
        categoryError = null
        viewModelScope.launch {
            try {
                when (block()) {
                    CategorySaveResult.Saved -> onDone()
                    CategorySaveResult.InvalidName -> categoryError = CategoryError.INVALID
                    CategorySaveResult.Duplicate -> categoryError = CategoryError.DUPLICATE
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionFailed = true
            }
        }
    }

    private fun launchSafely(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionFailed = true
            }
        }
    }
}
