package com.dalmeda.store.core.settings

import android.content.Context
import com.dalmeda.store.data.bill.ShopDetails
import com.dalmeda.store.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the Share button sends: the A4 PDF, or the slim black-and-white receipt image. */
enum class BillFormat { PDF, RECEIPT }

/** Screen colours. AMOLED is pure black, easiest on the battery on OLED phones. Bills and receipts stay white. */
enum class ThemeMode { LIGHT, DARK, AMOLED }

/**
 * Small app preferences. Language is English unless the user picks Kannada in Settings;
 * the phone's own language is never consulted. Stored in SharedPreferences so it survives restarts.
 */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, null)))
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        _language.value = language
    }

    // ---- Shop / business details (letterhead on bills) ----
    // Until the shop edits them, the defaults (Mobile 9980881206, Pelathije, Hirgana, Karkala) are used.

    private val _shop = MutableStateFlow(readShop())
    val shop: StateFlow<ShopDetails> = _shop.asStateFlow()

    fun saveShop(details: ShopDetails) {
        prefs.edit()
            .putString(KEY_SHOP_NAME, details.name)
            .putString(KEY_SHOP_PHONE, details.phone)
            .putString(KEY_SHOP_ADDRESS, details.address)
            .putString(KEY_SHOP_ADDRESS2, details.address2)
            .putString(KEY_SHOP_EMAIL, details.email)
            .putString(KEY_SHOP_UPI, details.upiId)
            .putString(KEY_SHOP_PAY_NOTE, details.payNote)
            .putString(KEY_SHOP_QR, details.payQrFile)
            .apply()
        _shop.value = details
    }

    private fun readShop(): ShopDetails {
        val d = ShopDetails.DEFAULT
        return ShopDetails(
            name = prefs.getString(KEY_SHOP_NAME, null) ?: d.name,
            phone = prefs.getString(KEY_SHOP_PHONE, null) ?: d.phone,
            address = prefs.getString(KEY_SHOP_ADDRESS, null) ?: d.address,
            address2 = prefs.getString(KEY_SHOP_ADDRESS2, null) ?: d.address2,
            email = prefs.getString(KEY_SHOP_EMAIL, null) ?: d.email,
            upiId = prefs.getString(KEY_SHOP_UPI, null).orEmpty(),
            payNote = prefs.getString(KEY_SHOP_PAY_NOTE, null).orEmpty(),
            payQrFile = prefs.getString(KEY_SHOP_QR, null).orEmpty(),
        )
    }

    // ---- Backup reminder ----

    private val _lastBackupAt = MutableStateFlow(prefs.getLong(KEY_LAST_BACKUP, 0L))
    /** Epoch millis of the last backup file written, 0 if never. */
    val lastBackupAt: StateFlow<Long> = _lastBackupAt.asStateFlow()

    fun setLastBackupAt(millis: Long) {
        prefs.edit().putLong(KEY_LAST_BACKUP, millis).apply()
        _lastBackupAt.value = millis
    }

    // ---- Locks: so people who are not comfortable with the app cannot change prices or bills by accident ----

    private val _priceListLocked = MutableStateFlow(prefs.getBoolean(KEY_LOCK_PRICES, false))
    val priceListLocked: StateFlow<Boolean> = _priceListLocked.asStateFlow()

    fun setPriceListLocked(locked: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_PRICES, locked).apply()
        _priceListLocked.value = locked
    }

    private val _billsLocked = MutableStateFlow(prefs.getBoolean(KEY_LOCK_BILLS, false))
    val billsLocked: StateFlow<Boolean> = _billsLocked.asStateFlow()

    fun setBillsLocked(locked: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_BILLS, locked).apply()
        _billsLocked.value = locked
    }

    private val _billFormat = MutableStateFlow(
        if (prefs.getString(KEY_BILL_FORMAT, null) == BillFormat.RECEIPT.name) BillFormat.RECEIPT else BillFormat.PDF
    )
    val billFormat: StateFlow<BillFormat> = _billFormat.asStateFlow()

    fun setBillFormat(format: BillFormat) {
        prefs.edit().putString(KEY_BILL_FORMAT, format.name).apply()
        _billFormat.value = format
    }

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "") }.getOrDefault(ThemeMode.LIGHT)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_BILL_FORMAT = "bill_format"
        const val KEY_LANGUAGE = "language"
        const val KEY_SHOP_NAME = "shop_name"
        const val KEY_SHOP_PHONE = "shop_phone"
        const val KEY_SHOP_ADDRESS = "shop_address"
        const val KEY_SHOP_ADDRESS2 = "shop_address2"
        const val KEY_SHOP_EMAIL = "shop_email"
        const val KEY_SHOP_UPI = "shop_upi"
        const val KEY_SHOP_PAY_NOTE = "shop_pay_note"
        const val KEY_SHOP_QR = "shop_qr_file"
        const val KEY_LOCK_PRICES = "lock_price_list"
        const val KEY_LOCK_BILLS = "lock_bills"
        const val KEY_LAST_BACKUP = "last_backup_at"
    }
}
