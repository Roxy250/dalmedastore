package com.dalmeda.store.data.product

/**
 * Barcode rules, no Android. Tested on the phone in the "Barcode Test" trial app.
 *  - Spaces and dashes are removed.
 *  - A 12-digit UPC-A is the same product as the 13-digit EAN-13 with a leading 0, so it is stored as EAN-13.
 *  - A wrong check digit is only a warning (some shops print their own labels), never a block.
 */
object Barcode {
    const val MAX_LENGTH = 32

    /** The form a barcode is stored and compared in; null when nothing was typed. */
    fun normalise(raw: String): String? {
        val t = raw.trim().filter { !it.isWhitespace() && it != '-' }.take(MAX_LENGTH)
        if (t.isEmpty()) return null
        return if (t.length == 12 && t.all { it.isDigit() }) "0$t" else t
    }

    /** True when [code] is not a plain EAN/UPC number (no check digit to test) or its check digit is right. */
    fun checkDigitOk(code: String): Boolean {
        if (!code.all { it.isDigit() } || code.length !in listOf(8, 12, 13)) return true
        val digits = code.map { it - '0' }
        val body = digits.dropLast(1).reversed()
        val sum = body.mapIndexed { i, d -> if (i % 2 == 0) d * 3 else d }.sum()
        return (10 - sum % 10) % 10 == digits.last()
    }

    /** Does typed search text look like a barcode (so Enter should look it up)? 8+ digits, nothing else. */
    fun looksLikeBarcode(text: String): Boolean {
        val t = text.trim().filter { !it.isWhitespace() && it != '-' }
        return t.length >= 8 && t.all { it.isDigit() }
    }
}
