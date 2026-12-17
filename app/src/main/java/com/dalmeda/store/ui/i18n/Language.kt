package com.dalmeda.store.ui.i18n

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import com.dalmeda.store.R
import java.util.Locale

/** The two display languages. English is the default and is never switched automatically. */
enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    KANNADA("kn");

    companion object {
        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }

/**
 * Kannada wording for the credit / payment actions only. Everything else stays English.
 * Kept in code (not in a values-kn folder) so the phone's language can never switch the app by itself.
 * Placeholders keep English numerals and the ₹ format, which come from [com.dalmeda.store.core.money.Money].
 */
object KannadaTerms {
    const val CREDIT = "ಬಾಕಿ"    // Give credit
    const val PAYMENT = "ಕಟ್"    // Receive payment

    val overrides: Map<Int, String> = mapOf(
        R.string.entry_give_credit to CREDIT,
        R.string.entry_receive_payment to PAYMENT,
        R.string.entry_type_credit to CREDIT,
        R.string.entry_type_payment to PAYMENT,
        R.string.label_credit to CREDIT,
        R.string.label_payment to PAYMENT,
        R.string.entry_save_credit to "Save $CREDIT %1\$s",
        R.string.entry_save_payment to "Save $PAYMENT %1\$s",

        // ---- Interface wording (own translations; please have a Kannada speaker review) ----
        // Product names, customer details, numbers and prices are never translated.
        R.string.nav_ledger to "ಖಾತೆ",
        R.string.nav_price_list to "ಬೆಲೆ ಪಟ್ಟಿ",
        R.string.nav_billing to "ಬಿಲ್",
        R.string.nav_settings to "ಸೆಟ್ಟಿಂಗ್ಸ್",
        R.string.price_list_title to "ಬೆಲೆ ಪಟ್ಟಿ",
        R.string.settings_title to "ಸೆಟ್ಟಿಂಗ್ಸ್",
        R.string.billing_title to "ಬಿಲ್ಲಿಂಗ್",
        R.string.reports_title to "ವರದಿಗಳು",
        R.string.action_save to "ಉಳಿಸಿ",
        R.string.action_cancel to "ರದ್ದುಮಾಡಿ",
        R.string.action_close to "ಮುಚ್ಚಿ",
        R.string.action_done to "ಮುಗಿದಿದೆ",
        R.string.action_remove to "ತೆಗೆದುಹಾಕಿ",
        R.string.action_edit to "ತಿದ್ದಿ",
        R.string.action_change to "ಬದಲಿಸಿ",
        R.string.filter_all to "ಎಲ್ಲಾ",
        R.string.filter_owing to "ಬಾಕಿ ಇರುವವರು",
        R.string.product_add to "ಸರಕು ಸೇರಿಸಿ",
        R.string.categories_manage to "ವರ್ಗಗಳು",
        R.string.dash_total_outstanding to "ಒಟ್ಟು ಬಾಕಿ",
        R.string.dash_credit_today to "ಇಂದಿನ ಬಾಕಿ",
        R.string.dash_received_today to "ಇಂದು ಸ್ವೀಕಾರ",
        R.string.label_outstanding to "ಬಾಕಿ ಮೊತ್ತ",
        R.string.label_settled to "ಚುಕ್ತಾ",
        R.string.label_advance to "ಮುಂಗಡ",
        R.string.period_today to "ಇಂದು",
        R.string.period_yesterday to "ನಿನ್ನೆ",
        R.string.period_this_week to "ಈ ವಾರ",
        R.string.period_this_month to "ಈ ತಿಂಗಳು",
        R.string.period_last_month to "ಕಳೆದ ತಿಂಗಳು",
        R.string.settings_section_language to "ಭಾಷೆ",
        R.string.settings_section_shop to "ಅಂಗಡಿ ವಿವರಗಳು",
        R.string.field_shop_name to "ಅಂಗಡಿಯ ಹೆಸರು",
        R.string.field_shop_address to "ವಿಳಾಸ",
        R.string.field_shop_address2 to "ವಿಳಾಸ ಸಾಲು 2 (ಐಚ್ಛಿಕ)",
        R.string.field_shop_email to "ಇಮೇಲ್ (ಐಚ್ಛಿಕ)",
        R.string.bill_new to "ಹೊಸ ಬಿಲ್",
        R.string.bill_no to "ಬಿಲ್ ಸಂ. %1\$s",
        R.string.bill_added_to_credit to "ಬಾಕಿಗೆ ಸೇರಿದೆ",
        R.string.bill_generate_share to "PDF ಮಾಡಿ ಹಂಚಿಕೊಳ್ಳಿ",
        R.string.bill_save_copy to "ಪ್ರತಿ ಉಳಿಸಿ",
        R.string.bill_share to "ಹಂಚಿಕೊಳ್ಳಿ",
        R.string.bill_error_no_items to "ಕನಿಷ್ಠ ಒಂದು ಸರಕು ಸೇರಿಸಿ",
        R.string.entry_add_products to "ಸರಕುಗಳನ್ನು ಸೇರಿಸಿ",
        R.string.entry_add_more_products to "ಇನ್ನಷ್ಟು ಸರಕು ಸೇರಿಸಿ",
        R.string.entry_items_total to "ಒಟ್ಟು",
        R.string.bill_discard_title to "ಈ ಬಿಲ್ ಬಿಡಬೇಕೆ?",
        R.string.bill_discard_body to "ಸೇರಿಸಿದ ಸರಕುಗಳು ಹೋಗುತ್ತವೆ.",
        R.string.bill_discard_confirm to "ಬಿಡಿ",
        R.string.bill_keep_editing to "ತಿದ್ದುವುದನ್ನು ಮುಂದುವರಿಸಿ",
        R.string.bill_items_header to "ಸರಕುಗಳು (%1\$d)",
        R.string.bill_empty_items to "ಇನ್ನೂ ಸರಕು ಇಲ್ಲ. ಕೆಳಗೆ ಒತ್ತಿ ಸೇರಿಸಿ.",
        R.string.picker_add_custom to "ಪಟ್ಟಿಯಲ್ಲಿ ಇಲ್ಲವೇ? ಸರಕು ಸೇರಿಸಿ",
        R.string.custom_item_title to "ಪಟ್ಟಿಯಲ್ಲಿ ಇಲ್ಲದ ಸರಕು ಸೇರಿಸಿ",
        R.string.custom_item_price to "ಬೆಲೆ",
        R.string.custom_item_quantity to "ಪ್ರಮಾಣ",
        R.string.custom_item_save to "ಬೆಲೆ ಪಟ್ಟಿಗೂ ಉಳಿಸಿ",
        R.string.custom_item_add to "ಸೇರಿಸಿ",
        R.string.quantity_dialog_title to "ಎಷ್ಟು?",
        R.string.field_extra_prices_help to "ಒಂದು ಬೆಲೆ ಸೇರಿಸಿ, ಉದಾ. 35",
        R.string.error_extra_prices to "35 ಹೀಗೆ ಒಂದು ಬೆಲೆ ಬರೆಯಿರಿ. ಒಂದೇ ಬೆಲೆಯನ್ನು ಎರಡು ಬಾರಿ ಸೇರಿಸಲಾಗದು.",
        R.string.price_add to "ಬೆಲೆ ಸೇರಿಸಿ",
        R.string.bulk_title to "ಹೆಚ್ಚು ಖರೀದಿಗೆ ಬೆಲೆ (ಬೇಕಿದ್ದರೆ)",
        R.string.bulk_help to "ಗ್ರಾಹಕರು ಹೆಚ್ಚು ಕೊಂಡರೆ ಪ್ರತಿ ಯೂನಿಟ್‌ಗೆ ಕಡಿಮೆ ಬೆಲೆ. ಸಾಮಾನ್ಯ ಬೆಲೆಗೆ ಮಾತ್ರ ಅನ್ವಯ. ಇಡೀ ಸಾಲಿಗೆ ಕಡಿಮೆ ಬೆಲೆ ಸಿಗುತ್ತದೆ.",
        R.string.bulk_from to "ಇಷ್ಟರಿಂದ",
        R.string.bulk_price to "ಪ್ರತಿ ಯೂನಿಟ್ ಬೆಲೆ",
        R.string.bulk_add to "ಹೆಚ್ಚು ಖರೀದಿ ಬೆಲೆ ಸೇರಿಸಿ",
        R.string.error_bulk to "ಪ್ರತಿ ಸಾಲಿನ ಎರಡೂ ಪೆಟ್ಟಿಗೆಗಳಲ್ಲಿ ಸಂಖ್ಯೆ ತುಂಬಿ.",
        R.string.price_edit_title to "ಬೆಲೆ ಬದಲಿಸಿ",
        R.string.price_edit_label to "ಈ ಬಿಲ್‌ಗೆ ಬೆಲೆ",
        R.string.price_edit_original to "ಬೆಲೆ ಪಟ್ಟಿ: %1\$s",
        R.string.price_reset to "ಬೆಲೆ ಪಟ್ಟಿಯ ಬೆಲೆ ಬಳಸಿ",
        R.string.price_saved_tag to "%1\$s ಉಳಿತಾಯ",
        R.string.bill_you_saved to "ನೀವು %1\$s ಉಳಿಸಿದ್ದೀರಿ",
        R.string.settings_section_bill_format to "ಬಿಲ್ ರೂಪ",
        R.string.bill_format_pdf to "A4 PDF ಬಿಲ್ (ಲೆಟರ್‌ಹೆಡ್ ಸಹಿತ)",
        R.string.bill_format_receipt to "ಸಣ್ಣ ರಸೀದಿ ಚಿತ್ರ (ಕಪ್ಪು-ಬಿಳುಪು)",
        R.string.bill_format_help to "ಹಂಚಿಕೊಳ್ಳಿ ಬಟನ್ ಏನು ಕಳುಹಿಸುತ್ತದೆ ಎಂದು ಆರಿಸಿ. ಇನ್ನೊಂದು ರೂಪ ಬಿಲ್‌ನ ⋮ ಮೆನುವಿನಲ್ಲಿ ಇರುತ್ತದೆ.",
        R.string.bill_share_as_receipt to "ರಸೀದಿ ಚಿತ್ರವಾಗಿ ಹಂಚಿ",
        R.string.bill_share_as_pdf to "PDF ಆಗಿ ಹಂಚಿ",
        R.string.field_extra_prices to "ಇತರ ಬೆಲೆಗಳು (ಬೇಕಿದ್ದರೆ)",
        R.string.product_more_prices to "+%1\$d ಇನ್ನೂ",
        R.string.price_dialog_title to "ಯಾವ ಬೆಲೆ?",
        R.string.shop_payment_title to "ಪಾವತಿ ವಿವರಗಳು (ಬಿಲ್ ಕೆಳಗೆ ಮುದ್ರಿತ)",
        R.string.shop_qr_choose to "UPI QR ಚಿತ್ರ ಆರಿಸಿ",
        R.string.shop_qr_change to "QR ಚಿತ್ರ ಬದಲಿಸಿ",
        R.string.shop_qr_added to "UPI QR ಸೇರಿಸಲಾಗಿದೆ",
        R.string.shop_qr_failed to "ಆ ಚಿತ್ರ ಬಳಸಲಾಗಲಿಲ್ಲ. ಬೇರೆ ಚಿತ್ರ ಪ್ರಯತ್ನಿಸಿ.",
        R.string.shop_upi_line to "UPI: %1\$s",
        R.string.lock_list_lock to "ಪಟ್ಟಿ ಲಾಕ್ ಮಾಡಿ",
        R.string.lock_list_unlock to "ಪಟ್ಟಿ ಅನ್‌ಲಾಕ್ ಮಾಡಿ",
        R.string.lock_list_unlock_title to "ಬೆಲೆ ಪಟ್ಟಿ ಅನ್‌ಲಾಕ್ ಮಾಡಬೇಕೆ?",
        R.string.lock_list_unlock_body to "ನೀವು ಸರಕು ಮತ್ತು ಬೆಲೆಗಳನ್ನು ಸೇರಿಸಲು, ಬದಲಿಸಲು ಮತ್ತು ತೆಗೆಯಲು ಸಾಧ್ಯ.",
        R.string.category_add_new to "ಹೊಸ ವರ್ಗ ಸೇರಿಸಿ",
        R.string.bill_edit_title to "ಬಿಲ್ %1\$s ತಿದ್ದಿ",
        R.string.bill_save_changes to "ಬದಲಾವಣೆ ಉಳಿಸಿ ಮತ್ತು PDF ಹಂಚಿ",
        R.string.bill_edit_note_credit to "ಈ ಬಿಲ್ ಗ್ರಾಹಕರ ಬಾಕಿಯಲ್ಲಿದೆ. ಉಳಿಸಿದರೆ ಲೆಕ್ಕದ ಆ ದಾಖಲೆ ಸರಿಪಡಿಸಲಾಗುತ್ತದೆ; ಹಳೆಯದು ರದ್ದಾಗಿ ಕಾಣುತ್ತದೆ.",
        R.string.bill_edit_note_plain to "ಈ ಬಿಲ್ ಬಾಕಿಗೆ ಸೇರಿಸಿಲ್ಲ, ಆದ್ದರಿಂದ ಗ್ರಾಹಕರ ಬಾಕಿ ಬದಲಾಗುವುದಿಲ್ಲ.",
        R.string.bill_edit to "ಬಿಲ್ ತಿದ್ದಿ",
        R.string.bill_delete to "ಬಿಲ್ ಅಳಿಸಿ",
        R.string.bill_delete_title to "ಬಿಲ್ %1\$s ಅಳಿಸಬೇಕೆ?",
        R.string.bill_delete_body_credit to "ಬಿಲ್ ಪಟ್ಟಿಯಿಂದ ತೆಗೆಯಲಾಗುತ್ತದೆ ಮತ್ತು ಗ್ರಾಹಕರ ಲೆಕ್ಕದಲ್ಲಿ ಅದರ ಬಾಕಿ ರದ್ದಾಗುತ್ತದೆ. ಲೆಕ್ಕದಲ್ಲಿ ಇದರ ದಾಖಲೆ ಉಳಿಯುತ್ತದೆ.",
        R.string.bill_delete_body_plain to "ಬಿಲ್ ಪಟ್ಟಿಯಿಂದ ತೆಗೆಯಲಾಗುತ್ತದೆ. ಗ್ರಾಹಕರ ಬಾಕಿ ಬದಲಾಗುವುದಿಲ್ಲ.",
        R.string.bill_delete_confirm to "ಅಳಿಸಿ",
        R.string.bills_lock to "ಬಿಲ್‌ಗಳನ್ನು ಲಾಕ್ ಮಾಡಿ",
        R.string.bills_unlock to "ಬಿಲ್‌ಗಳನ್ನು ಅನ್‌ಲಾಕ್ ಮಾಡಿ",
        R.string.bills_unlock_title to "ಬಿಲ್‌ಗಳನ್ನು ಅನ್‌ಲಾಕ್ ಮಾಡಬೇಕೆ?",
        R.string.bills_unlock_body to "ನೀವು ಬಿಲ್‌ಗಳನ್ನು ತಿದ್ದಲು ಮತ್ತು ಅಳಿಸಲು ಸಾಧ್ಯ.",
        R.string.bill_edited_tag to "ತಿದ್ದಲಾಗಿದೆ",
        R.string.settings_section_backup to "ಬ್ಯಾಕಪ್ ಮತ್ತು ಮರುಸ್ಥಾಪನೆ",
        R.string.backup_help to "ನಿಮ್ಮ ಎಲ್ಲಾ ಮಾಹಿತಿಯನ್ನು (ಗ್ರಾಹಕರು, ಲೆಕ್ಕ, ಬಿಲ್, ಬೆಲೆ, ಫೋಟೋ) ಒಂದು ಫೈಲ್ ಆಗಿ ಉಳಿಸಿ. ಫೈಲ್ ಆಯ್ಕೆ ತೆರೆದಾಗ ಆನ್‌ಲೈನ್ ಸುರಕ್ಷತೆಗೆ Google Drive ಆರಿಸಿ. ಹೊಸ ಫೋನ್‌ಗೆ ಹೋಗುವಾಗ ಅಲ್ಲಿ ಆ ಫೈಲ್ ಮರುಸ್ಥಾಪಿಸಿ.",
        R.string.backup_never to "ಇನ್ನೂ ಬ್ಯಾಕಪ್ ಇಲ್ಲ. ದಯವಿಟ್ಟು ಒಂದು ಮಾಡಿ.",
        R.string.backup_last to "ಕೊನೆಯ ಬ್ಯಾಕಪ್: %1\$s",
        R.string.backup_now to "ಈಗ ಬ್ಯಾಕಪ್ ಮಾಡಿ",
        R.string.backup_restore to "ಬ್ಯಾಕಪ್ ಫೈಲ್‌ನಿಂದ ಮರುಸ್ಥಾಪಿಸಿ",
        R.string.backup_privacy to "ಈ ಫೈಲ್‌ನಲ್ಲಿ ಗ್ರಾಹಕರ ವಿವರಗಳಿವೆ. ಖಾಸಗಿಯಾಗಿ ಇಡಿ.",
        R.string.backup_done to "ಬ್ಯಾಕಪ್ ಉಳಿಸಲಾಗಿದೆ.",
        R.string.backup_failed to "ಬ್ಯಾಕಪ್ ಉಳಿಸಲಾಗಲಿಲ್ಲ. ಮತ್ತೆ ಪ್ರಯತ್ನಿಸಿ.",
        R.string.restore_confirm_title to "ಈ ಬ್ಯಾಕಪ್ ಮರುಸ್ಥಾಪಿಸಬೇಕೆ?",
        R.string.restore_confirm_body to "ಈ ಫೋನ್‌ನಲ್ಲಿರುವ ಎಲ್ಲವೂ ಬ್ಯಾಕಪ್ ಫೈಲ್‌ನಲ್ಲಿರುವುದರಿಂದ ಬದಲಾಗುತ್ತದೆ. ಮೊದಲು ಈಗಿನ ಮಾಹಿತಿಯ ಸುರಕ್ಷಿತ ಪ್ರತಿ ಈ ಫೋನ್‌ನಲ್ಲಿ ಇಡಲಾಗುತ್ತದೆ.",
        R.string.restore_confirm_go to "ನನ್ನ ಮಾಹಿತಿ ಬದಲಿಸಿ",
        R.string.restore_done to "ಮರುಸ್ಥಾಪಿಸಲಾಗಿದೆ: %1\$d ಗ್ರಾಹಕರು, %2\$d ಲೆಕ್ಕದ ದಾಖಲೆ, %3\$d ಬಿಲ್, %4\$d ಸರಕು.",
        R.string.restore_not_backup to "ಅದು D Almeda Store ಬ್ಯಾಕಪ್ ಅಲ್ಲ.",
        R.string.restore_newer to "ಈ ಬ್ಯಾಕಪ್ ಹೊಸ ಆವೃತ್ತಿಯ ಆ್ಯಪ್‌ನಿಂದ ಮಾಡಲಾಗಿದೆ. ಮೊದಲು ಆ್ಯಪ್ ಅಪ್‌ಡೇಟ್ ಮಾಡಿ.",
        R.string.settings_section_appearance to "ರೂಪ ಮತ್ತು ಬಿಲ್",
        R.string.settings_theme to "ಥೀಮ್",
        R.string.theme_light to "ಬೆಳಕು",
        R.string.theme_dark to "ಕತ್ತಲು",
        R.string.theme_amoled to "ಕಪ್ಪು (AMOLED)",
        R.string.bill_format_pdf_short to "A4 · ಬಣ್ಣ",
        R.string.bill_format_receipt_short to "ಸ್ಲಿಮ್ · ಕಪ್ಪು-ಬಿಳುಪು",
        R.string.customer_quick_add to "“%1\$s” ಅನ್ನು ಹೊಸ ಗ್ರಾಹಕರಾಗಿ ಸೇರಿಸಿ",
        R.string.customer_added_toast to "%1\$s ಸೇರಿಸಲಾಗಿದೆ. ಫೋನ್ ಮತ್ತು ಫೋಟೋ ನಂತರ ಸೇರಿಸಬಹುದು.",
        R.string.photo_tap_hint to "ಫೋಟೋ ಬದಲಿಸಲು ಅದನ್ನು ಒತ್ತಿ",
        R.string.quick_item_quantity to "ಪ್ರಮಾಣ (ಐಚ್ಛಿಕ, ಉದಾ. 100 g)",
        R.string.quick_item_price to "ಈ ಸಾಲಿನ ಬೆಲೆ",
        R.string.variants_title to "ಬೇರೆ ರೂಪಗಳು (ಬೇಕಿದ್ದರೆ)",
        R.string.variants_help to "ಗಾತ್ರ ಅಥವಾ ಬೆಲೆ ಬೇರೆಯಾಗಿರುವ ವಸ್ತುಗಳಿಗೆ, ಉದಾ. ಸಣ್ಣದು ₹10, ದೊಡ್ಡದು ₹35. ಪ್ರತಿಯೊಂದಕ್ಕೂ ತನ್ನದೇ ಬಾರ್‌ಕೋಡ್ ಇರಬಹುದು.",
        R.string.variant_default to "ಮುಖ್ಯ ರೂಪ · ₹%1\$s",
        R.string.variant_n to "ರೂಪ %1\$d",
        R.string.variant_label to "ಹೆಸರು (ಉದಾ. ದೊಡ್ಡದು)",
        R.string.variant_barcode to "ಬಾರ್‌ಕೋಡ್ (ಬೇಕಿದ್ದರೆ)",
        R.string.variant_add to "ರೂಪ ಸೇರಿಸಿ",
        R.string.error_variants to "ರೂಪಗಳನ್ನು ನೋಡಿ: ಪ್ರತಿಯೊಂದಕ್ಕೂ ಬೆಲೆ ಬೇಕು, ಎರಡು ಒಂದೇ ಆಗಿರಬಾರದು, ಒಂದು ಬಾರ್‌ಕೋಡ್ ಒಮ್ಮೆ ಮಾತ್ರ ಬಳಸಬಹುದು.",
        R.string.error_barcode_used to "ಈ ಬಾರ್‌ಕೋಡ್ ಈಗಾಗಲೇ %1\$s ಗೆ ಇದೆ.",
        R.string.barcode_check_warning to "ಚೆಕ್ ಅಂಕೆ ತಪ್ಪಾಗಿ ಕಾಣುತ್ತಿದೆ. ಆದರೂ ಉಳಿಸಬಹುದು.",
        R.string.scan_barcode to "ಬಾರ್‌ಕೋಡ್ ಸ್ಕ್ಯಾನ್",
        R.string.scan_failed to "ಸ್ಕ್ಯಾನರ್ ಸಿಗುತ್ತಿಲ್ಲ. ಒಮ್ಮೆ ಇಂಟರ್ನೆಟ್ ಆನ್ ಮಾಡಿ ಮತ್ತೆ ಪ್ರಯತ್ನಿಸಿ.",
        R.string.barcode_new_item to "ಹೊಸ ಬಾರ್‌ಕೋಡ್: %1\$s",
        R.string.barcode_unknown_title to "ಈ ಬಾರ್‌ಕೋಡ್ ಪಟ್ಟಿಯಲ್ಲಿ ಇಲ್ಲ",
        R.string.barcode_unknown_body to "ಬಾರ್‌ಕೋಡ್ %1\$s ಇರುವ ವಸ್ತು ಇಲ್ಲ. ಹೊಸ ವಸ್ತುವಾಗಿ ಸೇರಿಸಬೇಕೆ?",
        R.string.barcode_unknown_add to "ವಸ್ತು ಸೇರಿಸಿ",
        R.string.barcode_added_toast to "ಸೇರಿಸಲಾಗಿದೆ: %1\$s",
        R.string.restore_failed to "ಬ್ಯಾಕಪ್ ಮರುಸ್ಥಾಪಿಸಲಾಗಲಿಲ್ಲ. ನಿಮ್ಮ ಈಗಿನ ಮಾಹಿತಿ ಬದಲಾಗಿಲ್ಲ.",
    )
}

/** Like stringResource, but uses the Kannada text when Kannada is selected and a translation exists. */
@Composable
fun appString(@StringRes id: Int, vararg args: Any): String {
    val kannada = LocalAppLanguage.current == AppLanguage.KANNADA
    val override = if (kannada) KannadaTerms.overrides[id] else null
    return if (override != null) String.format(Locale.ENGLISH, override, *args) else stringResource(id, *args)
}
