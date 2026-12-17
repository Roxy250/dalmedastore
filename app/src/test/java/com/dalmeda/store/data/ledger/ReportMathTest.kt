package com.dalmeda.store.data.ledger

import com.dalmeda.store.data.ledger.BulkTier
import com.dalmeda.store.data.product.Product
import com.dalmeda.store.data.product.Variant
import com.dalmeda.store.data.product.VariantInput
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.data.product.ProductInput
import com.dalmeda.store.data.product.ProductNameError
import com.dalmeda.store.data.product.ProductPriceError
import com.dalmeda.store.data.product.ProductRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ReportMathTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 11) // a Friday

    private fun at(d: LocalDate, h: Int) = LocalDateTime.of(d, java.time.LocalTime.of(h, 0)).atZone(ist).toInstant().toEpochMilli()

    @Test fun period_ranges() {
        val t = ReportMath.range(ReportPeriod.TODAY, today, ist)
        assertEquals(today.atStartOfDay(ist).toInstant().toEpochMilli(), t.start)
        assertEquals(today.plusDays(1).atStartOfDay(ist).toInstant().toEpochMilli(), t.end)
        assertTrue(t.isSingleDay)

        assertEquals(LocalDate.of(2026, 12, 10), ReportMath.range(ReportPeriod.YESTERDAY, today, ist).firstDay)
        val week = ReportMath.range(ReportPeriod.THIS_WEEK, today, ist)
        assertEquals(LocalDate.of(2026, 12, 7), week.firstDay) // Monday
        assertEquals(today, week.lastDay)
        assertEquals(LocalDate.of(2026, 12, 1), ReportMath.range(ReportPeriod.THIS_MONTH, today, ist).firstDay)
        val last = ReportMath.range(ReportPeriod.LAST_MONTH, today, ist)
        assertEquals(LocalDate.of(2026, 11, 1), last.firstDay)
        assertEquals(LocalDate.of(2026, 11, 30), last.lastDay)
    }

    private fun re(type: EntryType, rupees: Long, at: Long, reversed: Boolean = false) =
        ReportEntry("id$at$rupees", "c", "Ravi", type, Money.ofRupees(rupees), null, at, reversed)

    @Test fun summary_skips_reversed() {
        val s = ReportMath.summarize(listOf(
            re(EntryType.CREDIT, 300, at(today, 9)),
            re(EntryType.CREDIT, 999, at(today, 10), reversed = true),
            re(EntryType.PAYMENT, 200, at(today, 11)),
            re(EntryType.PAYMENT, 50, at(today, 12)),
        ))
        assertEquals(Money.ofRupees(300), s.creditTotal)
        assertEquals(1, s.creditCount)
        assertEquals(Money.ofRupees(250), s.paymentTotal)
        assertEquals(2, s.paymentCount)
        assertEquals(Money.ofRupees(50), s.net)
    }

    @Test fun by_day_newest_first_in_shop_zone() {
        val yesterday = today.minusDays(1)
        val days = ReportMath.byDay(listOf(
            re(EntryType.CREDIT, 100, at(yesterday, 23)),
            re(EntryType.CREDIT, 200, at(today, 0)),   // just after midnight IST = previous day in UTC
            re(EntryType.PAYMENT, 50, at(today, 18)),
            re(EntryType.CREDIT, 70, at(yesterday, 8), reversed = true),
        ), ist)
        assertEquals(listOf(today, yesterday), days.map { it.date })
        assertEquals(Money.ofRupees(200), days[0].summary.creditTotal)
        assertEquals(Money.ofRupees(50), days[0].summary.paymentTotal)
        assertEquals(Money.ofRupees(100), days[1].summary.creditTotal)
    }

    // ---- Products ----

    @Test fun product_validation() {
        val (ok, _) = ProductRules.validate(ProductInput("  Sugar  1kg ", "45.50", " kg ", null))
        assertEquals("Sugar 1kg", ok!!.name)
        assertEquals("sugar 1kg", ok.nameNormalized)
        assertEquals(Money(4_550), ok.price)
        assertEquals("kg", ok.unit)

        assertEquals(ProductNameError.REQUIRED, ProductRules.validate(ProductInput(" ", "5", "", null)).second.name)
        assertEquals(ProductPriceError.REQUIRED, ProductRules.validate(ProductInput("Tea", "", "", null)).second.price)
        assertEquals(ProductPriceError.INVALID, ProductRules.validate(ProductInput("Tea", "-5", "", null)).second.price)
        assertEquals(ProductPriceError.ZERO, ProductRules.validate(ProductInput("Tea", "0", "", null)).second.price)
        assertNull(ProductRules.validate(ProductInput("Tea", "5", "", null)).first!!.unit)
    }

    @Test fun category_names() {
        assertEquals("Grocery", ProductRules.cleanCategoryName("  Grocery "))
        assertNull(ProductRules.cleanCategoryName("  "))
        assertNull(ProductRules.cleanCategoryName("x".repeat(31)))
    }

    @Test fun variantsDefaultFirstAndBarcodesNormalised() {
        val ok = ProductRules.validate(
            ProductInput("Lux soap", "10", "pc", null, listOf(VariantInput("Large", "35", "036000291452")), label = "Small", barcode = "8901-234 567")
        ).first!!
        assertEquals(listOf("Small", "Large"), ok.variants.map { it.label })
        assertEquals(listOf(10_00L, 35_00L), ok.variants.map { it.price.paise })
        assertEquals(listOf("8901234567", "0036000291452"), ok.variants.map { it.barcode })
        assertNull(ProductRules.validate(ProductInput("Tea", "5", "", null)).first!!.variants.single().barcode)
    }

    @Test fun variantMayShareAPriceButNotBeIdentical() {
        val same = ProductRules.validate(ProductInput("Soap", "10", "", null, listOf(VariantInput("Pink", "10")), label = "Blue"))
        assertEquals(2, same.first!!.variants.size)
        assertEquals(true, ProductRules.validate(ProductInput("Soap", "10", "", null, listOf(VariantInput("", "10")))).second.variants)
    }

    @Test fun badVariantRowsAndDuplicateBarcodesRejected() {
        assertEquals(true, ProductRules.validate(ProductInput("Soap", "10", "", null, listOf(VariantInput("Big", "x")))).second.variants)
        assertEquals(true, ProductRules.validate(ProductInput("Soap", "10", "", null, listOf(VariantInput("Big", "0")))).second.variants)
        assertEquals(true, ProductRules.validate(ProductInput("Soap", "10", "", null, listOf(VariantInput("Big", "20", "123456789")), barcode = "123456789")).second.variants)
        assertEquals(1, ProductRules.validate(ProductInput("Soap", "10", "", null, listOf(VariantInput("", "", "")))).first!!.variants.size)
        val tooMany = (1..ProductRules.MAX_VARIANTS).map { VariantInput("v$it", "${10 + it}") }
        assertEquals(true, ProductRules.validate(ProductInput("Soap", "10", "", null, tooMany)).second.variants)
    }

    @Test fun legacyPricesBecomeVariants() {
        assertEquals(listOf(1000L, 2000L, 3500L), ProductRules.legacyPrices(1000L, "3500,2000,1000,x,3500"))
        assertEquals(listOf(1000L), ProductRules.legacyPrices(1000L, ""))
    }

    @Test fun productNamesAndBulkOnlyForDefaultVariant() {
        val d = Variant("a", "Small", Money(1000), null)
        val l = Variant("b", "Large", Money(3500), "0036000291452")
        val p = Product("p", null, "Lux Soap", d.price, "pc", listOf(d, l), listOf(BulkTier(3000L, Money(900))))
        assertEquals("Lux Soap (Large)", p.forVariant(l).name)
        assertEquals(3500L, p.forVariant(l).price.paise)
        assertEquals(emptyList<BulkTier>(), p.forVariant(l).bulkTiers)
        assertEquals(1, p.forVariant(d).bulkTiers.size)
        assertEquals("Lux Soap", p.forVariant(Variant("c", "", Money(500), null)).name)
        assertEquals(l, p.variantWithBarcode("0036000291452"))
    }
}
