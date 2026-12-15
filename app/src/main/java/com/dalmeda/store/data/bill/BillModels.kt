package com.dalmeda.store.data.bill

import com.dalmeda.store.core.money.Money
import com.dalmeda.store.data.ledger.PriceEngine
import com.dalmeda.store.data.customer.PhoneNumber

/** The letterhead printed on every bill. Edited in Settings; copied into each bill when it is made. */
data class ShopDetails(
    val name: String,
    /** 10-digit mobile, no spaces; blank if none. */
    val phone: String,
    val address: String,
    val address2: String = "",
    val email: String = "",
    /** Optional UPI id (name@bank), printed under the QR. Kept so a per-bill QR with the amount can be added later. */
    val upiId: String = "",
    /** Optional line under the QR, e.g. "Scan to pay with any UPI app". */
    val payNote: String = "",
    /** File name (inside filesDir/shop) of the UPI QR picture; blank if none. */
    val payQrFile: String = "",
) {
    val hasPaymentDetails: Boolean get() = upiId.isNotBlank() || payNote.isNotBlank() || payQrFile.isNotBlank()

    val phoneDisplay: String get() = if (phone.isBlank()) "" else PhoneNumber.display(phone)

    companion object {
        /** Used until the shop edits its details in Settings. */
        val DEFAULT = ShopDetails(
            name = "D Almeda Store",
            phone = "9980881206",
            address = "Pelathije, Hirgana, Karkala",
        )
    }
}

/** One printed line. Name, unit and price are copies, so later price-list edits never change an old bill. */
data class BillItem(
    val productId: String?,
    val name: String,
    val unit: String?,
    val unitPrice: Money,
    val quantityMilli: Long,
    val lineTotal: Money,
    /** The price-list price at the time. [unitPrice] is what was charged; the difference is the discount. */
    val listPrice: Money = unitPrice,
) {
    val discount: Money get() = PriceEngine.discount(listPrice, unitPrice, quantityMilli)
}

data class Bill(
    val id: String,
    val number: Long,
    val customerId: String,
    val customerName: String,
    val customerPhone: String?,
    val createdAt: Long,
    val total: Money,
    val shop: ShopDetails,
    val pdfFileName: String,
    /** Set when the bill was also added to the customer's credit. */
    val ledgerEntryId: String?,
    val items: List<BillItem>,
    /** Set when the bill's items were changed after it was made. */
    val updatedAt: Long? = null,
) {
    /** "0007" */
    val numberLabel: String get() = number.toString().padStart(4, '0')

    /** Total saved by the customer on this bill (bulk prices and manual reductions). Zero when none. */
    val savings: Money get() = Money.sum(items.map { it.discount })

    /** Items at list prices, before any discount. */
    val subtotal: Money get() = total + savings
}

data class NewBill(
    /** Created once when the form opens, so a double tap cannot make two bills. */
    val id: String,
    val customerId: String,
    val items: List<BillItem>,
    val addToCredit: Boolean,
    val shop: ShopDetails,
)

enum class ShopNameError { REQUIRED, TOO_LONG }
enum class ShopPhoneError { INVALID }
enum class ShopEmailError { INVALID }
enum class ShopUpiError { INVALID }

data class ShopErrors(
    val name: ShopNameError? = null,
    val phone: ShopPhoneError? = null,
    val email: ShopEmailError? = null,
    val upi: ShopUpiError? = null,
) {
    val hasErrors: Boolean get() = name != null || phone != null || email != null || upi != null
}

/** Rules for the Shop / Business Details form. Pure Kotlin, unit tested. */
object ShopRules {
    const val MAX_NAME = 60
    const val MAX_LINE = 100
    const val MAX_EMAIL = 80
    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val UPI = Regex("^[A-Za-z0-9._-]{2,}@[A-Za-z][A-Za-z0-9]{1,}$")
    const val MAX_PAY_NOTE = 80

    /** Returns cleaned details, or null plus the errors to show. Phone and email are optional. */
    fun validate(
        name: String,
        phone: String,
        address: String,
        address2: String,
        email: String,
        upiId: String = "",
        payNote: String = "",
    ): Pair<ShopDetails?, ShopErrors> {
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        val nameError = when {
            cleanName.isEmpty() -> ShopNameError.REQUIRED
            cleanName.length > MAX_NAME -> ShopNameError.TOO_LONG
            else -> null
        }
        val phoneDigits = if (phone.isBlank()) "" else PhoneNumber.normalize(phone)
        val phoneError = if (phoneDigits == null) ShopPhoneError.INVALID else null
        val cleanEmail = email.trim()
        val emailError = if (cleanEmail.isNotEmpty() && (cleanEmail.length > MAX_EMAIL || !EMAIL.matches(cleanEmail))) ShopEmailError.INVALID else null
        val cleanUpi = upiId.trim()
        val upiError = if (cleanUpi.isNotEmpty() && !UPI.matches(cleanUpi)) ShopUpiError.INVALID else null
        val errors = ShopErrors(nameError, phoneError, emailError, upiError)
        if (errors.hasErrors) return null to errors
        return ShopDetails(
            name = cleanName,
            phone = phoneDigits.orEmpty(),
            address = address.trim().take(MAX_LINE),
            address2 = address2.trim().take(MAX_LINE),
            email = cleanEmail,
            upiId = cleanUpi,
            payNote = payNote.trim().take(MAX_PAY_NOTE),
        ) to errors
    }
}
