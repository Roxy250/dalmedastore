package com.dalmeda.store.core.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    @Test fun formats_with_indian_grouping() {
        assertEquals("₹0", Money.ZERO.format())
        assertEquals("₹5", Money.ofRupees(5).format())
        assertEquals("₹999", Money.ofRupees(999).format())
        assertEquals("₹1,000", Money.ofRupees(1_000).format())
        assertEquals("₹12,345", Money.ofRupees(12_345).format())
        assertEquals("₹1,23,456", Money.ofRupees(123_456).format())
        assertEquals("₹12,34,567", Money.ofRupees(1_234_567).format())
        assertEquals("₹1,23,45,678", Money.ofRupees(12_345_678).format())
    }

    @Test fun formats_paise_and_negatives() {
        assertEquals("₹1,234.50", Money(123_450).format())
        assertEquals("₹0.05", Money(5).format())
        assertEquals("₹600.00", Money.ofRupees(600).format(alwaysShowPaise = true))
        assertEquals("-₹200", Money.ofRupees(-200).format())
        assertEquals("1,500", Money.ofRupees(1_500).format(showSymbol = false))
        // Must not crash on the extreme value.
        assertTrue(Money(Long.MIN_VALUE).format().startsWith("-₹"))
    }

    @Test fun plain_string_for_fields_and_csv() {
        assertEquals("1234.50", Money(123_450).toPlainString())
        assertEquals("1234", Money(123_400).toPlainString())
        assertEquals("-0.05", Money(-5).toPlainString())
    }

    @Test fun parses_what_a_shopkeeper_types() {
        assertEquals(Money.ofRupees(500), Money.parse("500"))
        assertEquals(Money(50_050), Money.parse("500.5"))
        assertEquals(Money(50_050), Money.parse("500.50"))
        assertEquals(Money.ofRupees(1_200), Money.parse("1,200"))
        assertEquals(Money.ofRupees(123_456), Money.parse("1,23,456"))
        assertEquals(Money.ofRupees(123_456), Money.parse("123,456"))
        assertEquals(Money.ofRupees(1_200), Money.parse("₹ 1,200.00"))
        assertEquals(Money.ofRupees(75), Money.parse("  75 "))
        assertEquals(Money(50), Money.parse(".5"))
        assertEquals(Money.ofRupees(7), Money.parse("007"))
        assertEquals(Money.ZERO, Money.parse("0"))
    }

    @Test fun rejects_bad_input() {
        listOf("", "  ", "₹", "abc", "-50", "12a", "1.234", "1.2.3", "1,2,3", "12,34", "1234,567", ".", "1.,5", "1e5")
            .forEach { assertNull("should reject '$it'", Money.parse(it)) }
    }

    @Test fun enforces_entry_limit() {
        assertEquals(Money.MAX_ENTRY, Money.parse("999999999.99"))
        assertNull(Money.parse("1000000000"))
        assertNull(Money.parse("99999999999999999999999"))
    }

    @Test fun arithmetic_is_exact() {
        // The classic floating point trap: 0.10 + 0.20
        assertEquals(Money(30), Money(10) + Money(20))
        val ledger = listOf(Money.ofRupees(500), Money.ofRupees(300), -Money.ofRupees(200))
        assertEquals(Money.ofRupees(600), Money.sum(ledger))
        assertEquals(Money(4_500), Money(1_500) * 3)
        assertTrue(Money.ofRupees(-1).isNegative)
        assertEquals(Money.ofRupees(1), Money.ofRupees(-1).abs())
    }

    @Test(expected = ArithmeticException::class)
    fun overflow_throws_instead_of_wrapping() {
        Money(Long.MAX_VALUE) + Money(1)
    }
}
