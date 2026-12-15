package com.dalmeda.store.data.ledger

import com.dalmeda.store.core.money.Money

/** "From [minQuantityMilli] upward the unit price is [price]" (3 kg or more: ₹48 per kg). */
data class BulkTier(val minQuantityMilli: Long, val price: Money)

/**
 * The one place that decides which price a line is charged. Pure Kotlin, unit tested.
 * The whole line gets the tier price (3 kg at ₹48 is 3 × ₹48), not just the extra kilos.
 */
object PriceEngine {

    /** The price per unit for [quantityMilli]: the tier with the highest minimum that is reached, else [listPrice]. */
    fun priceFor(listPrice: Money, tiers: List<BulkTier>, quantityMilli: Long): Money =
        tiers.filter { it.minQuantityMilli <= quantityMilli }
            .maxByOrNull { it.minQuantityMilli }
            ?.price
            ?: listPrice

    /** What the customer saves on a line compared with the list price. Never negative. */
    fun discount(listPrice: Money, chargedPrice: Money, quantityMilli: Long): Money {
        val d = Quantity.lineTotal(listPrice, quantityMilli) - Quantity.lineTotal(chargedPrice, quantityMilli)
        return if (d.isPositive) d else Money.ZERO
    }

    /** Stored in the products table as "3000:4800;5000:4600" (quantity in thousandths : paise). */
    fun encodeTiers(tiers: List<BulkTier>): String =
        tiers.sortedBy { it.minQuantityMilli }.joinToString(";") { "${it.minQuantityMilli}:${it.price.paise}" }

    fun decodeTiers(stored: String): List<BulkTier> =
        stored.split(';').mapNotNull { part ->
            val bits = part.split(':')
            val q = bits.getOrNull(0)?.trim()?.toLongOrNull()
            val p = bits.getOrNull(1)?.trim()?.toLongOrNull()
            if (bits.size == 2 && q != null && p != null && q > 0 && p > 0) BulkTier(q, Money(p)) else null
        }.sortedBy { it.minQuantityMilli }
}
