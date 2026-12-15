package com.dalmeda.store.core.pdf

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.dalmeda.store.R

/**
 * Fonts for PDF files. Noto Sans Kannada (SIL Open Font License) is bundled in res/font, so Kannada
 * product and customer names print correctly on every phone, even ones without a Kannada system font.
 * The font also contains Latin letters, digits and the ₹ sign, so a whole bill uses one consistent font.
 */
class PdfFonts(context: Context) {
    val regular: Typeface = ResourcesCompat.getFont(context, R.font.noto_sans_kannada_regular) ?: Typeface.DEFAULT
    val bold: Typeface = ResourcesCompat.getFont(context, R.font.noto_sans_kannada_bold) ?: Typeface.DEFAULT_BOLD
}
