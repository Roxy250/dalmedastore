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
    )
}

/** Like stringResource, but uses the Kannada term for credit/payment wording when Kannada is selected. */
@Composable
fun ledgerString(@StringRes id: Int, vararg args: Any): String {
    val kannada = LocalAppLanguage.current == AppLanguage.KANNADA
    val override = if (kannada) KannadaTerms.overrides[id] else null
    return if (override != null) String.format(Locale.ENGLISH, override, *args) else stringResource(id, *args)
}
