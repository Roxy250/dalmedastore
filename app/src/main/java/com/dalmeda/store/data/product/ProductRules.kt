package com.dalmeda.store.data.product

import com.dalmeda.store.core.money.Money
import com.dalmeda.store.data.customer.CustomerName

data class Category(val id: String, val name: String, val sortOrder: Int)

data class Product(
    val id: String,
    val categoryId: String?,
    val name: String,
    val price: Money,
    val unit: String?,
    /** Other prices of the same item, lowest first. Empty for most products. */
    val extraPrices: List<Money> = emptyList(),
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
)

enum class ProductNameError { REQUIRED, TOO_LONG, DUPLICATE }
enum class ProductPriceError { REQUIRED, INVALID, ZERO }

data class ProductErrors(
    val name: ProductNameError? = null,
    val price: ProductPriceError? = null,
    val extraPrices: Boolean = false,
) {
    val hasErrors: Boolean get() = name != null || price != null || extraPrices
}

data class ValidProduct(
    val name: String,
    val nameNormalized: String,
    val price: Money,
    val unit: String?,
    val categoryId: String?,
    val extraPrices: List<Money> = emptyList(),
)

object ProductRules {
    const val MAX_NAME = 60
    const val MAX_UNIT = 12
    const val MAX_CATEGORY = 30
    const val MAX_EXTRA_PRICES = 6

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
        val errors = ProductErrors(nameError, priceError, extraPrices = extra == null)
        if (errors.hasErrors || price == null || extra == null) return null to errors
        return ValidProduct(
            name = name,
            nameNormalized = normalize(name),
            price = price,
            unit = input.unit.trim().take(MAX_UNIT).ifEmpty { null },
            categoryId = input.categoryId,
            extraPrices = extra,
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

    fun encodePrices(prices: List<Money>): String = prices.joinToString(",") { it.paise.toString() }

    fun decodePrices(stored: String): List<Money> =
        stored.split(',').mapNotNull { it.trim().toLongOrNull() }.filter { it > 0L }.map { Money(it) }

    /** Category names: trimmed, 1..30 characters. */
    fun cleanCategoryName(input: String): String? =
        CustomerName.clean(input).takeIf { it.isNotEmpty() && it.length <= MAX_CATEGORY }
}
