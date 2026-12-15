package com.dalmeda.store.data.ledger

import com.dalmeda.store.core.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerMathTest {

    private var seq = 0
    private fun entry(type: EntryType, rupees: Long, at: Long, id: String = "e${++seq}", reverses: LedgerEntry? = null) =
        LedgerEntry(
            id = id, customerId = "c1", type = type,
            amount = reverses?.amount ?: Money.ofRupees(rupees),
            delta = reverses?.delta?.let { -it } ?: type.deltaFor(Money.ofRupees(rupees)),
            note = null, occurredAt = at, createdAt = at,
            reversesEntryId = reverses?.id, replacesEntryId = null, reason = reverses?.let { "mistake" },
        )

    @Test fun ravi_example_from_the_spec() {
        // Previous balance 500, purchase +300, partial payment -200 = 600
        val entries = listOf(
            entry(EntryType.CREDIT, 500, at = 1),
            entry(EntryType.CREDIT, 300, at = 2),
            entry(EntryType.PAYMENT, 200, at = 3),
        )
        val s = LedgerMath.buildStatement(entries)
        assertEquals(Money.ofRupees(600), s.balance)
        assertEquals(Money.ofRupees(800), s.totalCredit)
        assertEquals(Money.ofRupees(200), s.totalPaid)
        // Newest first, with running balance after each line
        assertEquals(listOf(600L, 800L, 500L).map(Money::ofRupees), s.lines.map { it.balanceAfter })
    }

    @Test fun empty_statement() {
        val s = LedgerMath.buildStatement(emptyList())
        assertEquals(Money.ZERO, s.balance)
        assertTrue(s.lines.isEmpty())
        assertNull(s.lastActivityAt)
    }

    @Test fun reversed_entry_is_marked_and_excluded_from_totals() {
        val credit = entry(EntryType.CREDIT, 1000, at = 1)
        val wrong = entry(EntryType.CREDIT, 3000, at = 2)
        val reversal = entry(EntryType.REVERSAL, 0, at = 5, reverses = wrong)
        val payment = entry(EntryType.PAYMENT, 400, at = 3)
        val s = LedgerMath.buildStatement(listOf(reversal, payment, wrong, credit)) // any order in

        assertEquals(Money.ofRupees(600), s.balance)
        assertEquals(Money.ofRupees(1000), s.totalCredit)
        assertEquals(3, s.lines.size) // reversal row itself not listed
        val wrongLine = s.lines.single { it.entry.id == wrong.id }
        assertTrue(wrongLine.isReversed)
        assertNull(wrongLine.balanceAfter)
        assertEquals("mistake", wrongLine.reversal!!.reason)
        assertEquals(listOf(credit.id, payment.id), s.effectiveLinesOldestFirst.map { it.entry.id })
    }

    @Test fun correction_replaces_amount() {
        val original = entry(EntryType.CREDIT, 350, at = 1)
        val reversal = entry(EntryType.REVERSAL, 0, at = 2, reverses = original)
        val fixed = entry(EntryType.CREDIT, 530, at = 1).copy(replacesEntryId = original.id)
        val s = LedgerMath.buildStatement(listOf(original, reversal, fixed))
        assertEquals(Money.ofRupees(530), s.balance)
        assertEquals(Money.ofRupees(530), s.totalCredit)
    }

    @Test fun backdated_entry_slots_into_running_balance() {
        val a = entry(EntryType.CREDIT, 100, at = 10)
        val b = entry(EntryType.CREDIT, 50, at = 30)
        val backdated = entry(EntryType.PAYMENT, 20, at = 20).copy(createdAt = 99)
        val s = LedgerMath.buildStatement(listOf(a, b, backdated))
        assertEquals(listOf(b.id, backdated.id, a.id), s.lines.map { it.entry.id })
        assertEquals(listOf(130L, 80L, 100L).map(Money::ofRupees), s.lines.map { it.balanceAfter })
        assertEquals(30L, s.lastActivityAt)
    }

    @Test fun overpayment_gives_negative_balance_advance() {
        val s = LedgerMath.buildStatement(listOf(entry(EntryType.CREDIT, 100, 1), entry(EntryType.PAYMENT, 150, 2)))
        assertEquals(Money.ofRupees(-50), s.balance)
        assertTrue(s.balance.isNegative)
    }

    // ---- Quantity ----

    @Test fun quantity_parse_and_format() {
        assertEquals(1000L, Quantity.parse("1"))
        assertEquals(1500L, Quantity.parse("1.5"))
        assertEquals(250L, Quantity.parse("0.25"))
        assertEquals(500L, Quantity.parse(".5"))
        assertEquals(2000L, Quantity.parse("2."))
        listOf("", "0", "0.000", "-1", "1.2345", "abc", "1.2.3", "10000").forEach { assertNull(it, Quantity.parse(it)) }
        assertEquals("1.5", Quantity.format(1500))
        assertEquals("2", Quantity.format(2000))
        assertEquals("0.25", Quantity.format(250))
        assertEquals("0.005", Quantity.format(5))
    }

    @Test fun line_totals_round_half_up() {
        assertEquals(Money.ofRupees(90), Quantity.lineTotal(Money.ofRupees(60), 1500))     // 1.5 kg @ 60
        assertEquals(Money(3_330), Quantity.lineTotal(Money.ofRupees(100), 333))           // 0.333 x 100 = 33.30
        assertEquals(Money(3_330), Quantity.lineTotal(Money.ofRupees(10), 3330))           // 3.33 x 10 = 33.30
        assertEquals(Money(1), Quantity.lineTotal(Money(1), 500))                          // 0.5 paise -> 1
        assertEquals(Money(0), Quantity.lineTotal(Money(1), 499))
        assertEquals(Money.ofRupees(240), Quantity.lineTotal(Money.ofRupees(20), 12_000))   // 12 pc @ 20
    }

    // ---- Rules ----

    @Test fun amount_parsing_errors() {
        assertEquals(EntryRules.AmountError.REQUIRED, EntryRules.parseAmount(" ").second)
        assertEquals(EntryRules.AmountError.INVALID, EntryRules.parseAmount("12a").second)
        assertEquals(EntryRules.AmountError.ZERO, EntryRules.parseAmount("0").second)
        assertEquals(EntryRules.AmountError.TOO_LARGE, EntryRules.parseAmount("99999999999").second)
        assertEquals(Money.ofRupees(300), EntryRules.parseAmount("300").first)
    }

    @Test fun overpayment_warning() {
        val w = EntryRules.warnings(EntryType.PAYMENT, Money.ofRupees(700), balanceBefore = Money.ofRupees(600))
        assertEquals(listOf(EntryRules.Warning.Overpayment(Money.ofRupees(600), Money.ofRupees(100))), w)

        val noDebt = EntryRules.warnings(EntryType.PAYMENT, Money.ofRupees(50), balanceBefore = Money.ofRupees(-20))
        assertEquals(listOf(EntryRules.Warning.Overpayment(Money.ZERO, Money.ofRupees(50))), noDebt)

        assertTrue(EntryRules.warnings(EntryType.PAYMENT, Money.ofRupees(600), Money.ofRupees(600)).isEmpty())
        assertTrue(EntryRules.warnings(EntryType.CREDIT, Money.ofRupees(700), Money.ZERO).isEmpty())
    }

    @Test fun large_amount_warning() {
        val w = EntryRules.warnings(EntryType.CREDIT, Money.ofRupees(50_000), Money.ZERO)
        assertEquals(listOf(EntryRules.Warning.LargeAmount(Money.ofRupees(50_000))), w)
    }

    @Test fun reason_and_future_date() {
        assertFalse(EntryRules.isReasonValid(" ab "))
        assertTrue(EntryRules.isReasonValid("typo"))
        assertFalse(EntryRules.isInFuture(1_000 + EntryRules.FUTURE_TOLERANCE_MS, now = 1_000))
        assertTrue(EntryRules.isInFuture(1_001 + EntryRules.FUTURE_TOLERANCE_MS, now = 1_000))
    }
}

class QuantityUnitTest {
    @Test fun grams_and_ml_are_understood_for_kg_and_litre_products() {
        assertEquals(500L, Quantity.parseWithUnit("500g", "kg"))
        assertEquals(700L, Quantity.parseWithUnit("700 g", "kg"))
        assertEquals(250L, Quantity.parseWithUnit("250ml", "L"))
        assertEquals(1500L, Quantity.parseWithUnit("1.5kg", "kg"))
        assertEquals(2000L, Quantity.parseWithUnit("2", "kg"))
        assertEquals(1000L, Quantity.parseWithUnit("1000g", "kg"))
        assertEquals(2000L, Quantity.parseWithUnit("2l", "L"))
    }

    @Test fun kg_typed_for_a_gram_product() {
        assertEquals(1_500_000L, Quantity.parseWithUnit("1.5kg", "g"))
    }

    @Test fun wrong_unit_for_product_is_rejected() {
        assertNull(Quantity.parseWithUnit("500g", "pc"))
        assertNull(Quantity.parseWithUnit("500g", null))
        assertNull(Quantity.parseWithUnit("500g", "L"))
        assertNull(Quantity.parseWithUnit("g", "kg"))
        assertNull(Quantity.parseWithUnit("0g", "kg"))
        assertNull(Quantity.parseWithUnit("1.2.3g", "kg"))
    }

    @Test fun plain_numbers_still_parse_as_before() {
        assertEquals(1500L, Quantity.parseWithUnit("1.5", null))
        assertNull(Quantity.parseWithUnit("abc", "kg"))
    }

    @Test fun display_uses_shopkeeper_units() {
        assertEquals("500 g", Quantity.display(500, "kg"))
        assertEquals("2 kg", Quantity.display(2000, "kg"))
        assertEquals("1.5 kg", Quantity.display(1500, "kg"))
        assertEquals("250 ml", Quantity.display(250, "L"))
        assertEquals("2 pcs", Quantity.display(2000, "pc"))
        assertEquals("1 pc", Quantity.display(1000, "pc"))
        assertEquals("3", Quantity.display(3000, null))
        assertEquals("1 pkt", Quantity.display(1000, "pkt"))
    }

    @Test fun rice_example_from_the_spec() {
        // 500 g of rice at Rs 60/kg = Rs 30
        val q = Quantity.parseWithUnit("500g", "kg")!!
        assertEquals(Money.ofRupees(30), Quantity.lineTotal(Money.ofRupees(60), q))
    }
}

class QuantityQuickPickTest {
    @Test fun halfKiloIsOneQuickTap() {
        val half = Quantity.quickPicks("kg").first { it.first == "500 g" }
        assertEquals(500L, half.second)
        assertEquals(Money.ofRupees(30), Quantity.lineTotal(Money.ofRupees(60), half.second))
    }

    @Test fun everyQuickPickIsValid() {
        listOf("kg", "g", "L", "ml", "dozen").forEach { unit ->
            Quantity.quickPicks(unit).forEach { (_, milli) ->
                assertTrue("$unit $milli", milli in 1..Quantity.MAX)
            }
        }
    }

    @Test fun stepsMatchTheUnit() {
        assertEquals(250L, Quantity.stepFor("kg"))
        assertEquals(250L, Quantity.stepFor("L"))
        assertEquals(1000L, Quantity.stepFor("pc"))
        assertEquals(1000L, Quantity.stepFor(null))
    }

    @Test fun measuredUnits() {
        assertTrue(Quantity.isMeasured("kg"))
        assertTrue(Quantity.isMeasured("L"))
        assertFalse(Quantity.isMeasured("pc"))
        assertFalse(Quantity.isMeasured(null))
    }

    @Test fun pointFiveAndSuffixesParse() {
        assertEquals(500L, Quantity.parseWithUnit(".5", "kg"))
        assertEquals(500L, Quantity.parseWithUnit("500g", "kg"))
    }
}
