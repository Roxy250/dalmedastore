package com.dalmeda.store.feature.entry

import com.dalmeda.store.data.product.Barcode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.data.customer.CustomerRepository
import com.dalmeda.store.data.customer.QuickCustomerResult
import com.dalmeda.store.data.customer.CustomerSummary
import com.dalmeda.store.data.ledger.EntryItem
import com.dalmeda.store.data.ledger.EntryRules
import com.dalmeda.store.data.ledger.EntryType
import com.dalmeda.store.data.ledger.LedgerEntry
import com.dalmeda.store.data.ledger.LedgerRepository
import com.dalmeda.store.data.ledger.NewEntry
import com.dalmeda.store.data.ledger.BulkTier
import com.dalmeda.store.data.ledger.PriceEngine
import com.dalmeda.store.data.ledger.Quantity
import com.dalmeda.store.data.product.Category
import com.dalmeda.store.data.product.Product
import com.dalmeda.store.data.product.ProductRepository
import com.dalmeda.store.ui.navigation.EntryRoute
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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/** A product line being added to a credit entry. */
data class DraftItem(
    val key: String,
    val productId: String?,
    val name: String,
    val unit: String?,
    val unitPrice: Money,
    val quantityText: String,
    /** Price-list price. Null means the same as [unitPrice] (nothing to compare with). */
    val listPrice: Money? = null,
    /** Bulk prices that apply to [listPrice]. Empty for most items. */
    val tiers: List<BulkTier> = emptyList(),
    /** True once the price was typed by hand: bulk prices then leave the line alone. */
    val manual: Boolean = false,
) {
    val quantityMilli: Long? get() = Quantity.parseWithUnit(quantityText, unit)
    val lineTotal: Money? get() = quantityMilli?.let { Quantity.lineTotal(unitPrice, it) }

    /** The price-list price this line is compared with. */
    val list: Money get() = listPrice ?: unitPrice

    /** What the customer saves on this line. */
    val discount: Money get() = quantityMilli?.let { PriceEngine.discount(list, unitPrice, it) } ?: Money.ZERO

    /** Applies bulk pricing for the current quantity. Lines with a hand-typed price are left alone. */
    fun repriced(): DraftItem {
        if (manual) return this
        val lp = listPrice ?: return this
        val q = quantityMilli ?: return this
        val price = PriceEngine.priceFor(lp, tiers, q)
        return if (price == unitPrice) this else copy(unitPrice = price)
    }

    /** Charge [price] on this line, whatever the price list or bulk rules say. */
    fun withManualPrice(price: Money): DraftItem = copy(listPrice = list, unitPrice = price, manual = true)

    /** Back to the price-list price (or the bulk price for the quantity). */
    fun withListPrice(): DraftItem = copy(manual = false, unitPrice = list).repriced()
}

/**
 * Adds [item], or adds its quantity to the line for the same product at the same list price, then re-applies
 * bulk prices. Lines with a hand-typed price are never merged into.
 */
fun List<DraftItem>.plusMerged(item: DraftItem): List<DraftItem> {
    val existing = item.productId?.let { id -> firstOrNull { it.productId == id && it.name == item.name && !it.manual && it.list == item.list } }
    val merged = if (existing == null) this + item else {
        val q = (existing.quantityMilli ?: 0L) + (item.quantityMilli ?: 0L)
        map { if (it.key == existing.key) it.copy(quantityText = Quantity.format(minOf(q, Quantity.MAX))) else it }
    }
    return merged.map { it.repriced() }
}

/** Quantity already on the list per product (all prices together), for the "Added" tag in the picker. */
fun List<DraftItem>.addedQuantities(): Map<String, Long> =
    filter { it.productId != null && it.quantityMilli != null }
        .groupBy { it.productId!! }
        .mapValues { (_, lines) -> lines.sumOf { it.quantityMilli ?: 0L } }

enum class EntryProblem { CUSTOMER_NOT_FOUND, ENTRY_NOT_FOUND, ALREADY_REVERSED }

data class EntryUiState(
    val isLoading: Boolean,
    val isCorrection: Boolean,
    val type: EntryType,
    val occurredAt: Long,
    val customer: Customer? = null,
    /** Balance before this entry (for a correction: without the entry being corrected). */
    val balanceBefore: Money = Money.ZERO,
    val amountText: String = "",
    val items: List<DraftItem> = emptyList(),
    val note: String = "",
    val reason: String = "",
    val customerError: Boolean = false,
    val amountError: EntryRules.AmountError? = null,
    val itemsError: Boolean = false,
    val reasonError: Boolean = false,
    val dateError: Boolean = false,
    val warnings: List<EntryRules.Warning> = emptyList(),
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val saveError: Boolean = false,
    val problem: EntryProblem? = null,
) {
    /** Products are only used on credit entries. */
    val usesItems: Boolean get() = type == EntryType.CREDIT && items.isNotEmpty()

    val itemsTotal: Money get() = Money.sum(items.mapNotNull { it.lineTotal })

    /** The amount that will be saved, if it can be worked out. */
    val effectiveAmount: Money?
        get() = if (usesItems) itemsTotal.takeIf { it.isPositive } else EntryRules.parseAmount(amountText).first
}

@OptIn(ExperimentalCoroutinesApi::class)
class EntryViewModel(
    private val handle: SavedStateHandle,
    private val customers: CustomerRepository,
    private val ledger: LedgerRepository,
    private val products: ProductRepository,
    private val time: TimeProvider,
    settings: com.dalmeda.store.core.settings.AppSettings,
) : ViewModel() {

    /** When the Price List is locked, items added on the fly are not saved into it. */
    val priceListLocked: kotlinx.coroutines.flow.StateFlow<Boolean> = settings.priceListLocked

    private val route = handle.toRoute<EntryRoute>()
    private val correctsEntryId: String? = route.correctsEntryId

    /** Same id for the life of this form (survives rotation), so Save can't create duplicates. */
    private val entryId: String = handle.get<String>(KEY_ENTRY_ID) ?: ledger.newId().also { handle[KEY_ENTRY_ID] = it }

    var state by mutableStateOf(
        EntryUiState(
            isLoading = route.customerId != null || correctsEntryId != null,
            isCorrection = correctsEntryId != null,
            type = if (route.type == EntryType.PAYMENT.name) EntryType.PAYMENT else EntryType.CREDIT,
            occurredAt = time.nowMillis(),
        )
    )
        private set

    private var original: LedgerEntry? = null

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
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        if (correctsEntryId != null) {
            val entry = ledger.getEntry(correctsEntryId)
            if (entry == null || entry.type == EntryType.REVERSAL) {
                state = state.copy(isLoading = false, problem = EntryProblem.ENTRY_NOT_FOUND); return
            }
            if (ledger.isReversed(entry.id)) {
                state = state.copy(isLoading = false, problem = EntryProblem.ALREADY_REVERSED); return
            }
            val customer = customers.getCustomer(entry.customerId)
            if (customer == null) {
                state = state.copy(isLoading = false, problem = EntryProblem.CUSTOMER_NOT_FOUND); return
            }
            original = entry
            state = state.copy(
                isLoading = false,
                customer = customer,
                balanceBefore = ledger.getBalance(customer.id) - entry.delta,
                type = entry.type,
                amountText = if (entry.items.isEmpty()) entry.amount.toPlainString() else "",
                items = entry.items.map {
                    DraftItem(UUID.randomUUID().toString(), it.productId, it.name, it.unit, it.unitPrice, Quantity.format(it.quantityMilli), listPrice = it.listPrice, manual = true)
                },
                note = entry.note.orEmpty(),
                occurredAt = entry.occurredAt,
            )
        } else if (route.customerId != null) {
            val customer = customers.getCustomer(route.customerId)
            state = if (customer == null) {
                state.copy(isLoading = false, problem = EntryProblem.CUSTOMER_NOT_FOUND)
            } else {
                state.copy(isLoading = false, customer = customer, balanceBefore = ledger.getBalance(customer.id))
            }
        }
    }

    // ---- Customer ----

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
        if (state.isCorrection) return
        state = state.copy(customer = null, balanceBefore = Money.ZERO)
    }

    // ---- Fields ----

    fun setType(type: EntryType) {
        if (type == EntryType.REVERSAL) return
        state = state.copy(type = type, amountError = null, itemsError = false)
    }

    fun onAmountChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' || it == ',' }.take(14)
        state = state.copy(amountText = filtered, amountError = null)
    }

    fun onNoteChange(value: String) {
        state = state.copy(note = value.take(200))
    }

    fun onReasonChange(value: String) {
        state = state.copy(reason = value.take(200), reasonError = false)
    }

    /** Sets the entry date; keeps the current time of day so same-day order stays natural. */
    fun setDate(date: LocalDate) {
        val zone = time.zone()
        val now = time.nowMillis()
        val nowTime = Instant.ofEpochMilli(now).atZone(zone).toLocalTime()
        val millis = date.atTime(if (date == time.today()) nowTime else LocalTime.of(nowTime.hour, nowTime.minute))
            .atZone(zone).toInstant().toEpochMilli()
        state = state.copy(occurredAt = minOf(millis, now), dateError = false)
    }

    // ---- Items ----

    fun onProductQueryChange(value: String) {
        _productQuery.value = value.take(60)
    }

    fun onProductCategoryChange(categoryId: String?) {
        _productCategory.value = categoryId
    }

    /** Adds [quantityMilli] of [product] (one by default) at its current price; the same product and price merge into one line. */
    fun addProduct(product: Product, quantityMilli: Long = Quantity.ONE) {
        val line = DraftItem(UUID.randomUUID().toString(), product.id, product.name, product.unit, product.price, Quantity.format(quantityMilli), listPrice = product.price, tiers = product.bulkTiers)
        state = state.copy(items = state.items.plusMerged(line), itemsError = false, amountError = null)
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
        state = state.copy(items = state.items.plusMerged(item), itemsError = false, amountError = null)
    }

    fun setQuantityText(key: String, text: String) {
        val filtered = text.filter { it.isDigit() || it == '.' || it.lowercaseChar() in "kgml " }.take(12)
        state = state.copy(items = state.items.map { if (it.key == key) it.copy(quantityText = filtered).repriced() else it }, itemsError = false)
    }

    fun stepQuantity(key: String, up: Boolean) {
        val items = state.items.mapNotNull { item ->
            if (item.key != key) return@mapNotNull item
            val q = item.quantityMilli ?: Quantity.ONE
            val step = Quantity.stepFor(item.unit)
            val next = if (up) q + step else q - step
            when {
                next <= 0L -> null // stepping below 1 removes the line
                else -> item.copy(quantityText = Quantity.format(minOf(next, Quantity.MAX))).repriced()
            }
        }
        state = state.copy(items = items, itemsError = false)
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

    // ---- Save ----

    fun save(confirmed: Boolean = false) {
        val s = state
        if (s.isSaving || s.isLoading || s.saved || s.problem != null) return
        val customer = s.customer
        var amount: Money? = null
        var amountError: EntryRules.AmountError? = null
        var itemsError = false

        if (s.usesItems) {
            if (s.items.any { it.quantityMilli == null }) itemsError = true
            else {
                amountError = EntryRules.checkTotal(s.itemsTotal)
                if (amountError == null) amount = s.itemsTotal
            }
        } else {
            val (a, e) = EntryRules.parseAmount(s.amountText)
            amount = a; amountError = e
        }
        val reasonError = s.isCorrection && !EntryRules.isReasonValid(s.reason)
        val dateError = EntryRules.isInFuture(s.occurredAt, time.nowMillis())

        if (customer == null || amount == null || itemsError || reasonError || dateError) {
            state = s.copy(
                customerError = customer == null,
                amountError = amountError,
                itemsError = itemsError,
                reasonError = reasonError,
                dateError = dateError,
            )
            return
        }

        if (!confirmed) {
            val warnings = EntryRules.warnings(s.type, amount, s.balanceBefore)
            if (warnings.isNotEmpty()) {
                state = s.copy(warnings = warnings)
                return
            }
        }

        val newEntry = NewEntry(
            id = entryId,
            customerId = customer.id,
            type = s.type,
            amount = amount,
            note = s.note.trim().ifEmpty { null },
            occurredAt = s.occurredAt,
            items = if (s.usesItems) s.items.map {
                EntryItem(it.productId, it.name, it.unit, it.unitPrice, it.quantityMilli!!, it.lineTotal!!, it.list)
            } else emptyList(),
        )
        state = s.copy(isSaving = true, warnings = emptyList(), saveError = false)
        viewModelScope.launch {
            try {
                val orig = original
                if (orig != null) ledger.correct(orig.id, newEntry, s.reason) else ledger.add(newEntry)
                state = state.copy(isSaving = false, saved = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = state.copy(isSaving = false, saveError = true)
            }
        }
    }

    fun dismissWarnings() {
        state = state.copy(warnings = emptyList())
    }

    fun dismissSaveError() {
        state = state.copy(saveError = false)
    }

    private companion object {
        const val KEY_ENTRY_ID = "entry_id"
    }
}
