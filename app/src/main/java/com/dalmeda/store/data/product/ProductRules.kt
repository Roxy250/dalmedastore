package com.dalmeda.store.data.product

import com.dalmeda.store.core.money.Money
import com.dalmeda.store.data.customer.CustomerName
import com.dalmeda.store.data.ledger.BulkTier
import com.dalmeda.store.data.ledger.Quantity

data class Category(val id: String, val name: String, val sortOrder: Int)

/** One way an item is sold: its own price, an optional label ("Small", "Large") and an optional barcode. */
data class Variant(
    val id: String,
    val label: String,
    val price: Money,
    val barcode: String?,
)

data class Product(
    val id: String,
    val categoryId: String?,
    val name: String,
    /** The price of the default (first) variant. */
    val price: Money,
    val unit: String?,
    /** All variants, default first. Never empty for a product read from the database. */
    val variants: List<Variant> = emptyList(),
    /** Bulk prices for the default variant: from this quantity upward, this price per unit. */
    val bulkTiers: List<BulkTier> = emptyList(),
) {
    val hasSeveralVariants: Boolean get() = variants.size > 1

    /** "Lux Soap (Large)", or just the name when the variant has no label. */
    fun nameFor(variant: Variant): String = if (variant.label.isBlank()) name else "$name (${variant.label})"

    /**
     * This product as one bill line for [variant]: the printed name, its price, and bulk prices only for the
     * default variant (the first one).
     */
    fun forVariant(variant: Variant): Product {
        val isDefault = variants.firstOrNull()?.id == variant.id
        return copy(name = nameFor(variant), price = variant.price, variants = listOf(variant), bulkTiers = if (isDefault) bulkTiers else emptyList())
    }

    /** The variant for a scanned barcode, if any. */
    fun variantWithBarcode(code: String): Variant? = variants.firstOrNull { it.barcode == code }
}

/** One extra variant row as typed in the form. */
data class VariantInput(val label: String, val price: String, val barcode: String = "")

data class ProductInput(
    val name: String,
    val price: String,
    val unit: String,
    val categoryId: String?,
    /** Further variants (the main price, label and barcode below are the default one). Blank rows are ignored. */
    val variants: List<VariantInput> = emptyList(),
    /** Bulk price rows as typed: quantity and price. Blank rows are ignored. */
    val tiers: List<TierInput> = emptyList(),
    /** Label and barcode of the default variant. Both optional. */
    val label: String = "",
    val barcode: String = "",
)

data class TierInput(val quantity: String, val price: String)

enum class ProductNameError { REQUIRED, TOO_LONG, DUPLICATE }
enum class ProductPriceError { REQUIRED, INVALID, ZERO }

data class ProductErrors(
    val name: ProductNameError? = null,
    val price: ProductPriceError? = null,
    /** A variant row has a bad price, two variants are identical, or the same barcode is typed twice. */
    val variants: Boolean = false,
    val tiers: Boolean = false,
    /** Name of the product that already uses a typed barcode (set by the repository). */
    val barcodeUsedBy: String? = null,
) {
    val hasErrors: Boolean get() = name != null || price != null || variants || tiers || barcodeUsedBy != null
}

/** A checked variant. The first one of a product is its default. */
data class ValidVariant(val label: String, val price: Money, val barcode: String?)

data class ValidProduct(
    val name: String,
    val nameNormalized: String,
    val price: Money,
    val unit: String?,
    val categoryId: String?,
    /** All variants, default first. */
    val variants: List<ValidVariant>,
    val bulkTiers: List<BulkTier> = emptyList(),
)

object ProductRules {
    const val MAX_NAME = 60
    const val MAX_UNIT = 12
    const val MAX_CATEGORY = 30
    const val MAX_VARIANTS = 20
    const val MAX_LABEL = 20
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
        val unit = input.unit.trim().take(MAX_UNIT).ifEmpty { null }
        val tiers = parseTiers(input.tiers, unit)
        val all = if (price == null) null else parseVariants(price, input.label, input.barcode, input.variants)
        val errors = ProductErrors(nameError, priceError, variants = price != null && all == null, tiers = tiers == null)
        if (errors.hasErrors || price == null || all == null || tiers == null) return null to errors
        return ValidProduct(
            name = name,
            nameNormalized = normalize(name),
            price = price,
            unit = unit,
            categoryId = input.categoryId,
            variants = all,
            bulkTiers = tiers,
        ) to errors
    }

    /**
     * Default variant first, then the typed rows (fully blank rows skipped). Returns null when a row has no valid
     * price, when two variants are identical (same label and price), when the same barcode is used twice, or when
     * there are too many. Two variants may share a price if their labels differ.
     */
    fun parseVariants(mainPrice: Money, mainLabel: String, mainBarcode: String, rows: List<VariantInput>): List<ValidVariant>? {
        val result = ArrayList<ValidVariant>()
        result += ValidVariant(cleanLabel(mainLabel), mainPrice, Barcode.normalise(mainBarcode))
        for (row in rows) {
            if (row.label.isBlank() && row.price.isBlank() && row.barcode.isBlank()) continue
            val m = Money.parse(row.price) ?: return null
            if (!m.isPositive) return null
            result += ValidVariant(cleanLabel(row.label), m, Barcode.normalise(row.barcode))
        }
        if (result.size > MAX_VARIANTS) return null
        val identical = result.groupBy { it.label.lowercase() to it.price }.any { it.value.size > 1 }
        val codes = result.mapNotNull { it.barcode }
        if (identical || codes.size != codes.toSet().size) return null
        return result
    }

    fun cleanLabel(text: String): String = CustomerName.clean(text).take(MAX_LABEL)

    /** Prices of a pre-variant product (v7 and older): the main price, then the extra ones, lowest first, no repeats. */
    fun legacyPrices(mainPaise: Long, extraCsv: String): List<Long> {
        val extras = extraCsv.split(',').mapNotNull { it.trim().toLongOrNull() }.filter { it > 0L && it != mainPaise }.distinct().sorted()
        return listOf(mainPaise) + extras.take(MAX_VARIANTS - 1)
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

    /** Category names: trimmed, 1..30 characters. */
    fun cleanCategoryName(input: String): String? =
        CustomerName.clean(input).takeIf { it.isNotEmpty() && it.length <= MAX_CATEGORY }
}
