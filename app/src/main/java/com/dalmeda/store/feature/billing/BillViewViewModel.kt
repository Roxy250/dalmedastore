package com.dalmeda.store.feature.billing

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.dalmeda.store.core.settings.AppSettings
import com.dalmeda.store.core.settings.BillFormat
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.bill.Bill
import com.dalmeda.store.data.bill.BillPdfWriter
import com.dalmeda.store.data.bill.BillReceiptWriter
import com.dalmeda.store.data.bill.BillRepository
import com.dalmeda.store.ui.navigation.BillViewRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface BillViewState {
    data object Loading : BillViewState
    data object NotFound : BillViewState
    data object FileProblem : BillViewState
    /**
     * [file] is the A4 PDF. [receipt] is the slim receipt image, made when Settings → Bill format asks for it.
     * [shareFile] is what the Share and Save buttons send.
     */
    data class Ready(val bill: Bill, val file: File, val receipt: File? = null) : BillViewState {
        val shareFile: File get() = receipt ?: file
        val shareMime: String get() = if (receipt != null) "image/png" else "application/pdf"
    }
}

/** Shows one saved bill: preview, share, save a copy. Re-creates the PDF from the saved bill if the file is missing. */
class BillViewViewModel(
    handle: SavedStateHandle,
    private val bills: BillRepository,
    private val writer: BillPdfWriter,
    private val receiptWriter: BillReceiptWriter,
    private val time: TimeProvider,
    private val settings: AppSettings,
) : ViewModel() {

    /** While locked, a bill cannot be edited or deleted. */
    val locked: StateFlow<Boolean> = settings.billsLocked

    private val route = handle.toRoute<BillViewRoute>()

    /** True once the share sheet was opened automatically after generating, so rotation doesn't repeat it. */
    private var autoShareHandled: Boolean = handle.get<Boolean>(KEY_AUTO_DONE) == true
    private val handleRef = handle

    var state by mutableStateOf<BillViewState>(BillViewState.Loading)
        private set

    /** Result of "Save a copy": true = saved, false = failed, null = nothing to show. */
    var saveResult by mutableStateOf<Boolean?>(null)
        private set

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val bill = bills.getBill(route.billId)
            if (bill == null) {
                state = BillViewState.NotFound
                return@launch
            }
            state = try {
                var file = writer.fileFor(bill)
                if (!file.exists() || file.length() == 0L) file = writer.write(bill, time.zone())
                val receipt = if (settings.billFormat.value == BillFormat.RECEIPT) receiptWriter.write(bill, time.zone()) else null
                BillViewState.Ready(bill, file, receipt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                BillViewState.FileProblem
            }
        }
    }

    /** True once if this screen was opened right after generating and the share sheet should open. */
    fun consumeAutoShare(): Boolean {
        if (!route.autoShare || autoShareHandled) return false
        autoShareHandled = true
        handleRef[KEY_AUTO_DONE] = true
        return true
    }

    /** Copies the PDF to a location the user picked (Downloads, Drive, …). */
    fun saveCopy(resolver: ContentResolver, target: Uri) {
        val ready = state as? BillViewState.Ready ?: return
        viewModelScope.launch {
            saveResult = try {
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(target)?.use { out -> ready.shareFile.inputStream().use { it.copyTo(out) } } != null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
        }
    }

    /** Makes the slim receipt image on demand (for "Share as receipt image" when the bill format is PDF). */
    fun makeReceipt(onReady: (File) -> Unit) {
        val ready = state as? BillViewState.Ready ?: return
        viewModelScope.launch {
            try {
                onReady(receiptWriter.write(ready.bill, time.zone()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deleteFailed = false
                saveResult = false
            }
        }
    }

    var deleteFailed by mutableStateOf(false)
        private set

    /** Deletes this bill (and reverses its credit entry), then calls [onDone]. */
    fun deleteBill(onDone: () -> Unit) {
        val ready = state as? BillViewState.Ready ?: return
        viewModelScope.launch {
            try {
                bills.delete(ready.bill.id)
                runCatching { writer.fileFor(ready.bill).delete() }
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deleteFailed = true
            }
        }
    }

    fun dismissDeleteFailed() {
        deleteFailed = false
    }

    fun dismissSaveResult() {
        saveResult = null
    }

    private companion object {
        const val KEY_AUTO_DONE = "auto_share_done"
    }
}
