package com.dalmeda.store.data.bill

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ShopRulesTest {
    private fun v(name: String = "Shop", phone: String = "", a: String = "", a2: String = "", email: String = "") =
        ShopRules.validate(name, phone, a, a2, email)

    @Test fun nameIsRequired() {
        val (d, e) = v(name = "   ")
        assertNull(d)
        assertEquals(ShopNameError.REQUIRED, e.name)
    }

    @Test fun nameTooLong() {
        assertEquals(ShopNameError.TOO_LONG, v(name = "x".repeat(61)).second.name)
    }

    @Test fun phoneIsNormalisedAndOptional() {
        assertEquals("9980881206", v(phone = "+91 99808 81206").first!!.phone)
        assertEquals("", v(phone = "").first!!.phone)
    }

    @Test fun invalidPhoneIsRejected() {
        val (d, e) = v(phone = "12345")
        assertNull(d)
        assertEquals(ShopPhoneError.INVALID, e.phone)
    }

    @Test fun emailChecked() {
        assertEquals(ShopEmailError.INVALID, v(email = "not-an-email").second.email)
        assertNotNull(v(email = " shop@example.com ").first)
        assertEquals("shop@example.com", v(email = " shop@example.com ").first!!.email)
    }

    @Test fun textIsTrimmedAndKannadaKept() {
        val d = v(name = "  ಡಿ  ಆಲ್ಮೇಡ  ಸ್ಟೋರ್ ", a = " Pelathije, Hirgana ").first!!
        assertEquals("ಡಿ ಆಲ್ಮೇಡ ಸ್ಟೋರ್", d.name)
        assertEquals("Pelathije, Hirgana", d.address)
    }

    @Test fun defaultsMatchTheSpec() {
        assertEquals("9980881206", ShopDetails.DEFAULT.phone)
        assertEquals("Pelathije, Hirgana, Karkala", ShopDetails.DEFAULT.address)
    }

    @Test fun upiIdChecked() {
        assertEquals(ShopUpiError.INVALID, ShopRules.validate("Shop", "", "", "", "", "no-at-sign").second.upi)
        assertEquals(ShopUpiError.INVALID, ShopRules.validate("Shop", "", "", "", "", "a b@upi").second.upi)
        assertEquals("dalmeda@oksbi", ShopRules.validate("Shop", "", "", "", "", " dalmeda@oksbi ").first!!.upiId)
        assertEquals("", ShopRules.validate("Shop", "", "", "", "", "").first!!.upiId)
    }

    @Test fun payNoteTrimmedAndPaymentDetailsFlag() {
        val d = ShopRules.validate("Shop", "", "", "", "", "", "  Scan to pay  ").first!!
        assertEquals("Scan to pay", d.payNote)
        assertEquals(true, d.hasPaymentDetails)
        assertEquals(false, ShopRules.validate("Shop", "", "", "", "").first!!.hasPaymentDetails)
    }
}
