package com.dalmeda.store.data.product

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeTest {
    @Test fun normalise() {
        assertEquals("8901234", Barcode.normalise(" 8901-234 "))
        assertEquals("0036000291452", Barcode.normalise("036000291452"))
        assertNull(Barcode.normalise("   "))
        assertNull(Barcode.normalise(""))
        assertEquals("ABC123", Barcode.normalise("ABC123"))
    }

    @Test fun checkDigit() {
        assertTrue(Barcode.checkDigitOk("4006381333931"))
        assertFalse(Barcode.checkDigitOk("4006381333932"))
        assertTrue(Barcode.checkDigitOk("036000291452"))
        assertTrue(Barcode.checkDigitOk("ABC123"))
    }

    @Test fun looksLikeBarcode() {
        assertTrue(Barcode.looksLikeBarcode("8901234567890"))
        assertFalse(Barcode.looksLikeBarcode("1234"))
        assertFalse(Barcode.looksLikeBarcode("rice 1kg"))
    }
}
