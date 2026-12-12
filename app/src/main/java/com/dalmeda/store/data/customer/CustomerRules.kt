package com.dalmeda.store.data.customer

import java.util.Locale

/**
 * Pure rules for customer data: no Android or database code, so it is unit-tested on the JVM.
 */
object PhoneNumber {

    /**
     * Normalises an Indian mobile number to its 10 digits.
     *   "+91 98765 43210" -> "9876543210"
     *   "098765-43210"    -> "9876543210"
     *   "919876543210"    -> "9876543210"
     * Returns null if the input is not a valid Indian mobile (10 digits starting 6-9).
     */
    fun normalize(input: String): String? {
        var digits = input.filter { it.isDigit() }
        if (input.trim().startsWith("+") && !input.trim().startsWith("+91")) return null
        if (digits.length == 12 && digits.startsWith("91")) digits = digits.drop(2)
        else if (digits.length == 11 && digits.startsWith("0")) digits = digits.drop(1)
        return if (digits.length == 10 && digits[0] in '6'..'9') digits else null
    }

    /** "9876543210" -> "98765 43210" */
    fun display(normalized: String): String =
        if (normalized.length == 10) "${normalized.take(5)} ${normalized.drop(5)}" else normalized
}

object CustomerName {
    const val MIN_LENGTH = 2
    const val MAX_LENGTH = 60

    /** What is stored and shown: trimmed, inner whitespace collapsed, user's capitalisation kept. */
    fun clean(input: String): String = input.trim().replace(Regex("\\s+"), " ")

    /** Used for search and duplicate checks: "  Ravi  K. " and "ravi k" are the same. */
    fun normalize(input: String): String =
        input.lowercase(Locale.ROOT)
            .replace('.', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Up to two initials for the avatar: "Ravi Kumar" -> "RK", "ravi" -> "R". */
    fun initials(name: String): String =
        clean(name).split(' ')
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "?" }
}

/** What the user typed on the add/edit form. */
data class CustomerInput(
    val name: String,
    val phone: String,
    val address: String,
    val notes: String,
)

enum class NameError { REQUIRED, TOO_SHORT, TOO_LONG }
enum class PhoneError { INVALID }

data class CustomerInputErrors(
    val name: NameError? = null,
    val phone: PhoneError? = null,
) {
    val hasErrors: Boolean get() = name != null || phone != null
}

/** The cleaned, validated values that get saved. */
data class ValidCustomer(
    val name: String,
    val nameNormalized: String,
    val phone: String?,
    val address: String?,
    val notes: String?,
)

object CustomerValidator {
    const val MAX_ADDRESS = 200
    const val MAX_NOTES = 500

    fun validate(input: CustomerInput): Pair<ValidCustomer?, CustomerInputErrors> {
        val name = CustomerName.clean(input.name)
        val nameError = when {
            name.isEmpty() -> NameError.REQUIRED
            name.length < CustomerName.MIN_LENGTH -> NameError.TOO_SHORT
            name.length > CustomerName.MAX_LENGTH -> NameError.TOO_LONG
            else -> null
        }
        val phoneRaw = input.phone.trim()
        val phone = if (phoneRaw.isEmpty()) null else PhoneNumber.normalize(phoneRaw)
        val phoneError = if (phoneRaw.isNotEmpty() && phone == null) PhoneError.INVALID else null

        val errors = CustomerInputErrors(nameError, phoneError)
        if (errors.hasErrors) return null to errors
        return ValidCustomer(
            name = name,
            nameNormalized = CustomerName.normalize(name),
            phone = phone,
            address = input.address.trim().take(MAX_ADDRESS).ifEmpty { null },
            notes = input.notes.trim().take(MAX_NOTES).ifEmpty { null },
        ) to errors
    }
}

/** Search helpers shared by the repository and its tests. */
object CustomerSearch {
    /** Escapes SQL LIKE wildcards so typing "%" or "_" searches for them literally. */
    fun escapeLike(s: String): String =
        s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    /** Digits to match against phone numbers; only used when the query has 3+ digits. */
    fun phoneDigits(query: String): String {
        val d = query.filter { it.isDigit() }
        return if (d.length >= 3) d else ""
    }
}
