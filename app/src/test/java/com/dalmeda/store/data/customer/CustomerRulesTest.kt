package com.dalmeda.store.data.customer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerRulesTest {

    // ---- Phone ----

    @Test fun phone_accepts_common_indian_formats() {
        listOf(
            "9876543210", "98765 43210", "98765-43210", "+91 98765 43210", "+919876543210",
            "919876543210", "09876543210", "(+91) 98765-43210", " 6123456789 ",
        ).forEach { input ->
            val expected = if (input.trim() == "6123456789") "6123456789" else "9876543210"
            assertEquals("input '$input'", expected, PhoneNumber.normalize(input))
        }
    }

    @Test fun phone_rejects_invalid_numbers() {
        listOf("", "12345", "5876543210", "0876543210", "98765432", "987654321012", "+1 415 555 0100", "abcdefghij", "1234567890")
            .forEach { assertNull("should reject '$it'", PhoneNumber.normalize(it)) }
    }

    @Test fun phone_display_groups_five_five() {
        assertEquals("98765 43210", PhoneNumber.display("9876543210"))
    }

    // ---- Name ----

    @Test fun name_clean_keeps_case_and_collapses_spaces() {
        assertEquals("Ravi Kumar", CustomerName.clean("  Ravi    Kumar  "))
    }

    @Test fun name_normalize_matches_variants() {
        val a = CustomerName.normalize("  Ravi  K. ")
        val b = CustomerName.normalize("ravi k")
        assertEquals("ravi k", a)
        assertEquals(a, b)
        assertEquals("d almeda", CustomerName.normalize("D. Almeda"))
    }

    @Test fun initials() {
        assertEquals("RK", CustomerName.initials("ravi kumar shetty"))
        assertEquals("R", CustomerName.initials("Ravi"))
        assertEquals("?", CustomerName.initials("   "))
    }

    // ---- Validation ----

    private fun input(name: String = "Ravi", phone: String = "", address: String = "", notes: String = "") =
        CustomerInput(name, phone, address, notes)

    @Test fun valid_minimal_customer() {
        val (valid, errors) = CustomerValidator.validate(input(name = " ravi  kumar "))
        assertFalse(errors.hasErrors)
        assertNotNull(valid)
        assertEquals("ravi kumar", valid!!.name)
        assertEquals("ravi kumar", valid.nameNormalized)
        assertNull(valid.phone)
        assertNull(valid.address)
        assertNull(valid.notes)
    }

    @Test fun phone_is_normalised_on_save() {
        val (valid, _) = CustomerValidator.validate(input(phone = "+91 98765-43210"))
        assertEquals("9876543210", valid!!.phone)
    }

    @Test fun name_errors() {
        assertEquals(NameError.REQUIRED, CustomerValidator.validate(input(name = "   ")).second.name)
        assertEquals(NameError.TOO_SHORT, CustomerValidator.validate(input(name = "R")).second.name)
        assertEquals(NameError.TOO_LONG, CustomerValidator.validate(input(name = "x".repeat(61))).second.name)
    }

    @Test fun phone_error_and_both_errors_reported_together() {
        val (valid, errors) = CustomerValidator.validate(input(name = "", phone = "12345"))
        assertNull(valid)
        assertEquals(NameError.REQUIRED, errors.name)
        assertEquals(PhoneError.INVALID, errors.phone)
    }

    @Test fun long_address_and_notes_are_trimmed_to_limits() {
        val (valid, _) = CustomerValidator.validate(input(address = "a".repeat(500), notes = "n".repeat(900)))
        assertEquals(CustomerValidator.MAX_ADDRESS, valid!!.address!!.length)
        assertEquals(CustomerValidator.MAX_NOTES, valid.notes!!.length)
    }

    // ---- Search ----

    @Test fun like_wildcards_are_escaped() {
        assertEquals("50\\%", CustomerSearch.escapeLike("50%"))
        assertEquals("a\\_b", CustomerSearch.escapeLike("a_b"))
        assertEquals("c:\\\\x", CustomerSearch.escapeLike("c:\\x"))
    }

    @Test fun phone_digits_need_three_or_more() {
        assertEquals("", CustomerSearch.phoneDigits("ravi"))
        assertEquals("", CustomerSearch.phoneDigits("12"))
        assertEquals("987", CustomerSearch.phoneDigits("987"))
        assertEquals("9876543210", CustomerSearch.phoneDigits("98765 43210"))
        assertTrue(CustomerSearch.phoneDigits("ravi 2").isEmpty())
    }

    @Test fun phone_typing_keeps_exactly_ten_digits() {
        assertEquals("9876543210", PhoneNumber.typing("98765 43210"))
        assertEquals("9876543210", PhoneNumber.typing("+91 98765-43210"))
        assertEquals("9876543210", PhoneNumber.typing("09876543210"))
        assertEquals("9876543210", PhoneNumber.typing("98765432109999"))
        assertEquals("98765", PhoneNumber.typing("98abc765"))
        assertEquals("", PhoneNumber.typing("abc"))
    }
}
