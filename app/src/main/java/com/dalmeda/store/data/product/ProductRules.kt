package com.dalmeda.store.data.product

import com.dalmeda.store.core.money.Money
import com.dalmeda.store.data.customer.CustomerName
import com.dalmeda.store.data.ledger.BulkTier
import com.dalmeda.store.data.ledger.Quantity

data class Category(val id: String, val name: String, val sortOrder: Int)

data class Product(
    val id: String,
    val categoryId: String?,
    val name: String,
    val price: Money,
    val unit: String?,
    /** Other prices of the same item, lowest first. Empty for most products. */
    val extraPrices: List<Money> = emptyList(),
    /** Bulk prices for the usual price: from this quantity upward, this price per unit. */
    val bulkTiers: List<BulkTier> = emptyList(),
) {
    /** The usual price first, then the others. */
    val allPrices: List<Money> get() = listOf(price) + extraPrices
}

data class ProductInput(
    val name: String,
    val price: String,
    val unit: String,
    val categoryId: String?,
    /** Other prices typed as "35, 50". Optional. */
    val extraPrices: String = "",
    /** Bulk price rows as typed: quantity and price. Blank rows are ignored. */
    val tiers: List<TierInput> = emptyList(),
)

data class TierInput(val quantity: String, val price: String)

enum class ProductNameError { REQUIRED, TOO_LONG, DUPLICATE }
enum class ProductPriceError { REQUIRED, INVALID, ZERO }

data class ProductErrors(
    val name: ProductNameError? = null,
    val price: ProductPriceError? = null,
    val extraPrices: Boolean = false,
    val tiers: Boolean = false,
) {
    val hasErrors: Boolean get() = name != null || price != null || extraPrices || tiers
}

data class ValidProduct(
    val name: String,
    val nameNormalized: String,
    val price: Money,
    val unit: String?,
    val categoryId: String?,
    val extraPrices: List<Money> = emptyList(),
    val bulkTiers: List<BulkTier> = emptyList(),
)

object ProductRules {
    const val MAX_NAME = 60
    const val MAX_UNIT = 12
    const val MAX_CATEGORY = 30
    const val MAX_EXTRA_PRICES = 20
    const val MAX_TIERS = 5

    /** Units offered as one-tap chips; any short text is allowed. */
    val COMMON_UNITS = listOf("pc", "kg", "g", "L", "ml", "pkt", "dozen")

    fun normalize(name: String): String = CustomerName.normalize(name)

    fun validate(input: ProductInput): Pair<ValidProduct?, ProductErrors> {
        val name = CustomerName.clean(input.name)
        val nameError = when {
            name.isEmpty() -> ProductNameError.REQUIRED
            name.length > MAX_NAME -> ProductNameError.TOO_LONG
            else -> null
        }
        val priceError: ProductPriceError?
        val price: Money?
        if (input.price.isBlank()) {
            price = null; priceError = ProductPriceError.REQUIRED
        } else {
            price = Money.parse(input.price)
            priceError = when {
                price == null -> ProductPriceError.INVALID
                price.isZero -> ProductPriceError.ZERO
                else -> null
            }
        }
        val extra = parseExtraPrices(input.extraPrices, price)
        val unit = input.unit.trim().take(MAX_UNIT).ifEmpty { null }
        val tiers = parseTiers(input.tiers, unit)
        val errors = ProductErrors(nameError, priceError, extraPrices = extra == null, tiers = tiers == null)
        if (errors.hasErrors || price == null || extra == null || tiers == null) return null to errors
        return ValidProduct(
            name = name,
            nameNormalized = normalize(name),
            price = price,
            unit = unit,
            categoryId = input.categoryId,
            extraPrices = extra,
            bulkTiers = tiers,
        ) to errors
    }

    /**
     * "35, 50" → [₹35, ₹50]. Blank = none. Prices equal to [main] or repeated are ignored.
     * Returns null when something is not a valid price, or there are too many.
     */
    fun parseExtraPrices(text: String, main: Money?): List<Money>? {
        val tokens = text.split(',', ';', '/', ' ', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        val result = ArrayList<Money>()
        for (t in tokens) {
            val m = Money.parse(t) ?: return null
            if (!m.isPositive) return null
            if (m != main && m !in result) result += m
        }
        if (result.size > MAX_EXTRA_PRICES) return null
        return result.sorted()
    }

    /**
     * Bulk rows → tiers, lowest quantity first. Fully blank rows are skipped. Returns null when a row is half
     * filled, has a quantity or price that cannot be read, or there are too many rows.
     */
    fun parseTiers(rows: List<TierInput>, unit: String?): List<BulkTier>? {
        val result = LinkedHashMap<Long, BulkTier>()
        for (row in rows) {
            if (row.quantity.isBlank() && row.price.isBlank()) continue
            val q = Quantity.parseWithUnit(row.quantity, unit) ?: return null
            val p = Money.parse(row.price) ?: return null
            if (q <= 0L || !p.isPositive) return null
            result[q] = BulkTier(q, p)
        }
        if (result.size > MAX_TIERS) return null
        return result.values.sortedBy { it.minQuantityMilli }
    }

    fun encodePrices(prices: List<Money>): String = prices.joinToString(",") { it.paise.toString() }

    fun decodePrices(stored: String): List<Money> =
        stored.split(',').mapNotNull { it.trim().toLongOrNull() }.filter { it > 0L }.map { Money(it) }

    /** Category names: trimmed, 1..30 characters. */
    fun cleanCategoryName(input: String): String? =
        CustomerName.clean(input).takeIf { it.isNotEmpty() && it.length <= MAX_CATEGORY }
}
