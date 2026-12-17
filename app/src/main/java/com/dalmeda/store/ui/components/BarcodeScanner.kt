package com.dalmeda.store.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/** A small barcode glyph (the core icon set has none): vertical bars of different widths. */
val BarcodeIcon: ImageVector = ImageVector.Builder(
    name = "Barcode", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).apply {
    val bars = listOf(3f to 1.5f, 6f to 1f, 8.5f to 2.5f, 12.5f to 1f, 15f to 2f, 18.5f to 1f, 20.5f to 1.5f)
    for ((x, w) in bars) {
        path(fill = SolidColor(Color.Black)) {
            moveTo(x, 5f); lineTo(x + w, 5f); lineTo(x + w, 19f); lineTo(x, 19f); close()
        }
    }
}.build()

/**
 * Opens Google's code scanner (no camera permission; the screen comes from Google Play services). It was tried
 * on the shop phone in the "Barcode Test" app: about 1.5–2 s per scan. The first use may download the module.
 */
class BarcodeScanner(private val context: Context) {
    fun scan(onResult: (String) -> Unit, onFailure: (String) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E, Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39,
            )
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { code -> code.rawValue?.let(onResult) }
            .addOnFailureListener { e -> onFailure(e.message.orEmpty()) }
    }
}

@Composable
fun rememberBarcodeScanner(): BarcodeScanner {
    val context = LocalContext.current
    return remember(context) { BarcodeScanner(context) }
}
