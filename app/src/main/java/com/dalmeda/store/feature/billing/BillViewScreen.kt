package com.dalmeda.store.feature.billing

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.R
import com.dalmeda.store.core.share.Share
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.EmptyState
import com.dalmeda.store.ui.i18n.appString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A saved bill: scroll through the real PDF, share it (WhatsApp, Gmail, Bluetooth, …) or save a copy.
 * Opens the share sheet by itself once, right after "Generate & Share PDF".
 */
@Composable
fun BillViewScreen(
    onBack: () -> Unit,
    onEdit: (billId: String) -> Unit,
    viewModel: BillViewViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val context = LocalContext.current
    val state = viewModel.state
    val shareTitle = appString(R.string.bill_share_title)

    val savePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) viewModel.saveCopy(context.contentResolver, uri)
    }

    val savedText = appString(R.string.bill_saved_toast)
    val saveFailedText = appString(R.string.bill_save_failed)
    LaunchedEffect(viewModel.saveResult) {
        viewModel.saveResult?.let {
            Toast.makeText(context, if (it) savedText else saveFailedText, Toast.LENGTH_LONG).show()
            viewModel.dismissSaveResult()
        }
    }

    val ready = state as? BillViewState.Ready
    val locked by viewModel.locked.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ready?.file) {
        if (ready != null && viewModel.consumeAutoShare()) {
            Share.file(context, ready.shareFile, ready.shareMime, shareTitle)
        }
    }

    if (confirmDelete && ready != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(appString(R.string.bill_delete_title, ready.bill.numberLabel)) },
            text = {
                Text(appString(if (ready.bill.ledgerEntryId != null) R.string.bill_delete_body_credit else R.string.bill_delete_body_plain))
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.deleteBill(onBack) }) {
                    Text(appString(R.string.bill_delete_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(appString(R.string.action_cancel)) } },
        )
    }
    if (viewModel.deleteFailed) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteFailed,
            text = { Text(appString(R.string.error_action_failed)) },
            confirmButton = { TextButton(onClick = viewModel::dismissDeleteFailed) { Text(appString(R.string.action_close)) } },
        )
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (ready != null) appString(R.string.bill_no, ready.bill.numberLabel) else appString(R.string.billing_title),
                onBack = onBack,
                actions = {
                    if (ready != null) {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = appString(R.string.cd_more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            // The format that is not the default is always one tap away.
                            DropdownMenuItem(
                                text = { Text(appString(if (ready.receipt != null) R.string.bill_share_as_pdf else R.string.bill_share_as_receipt)) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    if (ready.receipt != null) Share.file(context, ready.file, "application/pdf", shareTitle)
                                    else viewModel.makeReceipt { Share.file(context, it, "image/png", shareTitle) }
                                },
                            )
                            if (!locked) {
                                DropdownMenuItem(
                                    text = { Text(appString(R.string.bill_edit)) },
                                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                    onClick = { menuOpen = false; onEdit(ready.bill.id) },
                                )
                                DropdownMenuItem(
                                    text = { Text(appString(R.string.bill_delete), color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menuOpen = false; confirmDelete = true },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (ready != null) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { savePicker.launch(ready.shareFile.name) },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                        ) { Text(appString(R.string.bill_save_copy)) }
                        Button(
                            onClick = { Share.file(context, ready.shareFile, ready.shareMime, shareTitle) },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Text("  " + appString(R.string.bill_share))
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (state) {
                BillViewState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                BillViewState.NotFound -> EmptyState(Icons.Filled.Share, appString(R.string.bill_not_found), "")
                BillViewState.FileProblem -> EmptyState(Icons.Filled.Share, appString(R.string.bill_file_problem), "")
                is BillViewState.Ready -> Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.bill.ledgerEntryId != null) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                            Text(
                                appString(R.string.bill_info_added, state.bill.total.format(), state.bill.customerName),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    if (state.receipt != null) ReceiptPreview(state.receipt) else PdfPages(state.file)
                }
            }
        }
    }
}

/** The slim receipt, shown at a phone-friendly width on a white card. */
@Composable
private fun ReceiptPreview(file: File) {
    var image by remember(file) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file) {
        image = withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(file.path) }
    }
    val bmp = image
    if (bmp == null) {
        Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Surface(shadowElevation = 3.dp, color = androidx.compose.ui.graphics.Color.White) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth(0.9f),
                )
            }
        }
    }
}

/** Draws every page of [file] as an image, using Android's PdfRenderer. */
@Composable
private fun PdfPages(file: File) {
    val density = LocalDensity.current
    val widthPx = with(density) { (LocalConfiguration.current.screenWidthDp.dp - 24.dp).roundToPx() }.coerceIn(300, 1400)
    var pages by remember(file, widthPx) { mutableStateOf<List<Bitmap>?>(null) }
    LaunchedEffect(file, widthPx) {
        pages = withContext(Dispatchers.IO) { renderPages(file, widthPx) }
    }
    val list = pages
    if (list == null) {
        Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        list.forEach { bitmap ->
            Surface(shadowElevation = 3.dp, color = androidx.compose.ui.graphics.Color.White) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun renderPages(file: File, widthPx: Int): List<Bitmap> {
    val result = ArrayList<Bitmap>()
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = PdfRenderer(pfd)
    try {
        for (i in 0 until renderer.pageCount) {
            val page = renderer.openPage(i)
            try {
                val height = (widthPx.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                result += bitmap
            } finally {
                page.close()
            }
        }
    } finally {
        renderer.close()
        pfd.close()
    }
    return result
}
