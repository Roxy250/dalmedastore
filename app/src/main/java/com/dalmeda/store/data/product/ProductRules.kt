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
)

data class ProductInput(val name: String, val price: String, val unit: String, val categoryId: String?)

enum class ProductNameError { REQUIRED, TOO_LONG, DUPLICATE }
enum class ProductPriceError { REQUIRED, INVALID, ZERO }

data class ProductErrors(val name: ProductNameError? = null, val price: ProductPriceError? = null) {
    val hasErrors: Boolean get() = name != null || price != null
}

data class ValidProduct(
    val name: String,
    val nameNormalized: String,
    val price: Money,
    val unit: String?,
    val categoryId: String?,
)

object ProductRules {
    const val MAX_NAME = 60
    const val MAX_UNIT = 12
    const val MAX_CATEGORY = 30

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
        val errors = ProductErrors(nameError, priceError)
        if (errors.hasErrors || price == null) return null to errors
        return ValidProduct(
            name = name,
            nameNormalized = normalize(name),
            price = price,
            unit = input.unit.trim().take(MAX_UNIT).ifEmpty { null },
            categoryId = input.categoryId,
        ) to errors
    }

    /** Category names: trimmed, 1..30 characters. */
    fun cleanCategoryName(input: String): String? =
        CustomerName.clean(input).takeIf { it.isNotEmpty() && it.length <= MAX_CATEGORY }
}
