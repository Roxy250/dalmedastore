package com.dalmeda.store.data.customer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AadhaarTest {

    private fun input(aadhaar: String) = CustomerInput("Ravi Kumar", "", "", "", aadhaar)

    @Test fun digitsOnly_strips_spaces_letters_and_caps_at_12() {
        assertEquals("123456789012", Aadhaar.digitsOnly("1234 5678 9012"))
        assertEquals("1234", Aadhaar.digitsOnly("12a3-4"))
        assertEquals("123456789012", Aadhaar.digitsOnly("1234567890123456"))
    }

    @Test fun format_groups_in_fours_even_when_partial() {
        assertEquals("", Aadhaar.format(""))
        assertEquals("1234", Aadhaar.format("1234"))
        assertEquals("1234 5", Aadhaar.format("12345"))
        assertEquals("1234 5678 9012", Aadhaar.format("123456789012"))
    }

    @Test fun masked_shows_only_last_four() {
        assertEquals("XXXX XXXX 9012", Aadhaar.masked("123456789012"))
        assertFalse(Aadhaar.masked("123456789012").contains("1234"))
    }

    @Test fun blank_is_allowed_and_saved_as_null() {
        val (valid, errors) = CustomerValidator.validate(input(""))
        assertNotNull(valid); assertFalse(errors.hasErrors); assertNull(valid!!.aadhaar)
        assertNull(CustomerValidator.validate(input("   ")).first!!.aadhaar)
    }

    @Test fun twelve_digits_are_saved_without_spaces() {
        val (valid, _) = CustomerValidator.validate(input("1234 5678 9012"))
        assertEquals("123456789012", valid!!.aadhaar)
    }

    @Test fun wrong_length_is_rejected_and_not_saved() {
        for (bad in listOf("1234", "12345678901", "1234 5678 9012 3")) {
            val (valid, errors) = CustomerValidator.validate(input(bad))
            assertNull(bad, valid)
            assertEquals(bad, AadhaarError.INVALID, errors.aadhaar)
        }
    }

    @Test fun letters_are_rejected() {
        val (valid, errors) = CustomerValidator.validate(input("1234 5678 90AB"))
        assertNull(valid); assertTrue(errors.hasErrors)
    }

    @Test fun existing_validation_still_works_without_aadhaar() {
        val (valid, errors) = CustomerValidator.validate(CustomerInput("Ravi", "9876543210", "", ""))
        assertNotNull(valid); assertFalse(errors.hasErrors)
        assertEquals("9876543210", valid!!.phone)
    }
}
