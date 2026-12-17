package com.dalmeda.store.feature.entry

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.dalmeda.store.R
import com.dalmeda.store.ui.components.rememberBarcodeScanner
import com.dalmeda.store.ui.i18n.appString

/** What the billing screens do with barcodes: [scan] opens the camera, [submit] handles typed / keyboard-scanner text. */
@Stable
class BarcodeActions(val scan: () -> Unit, val submit: (String) -> Unit)

/**
 * Shared by the new-bill and credit-entry screens. A known barcode adds that variant and shows a short toast;
 * an unknown one asks "add it as a new item?" and then calls [onAddNew] with the code.
 */
@Composable
fun rememberBarcodeActions(
    lookup: (raw: String, onFound: (String) -> Unit, onUnknown: (String) -> Unit) -> Unit,
    onAddNew: (code: String) -> Unit,
): BarcodeActions {
    val context = LocalContext.current
    val scanner = rememberBarcodeScanner()
    var unknown by remember { mutableStateOf<String?>(null) }
    val addedTemplate = appString(R.string.barcode_added_toast, "\u0001")
    val failedText = appString(R.string.scan_failed)

    val submit: (String) -> Unit = { raw ->
        lookup(
            raw,
            { name -> Toast.makeText(context, addedTemplate.replace("\u0001", name), Toast.LENGTH_SHORT).show() },
            { code -> unknown = code },
        )
    }
    unknown?.let { code ->
        AlertDialog(
            onDismissRequest = { unknown = null },
            title = { Text(appString(R.string.barcode_unknown_title)) },
            text = { Text(appString(R.string.barcode_unknown_body, code)) },
            confirmButton = { TextButton(onClick = { unknown = null; onAddNew(code) }) { Text(appString(R.string.barcode_unknown_add)) } },
            dismissButton = { TextButton(onClick = { unknown = null }) { Text(appString(R.string.action_cancel)) } },
        )
    }
    return remember(context, scanner) {
        BarcodeActions(
            scan = { scanner.scan(onResult = { code -> submit(code) }, onFailure = { Toast.makeText(context, failedText, Toast.LENGTH_LONG).show() }) },
            submit = { raw -> submit(raw) },
        )
    }
}
