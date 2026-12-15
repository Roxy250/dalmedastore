package com.dalmeda.store.data.ledger

import com.dalmeda.store.core.money.Money
import com.dalmeda.store.data.bill.BillItem
import com.dalmeda.store.data.product.ProductInput
import com.dalmeda.store.data.product.ProductRules
import com.dalmeda.store.data.product.TierInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceEngineTest {
    private val list = Money.ofRupees(50)
    private val tiers = listOf(BulkTier(3000, Money.ofRupees(48)), BulkTier(5000, Money.ofRupees(46)))

    @Test fun listPriceBelowFirstTier() {
        assertEquals(list, PriceEngine.priceFor(list, tiers, 1000))
        assertEquals(list, PriceEngine.priceFor(list, tiers, 2999))
    }

    @Test fun wholeLineGetsTierPrice() {
        assertEquals(Money.ofRupees(48), PriceEngine.priceFor(list, tiers, 3000))
        assertEquals(Money.ofRupees(48), PriceEngine.priceFor(list, tiers, 4500))
        assertEquals(Money.ofRupees(46), PriceEngine.priceFor(list, tiers, 5000))
        assertEquals(Money.ofRupees(46), PriceEngine.priceFor(list, tiers, 20_000))
    }

    @Test fun noTiersMeansListPrice() {
        assertEquals(list, PriceEngine.priceFor(list, emptyList(), 9000))
    }

    @Test fun discountIsTheDifferenceOnTheLine() {
        // 3 kg at ₹48 instead of ₹50 saves ₹6
        assertEquals(Money.ofRupees(6), PriceEngine.discount(list, Money.ofRupees(48), 3000))
        assertEquals(Money(150), PriceEngine.discount(list, Money.ofRupees(48), 750)) // 0.75 kg → ₹1.50
        assertEquals(Money.ZERO, PriceEngine.discount(list, list, 3000))
        // A price typed higher than the list price is not a discount
        assertEquals(Money.ZERO, PriceEngine.discount(list, Money.ofRupees(55), 3000))
    }

    @Test fun tiersRoundTripThroughStorage() {
        val stored = PriceEngine.encodeTiers(tiers.reversed())
        assertEquals("3000:4800;5000:4600", stored)
        assertEquals(tiers, PriceEngine.decodeTiers(stored))
        assertEquals(emptyList<BulkTier>(), PriceEngine.decodeTiers(""))
        assertEquals(emptyList<BulkTier>(), PriceEngine.decodeTiers("junk;1:x;0:5"))
    }

    @Test fun tierRowsParsedWithTheProductUnit() {
        val rows = listOf(TierInput("5", "46"), TierInput("3", "48"), TierInput("", ""))
        val parsed = ProductRules.parseTiers(rows, "kg")!!
        assertEquals(listOf(3000L, 5000L), parsed.map { it.minQuantityMilli })
        assertEquals(listOf(4800L, 4600L), parsed.map { it.price.paise })
    }

    @Test fun badTierRowsAreRejected() {
        assertNull(ProductRules.parseTiers(listOf(TierInput("3", "")), "kg"))
        assertNull(ProductRules.parseTiers(listOf(TierInput("", "48")), "kg"))
        assertNull(ProductRules.parseTiers(listOf(TierInput("x", "48")), "kg"))
        assertNull(ProductRules.parseTiers(listOf(TierInput("3", "0")), "kg"))
        assertNull(ProductRules.parseTiers((1..6).map { TierInput("$it", "10") }, "kg"))
    }

    @Test fun productValidationCarriesTiersAndExtraPrices() {
        val ok = ProductRules.validate(ProductInput("Dal", "50", "kg", null, "55", listOf(TierInput("3", "48")))).first!!
        assertEquals(listOf(4800L), ok.bulkTiers.map { it.price.paise })
        assertEquals(listOf(5500L), ok.extraPrices.map { it.paise })
        assertTrue(ProductRules.validate(ProductInput("Dal", "50", "kg", null, "", listOf(TierInput("3", "")))).second.tiers)
    }

    @Test fun manyExtraPricesAllowed() {
        val many = (11..30).joinToString(" ")
        assertEquals(20, ProductRules.parseExtraPrices(many, null)!!.size)
        assertNull(ProductRules.parseExtraPrices((11..40).joinToString(" "), null))
    }

    @Test fun billItemDiscountAndOldRowsLookUndiscounted() {
        val discounted = BillItem(null, "Dal", "kg", Money.ofRupees(48), 3000, Money.ofRupees(144), listPrice = Money.ofRupees(50))
        assertEquals(Money.ofRupees(6), discounted.discount)
        val old = BillItem(null, "Dal", "kg", Money.ofRupees(50), 3000, Money.ofRupees(150))
        assertEquals(Money.ZERO, old.discount)
    }
}
