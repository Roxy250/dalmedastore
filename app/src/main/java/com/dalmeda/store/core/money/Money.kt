package com.dalmeda.store.core.money

/**
 * An amount of Indian Rupees stored as a whole number of **paise**.
 *
 * Every amount in the app goes through this type. Money is never a Float or
 * Double, so ₹0.10 + ₹0.20 is exactly ₹0.30 and balances never drift.
 *
 * Sign convention used by the ledger (Phase 3):
 *  - positive balance = customer owes the shop
 *  - negative balance = customer has paid in advance (shop owes customer)
 */
@JvmInline
value class Money(val paise: Long) : Comparable<Money> {

    operator fun plus(other: Money): Money = Money(Math.addExact(paise, other.paise))
    operator fun minus(other: Money): Money = Money(Math.subtractExact(paise, other.paise))
    operator fun unaryMinus(): Money = Money(Math.negateExact(paise))
    operator fun times(quantity: Int): Money = Money(Math.multiplyExact(paise, quantity.toLong()))
    override operator fun compareTo(other: Money): Int = paise.compareTo(other.paise)

    val isZero: Boolean get() = paise == 0L
    val isPositive: Boolean get() = paise > 0L
    val isNegative: Boolean get() = paise < 0L
    fun abs(): Money = if (paise < 0) -this else this

    /**
     * Formats with Indian digit grouping: ₹1,23,45,678.50.
     * Paise are hidden when zero unless [alwaysShowPaise] is true.
     */
    fun format(showSymbol: Boolean = true, alwaysShowPaise: Boolean = false): String {
        val negative = paise < 0
        // Work on the unsigned magnitude; Long.MIN_VALUE cannot be negated, so handle via ULong.
        val magnitude = if (negative) (0uL - paise.toULong()) else paise.toULong()
        val rupees = magnitude / 100uL
        val fraction = (magnitude % 100uL).toInt()

        val sb = StringBuilder()
        if (negative) sb.append('-')
        if (showSymbol) sb.append(RUPEE_SYMBOL)
        sb.append(groupIndian(rupees.toString()))
        if (fraction != 0 || alwaysShowPaise) {
            sb.append('.').append(fraction.toString().padStart(2, '0'))
        }
        return sb.toString()
    }

    /** Plain decimal form for text fields and CSV export, e.g. "1234.50" or "1234". */
    fun toPlainString(): String {
        val negative = paise < 0
        val magnitude = if (negative) (0uL - paise.toULong()) else paise.toULong()
        val rupees = magnitude / 100uL
        val fraction = (magnitude % 100uL).toInt()
        val body = if (fraction == 0) "$rupees" else "$rupees.${fraction.toString().padStart(2, '0')}"
        return if (negative) "-$body" else body
    }

    override fun toString(): String = format()

    companion object {
        const val RUPEE_SYMBOL = "₹"

        /** Largest amount accepted from a single typed entry: ₹99,99,99,999.99 (just under 100 crore). */
        val MAX_ENTRY = Money(99_99_99_999_99L)

        val ZERO = Money(0L)

        fun ofRupees(rupees: Long): Money = Money(Math.multiplyExact(rupees, 100L))

        /**
         * Parses what a shopkeeper types into an amount field.
         *
         * Accepts: "500", "500.5", "500.50", "1,200", "₹ 1,200.00", " 75 ".
         * Rejects (returns null): empty input, negatives, letters, more than
         * two decimal places, misplaced commas, or anything above [MAX_ENTRY].
         *
         * Zero is returned as [ZERO]; callers decide whether zero is allowed.
         */
        fun parse(input: String): Money? {
            val s = input.trim().removePrefix(RUPEE_SYMBOL).removePrefix("Rs.").removePrefix("Rs").trim()
            if (s.isEmpty()) return null

            // Commas are allowed only as digit grouping in the whole-rupee part.
            val dot = s.indexOf('.')
            val wholePart = if (dot >= 0) s.substring(0, dot) else s
            val fracPart = if (dot >= 0) s.substring(dot + 1) else ""
            if (fracPart.contains(',') || fracPart.contains('.')) return null
            if (wholePart.contains(',') && !isValidGrouping(wholePart)) return null
            val whole = wholePart.replace(",", "")

            if (whole.isEmpty() && fracPart.isEmpty()) return null
            if (whole.isNotEmpty() && !whole.all { it in '0'..'9' }) return null
            if (fracPart.isNotEmpty() && !fracPart.all { it in '0'..'9' }) return null
            if (fracPart.length > 2) return null
            if (dot >= 0 && fracPart.isEmpty() && whole.isEmpty()) return null

            val trimmedWhole = whole.trimStart('0')
            if (trimmedWhole.length > 10) return null // cannot be <= MAX_ENTRY

            val rupees = if (trimmedWhole.isEmpty()) 0L else trimmedWhole.toLong()
            val fraction = if (fracPart.isEmpty()) 0L else fracPart.padEnd(2, '0').toLong()
            val result = Money(rupees * 100L + fraction)
            return if (result > MAX_ENTRY) null else result
        }

        fun sum(amounts: Iterable<Money>): Money = amounts.fold(ZERO) { acc, m -> acc + m }

        /** "1234567" -> "12,34,567" */
        internal fun groupIndian(digits: String): String {
            if (digits.length <= 3) return digits
            val last3 = digits.takeLast(3)
            val rest = digits.dropLast(3)
            val sb = StringBuilder()
            val firstGroupLen = rest.length % 2
            if (firstGroupLen == 1) sb.append(rest[0])
            var i = firstGroupLen
            while (i < rest.length) {
                if (sb.isNotEmpty()) sb.append(',')
                sb.append(rest, i, i + 2)
                i += 2
            }
            return sb.append(',').append(last3).toString()
        }

        /** Accepts either Indian (1,23,456) or international (123,456) grouping. */
        private fun isValidGrouping(whole: String): Boolean {
            val groups = whole.split(',')
            if (groups.any { it.isEmpty() || !it.all { c -> c in '0'..'9' } }) return false
            if (groups.last().length != 3) return false
            if (groups.first().length > 3) return false
            val middle = groups.drop(1).dropLast(1)
            val indian = middle.all { it.length == 2 } && groups.first().length <= 2
            val international = middle.all { it.length == 3 }
            return indian || international || groups.size == 2
        }
    }
}
