package com.dalmeda.store.feature.billing

import com.dalmeda.store.data.product.Barcode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.settings.AppSettings
import com.dalmeda.store.data.bill.BillItem
import com.dalmeda.store.data.bill.BillPdfWriter
import com.dalmeda.store.data.bill.BillRepository
import com.dalmeda.store.data.bill.NewBill
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.data.customer.CustomerRepository
import com.dalmeda.store.data.customer.QuickCustomerResult
import com.dalmeda.store.data.customer.CustomerSummary
import com.dalmeda.store.data.ledger.EntryRules
import com.dalmeda.store.data.ledger.LedgerRepository
import com.dalmeda.store.data.ledger.Quantity
import com.dalmeda.store.data.product.Category
import com.dalmeda.store.data.product.Product
import com.dalmeda.store.data.product.ProductRepository
import com.dalmeda.store.feature.entry.CustomItemResult
import com.dalmeda.store.feature.entry.buildCustomItem
import com.dalmeda.store.feature.entry.DraftItem
import com.dalmeda.store.feature.entry.plusMerged
import com.dalmeda.store.ui.navigation.NewBillRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.UUID

data class NewBillUiState(
    val isLoading: Boolean,
    val customer: Customer? = null,
    val balanceBefore: Money = Money.ZERO,
    val items: List<DraftItem> = emptyList(),
    /** Also add this bill to the customer's credit (the usual case in a credit shop). */
    val addToCredit: Boolean = true,
    val customerError: Boolean = false,
    val itemsMissing: Boolean = false,
    val quantityError: Boolean = false,
    val totalError: EntryRules.AmountError? = null,
    val isSaving: Boolean = false,
    val saveError: Boolean = false,
    /** Set when the bill is saved; the screen opens it. */
    val createdBillId: String? = null,
    /** True when changing the items of a saved bill. The customer and the credit choice cannot change then. */
    val isEditing: Boolean = false,
    val editingLabel: String = "",
) {
    val total: Money get() = Money.sum(items.mapNotNull { it.lineTotal })
}

@OptIn(ExperimentalCoroutinesApi::class)
class NewBillViewModel(
    handle: SavedStateHandle,
    private val customers: CustomerRepository,
    private val ledger: LedgerRepository,
    private val bills: BillRepository,
    private val pdfWriter: BillPdfWriter,
    private val settings: AppSettings,
    private val products: ProductRepository,
) : ViewModel() {

    private val route = handle.toRoute<NewBillRoute>()

    /** Same id for the life of this form, so a double tap on Generate makes only one bill. */
    private val billId: String = handle.get<String>(KEY_BILL_ID) ?: bills.newId().also { handle[KEY_BILL_ID] = it }

    var state by mutableStateOf(NewBillUiState(isLoading = route.customerId != null || route.editBillId != null))
        private set

    // ---- Customer picker ----
    private val _customerQuery = MutableStateFlow("")
    val customerQuery: StateFlow<String> = _customerQuery.asStateFlow()
    val customerResults: StateFlow<List<CustomerSummary>> = _customerQuery
        .flatMapLatest { customers.observeCustomers(it, includeArchived = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- Product picker ----
    private val _productQuery = MutableStateFlow("")
    val productQuery: StateFlow<String> = _productQuery.asStateFlow()
    private val _productCategory = MutableStateFlow<String?>(null)
    val productCategory: StateFlow<String?> = _productCategory.asStateFlow()
    val categories: StateFlow<List<Category>> = products.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val productResults: StateFlow<List<Product>> = combine(_productQuery, _productCategory) { q, c -> q to c }
        .flatMapLatest { (q, c) -> products.observeProducts(q, c) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        val editId = route.editBillId
        val id = route.customerId
        if (editId != null) {
            viewModelScope.launch {
                val bill = bills.getBill(editId)
                val customer = bill?.let { customers.getCustomer(it.customerId) }
                state = if (bill == null || customer == null) state.copy(isLoading = false)
                else state.copy(
                    isLoading = false,
                    customer = customer,
                    balanceBefore = ledger.getBalance(customer.id),
                    addToCredit = bill.ledgerEntryId != null,
                    isEditing = true,
                    editingLabel = bill.numberLabel,
                    items = bill.items.map {
                        DraftItem(UUID.randomUUID().toString(), null, it.name, it.unit, it.unitPrice, Quantity.format(it.quantityMilli), listPrice = it.listPrice, manual = true)
                    },
                )
            }
        } else if (id != null) {
            viewModelScope.launch {
                val customer = customers.getCustomer(id)
                state = if (customer == null) state.copy(isLoading = false)
                else state.copy(isLoading = false, customer = customer, balanceBefore = ledger.getBalance(customer.id))
            }
        }
    }

    fun onCustomerQueryChange(value: String) {
        _customerQuery.value = value.take(60)
    }

    /** Name of a customer just added from the search box; the screen shows a toast and clears it. */
    var customerAddedName by mutableStateOf<String?>(null)
        private set

    fun clearCustomerAdded() {
        customerAddedName = null
    }

    /** Rush-hour shortcut: add (or pick, if the name already exists) a customer from the typed name. */
    fun quickAddCustomer(name: String) {
        viewModelScope.launch {
            when (val r = customers.quickCreate(name)) {
                is QuickCustomerResult.Created -> {
                    state = state.copy(customer = r.customer, balanceBefore = Money.ZERO, customerError = false)
                    _customerQuery.value = ""
                    customerAddedName = r.customer.name
                }
                is QuickCustomerResult.Existing -> {
                    state = state.copy(customer = r.customer, balanceBefore = ledger.getBalance(r.customer.id), customerError = false)
                    _customerQuery.value = ""
                }
                QuickCustomerResult.Invalid -> Unit
            }
        }
    }

    fun selectCustomer(summary: CustomerSummary) {
        state = state.copy(customer = summary.customer, balanceBefore = summary.balance, customerError = false)
        _customerQuery.value = ""
    }

    fun clearCustomer() {
        if (state.isEditing) return
        state = state.copy(customer = null, balanceBefore = Money.ZERO)
    }

    fun onProductQueryChange(value: String) {
        _productQuery.value = value.take(60)
    }

    fun onProductCategoryChange(categoryId: String?) {
        _productCategory.value = categoryId
    }

    fun setAddToCredit(value: Boolean) {
        state = state.copy(addToCredit = value)
    }

    /** Adds [quantityMilli] of [product] (one by default) at its current price; the same product and price merge into one line. */
    fun addProduct(product: Product, quantityMilli: Long = Quantity.ONE) {
        val line = DraftItem(UUID.randomUUID().toString(), product.id, product.name, product.unit, product.price, Quantity.format(quantityMilli), listPrice = product.price, tiers = product.bulkTiers)
        state = state.copy(items = state.items.plusMerged(line), itemsMissing = false, quantityError = false, totalError = null)
    }

    /** For an item that is not in the Price List. Called from the dialog, which stays open if this is invalid. */
    suspend fun addCustomItem(name: String, quantity: String, price: String, barcode: String = ""): CustomItemResult =
        buildCustomItem(products, name, quantity, price, barcode)

    /**
     * A scanned or typed barcode. A known one adds that exact variant (one unit); [onFound] gets the printed
     * name. An unknown one goes to [onUnknown] so the screen can offer to add it as a new item.
     */
    fun onBarcode(raw: String, onFound: (String) -> Unit, onUnknown: (String) -> Unit) {
        val code = Barcode.normalise(raw) ?: return
        viewModelScope.launch {
            val hit = products.findByBarcode(code)
            if (hit == null) {
                onUnknown(code)
            } else {
                val line = hit.first.forVariant(hit.second)
                addProduct(line)
                _productQuery.value = ""
                onFound(line.name)
            }
        }
    }

    fun onCustomItemAdded(item: DraftItem) {
        // Show the whole list again, so the item just saved is visible in the picker.
        _productQuery.value = ""
        _productCategory.value = null
        state = state.copy(items = state.items.plusMerged(item), itemsMissing = false, quantityError = false, totalError = null)
    }

    fun setQuantityText(key: String, text: String) {
        val filtered = text.filter { it.isDigit() || it == '.' || it.lowercaseChar() in "kgml " }.take(12)
        state = state.copy(items = state.items.map { if (it.key == key) it.copy(quantityText = filtered).repriced() else it }, quantityError = false)
    }

    fun stepQuantity(key: String, up: Boolean) {
        val items = state.items.mapNotNull { item ->
            if (item.key != key) return@mapNotNull item
            val q = item.quantityMilli ?: Quantity.ONE
            val step = Quantity.stepFor(item.unit)
            val next = if (up) q + step else q - step
            if (next <= 0L) null else item.copy(quantityText = Quantity.format(minOf(next, Quantity.MAX))).repriced()
        }
        state = state.copy(items = items, quantityError = false)
    }

    /** Charge a hand-typed price on one line of this bill. The price list itself is never touched. */
    fun setManualPrice(key: String, price: Money) {
        state = state.copy(items = state.items.map { if (it.key == key) it.withManualPrice(price) else it })
    }

    /** Back to the price-list (or bulk) price on one line. */
    fun resetPrice(key: String) {
        state = state.copy(items = state.items.map { if (it.key == key) it.withListPrice() else it })
    }

    fun removeItem(key: String) {
        state = state.copy(items = state.items.filterNot { it.key == key })
    }

    /** Saves the bill (and the credit entry, if chosen) and writes its PDF. The screen then opens it. */
    fun generate(zone: ZoneId) {
        val s = state
        if (s.isSaving || s.createdBillId != null) return
        val customer = s.customer
        val missing = s.items.isEmpty()
        val badQuantity = s.items.any { it.quantityMilli == null }
        val totalError = if (!missing && !badQuantity) EntryRules.checkTotal(s.total) else null
        if (customer == null || missing || badQuantity || totalError != null) {
            state = s.copy(customerError = customer == null, itemsMissing = missing, quantityError = badQuantity, totalError = totalError)
            return
        }
        state = s.copy(isSaving = true, saveError = false)
        viewModelScope.launch {
            try {
                val lines = s.items.map { BillItem(it.productId, it.name, it.unit, it.unitPrice, it.quantityMilli!!, it.lineTotal!!, it.list) }
                val bill = if (s.isEditing) bills.update(route.editBillId!!, lines) else bills.create(
                    NewBill(
                        id = billId,
                        customerId = customer.id,
                        items = lines,
                        addToCredit = s.addToCredit,
                        shop = settings.shop.value,
                    )
                )
                // If writing the PDF fails, the bill is still saved; the bill screen re-creates the file.
                try {
                    pdfWriter.write(bill, zone)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // ignored on purpose, see above
                }
                state = state.copy(isSaving = false, createdBillId = bill.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = state.copy(isSaving = false, saveError = true)
            }
        }
    }

    fun dismissSaveError() {
        state = state.copy(saveError = false)
    }

    private companion object {
        const val KEY_BILL_ID = "bill_id"
    }
}
