package com.dalmeda.store.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dalmeda.store.core.settings.AppSettings
import com.dalmeda.store.core.settings.BillFormat
import com.dalmeda.store.data.backup.BackupManager
import com.dalmeda.store.data.backup.RestoreResult
import com.dalmeda.store.data.bill.ShopDetails
import com.dalmeda.store.data.bill.ShopErrors
import com.dalmeda.store.data.bill.ShopFiles
import com.dalmeda.store.data.bill.ShopRules
import com.dalmeda.store.data.customer.PhoneNumber
import com.dalmeda.store.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface BackupMessage {
    data class Exported(val ok: Boolean) : BackupMessage
    data class Restored(val result: RestoreResult) : BackupMessage
}

/** The Shop / Business Details form while it is open. */
data class ShopForm(
    val name: String,
    val phone: String,
    val address: String,
    val address2: String,
    val email: String,
    val upiId: String = "",
    val payNote: String = "",
    /** QR picture file name; a picture picked in this form is only kept if the form is saved. */
    val qrFile: String = "",
    val qrFailed: Boolean = false,
    val errors: ShopErrors = ShopErrors(),
)

class SettingsViewModel(
    private val settings: AppSettings,
    private val shopFiles: ShopFiles,
    private val backup: BackupManager,
) : ViewModel() {

    // ---- Backup & restore (the file goes wherever the person picks: Google Drive, Downloads, …) ----

    /** Epoch millis of the last backup file written, 0 = never. */
    val lastBackupAt: StateFlow<Long> = settings.lastBackupAt

    var backupBusy by mutableStateOf(false)
        private set

    /** What to tell the person after a backup or restore. */
    var backupMessage by mutableStateOf<BackupMessage?>(null)
        private set

    fun suggestedBackupName(): String = backup.suggestedFileName()

    fun exportTo(target: Uri) {
        if (backupBusy) return
        backupBusy = true
        viewModelScope.launch {
            val ok = backup.export(target)
            backupBusy = false
            backupMessage = BackupMessage.Exported(ok)
        }
    }

    fun restoreFrom(source: Uri) {
        if (backupBusy) return
        backupBusy = true
        viewModelScope.launch {
            val result = backup.restore(source)
            backupBusy = false
            backupMessage = BackupMessage.Restored(result)
        }
    }

    fun dismissBackupMessage() {
        backupMessage = null
    }

    val language: StateFlow<AppLanguage> = settings.language
    val shop: StateFlow<ShopDetails> = settings.shop

    fun setLanguage(language: AppLanguage) = settings.setLanguage(language)

    val billFormat: StateFlow<BillFormat> = settings.billFormat
    fun setBillFormat(format: BillFormat) = settings.setBillFormat(format)

    val themeMode: StateFlow<com.dalmeda.store.core.settings.ThemeMode> = settings.themeMode
    fun setThemeMode(mode: com.dalmeda.store.core.settings.ThemeMode) = settings.setThemeMode(mode)

    var shopForm by mutableStateOf<ShopForm?>(null)
        private set

    fun startEditShop() {
        val s = settings.shop.value
        shopForm = ShopForm(s.name, if (s.phone.isBlank()) "" else PhoneNumber.display(s.phone), s.address, s.address2, s.email, s.upiId, s.payNote, s.payQrFile)
    }

    fun updateShopForm(transform: (ShopForm) -> ShopForm) {
        shopForm = shopForm?.let { transform(it).copy(errors = ShopErrors()) }
    }

    fun cancelShopEdit() {
        shopForm?.let { discardPendingQr(it.qrFile) }
        shopForm = null
    }

    /** A QR picture was chosen. It replaces any picture picked earlier in this same form. */
    fun onQrPicked(uri: Uri) {
        viewModelScope.launch {
            val name = shopFiles.importQr(uri)
            val current = shopForm ?: return@launch
            if (name == null) {
                shopForm = current.copy(qrFailed = true)
                return@launch
            }
            discardPendingQr(current.qrFile)
            shopForm = current.copy(qrFile = name, qrFailed = false)
        }
    }

    fun removeQr() {
        val current = shopForm ?: return
        discardPendingQr(current.qrFile)
        shopForm = current.copy(qrFile = "")
    }

    /** Deletes a picture picked in the form that was never saved. The saved QR is never deleted (old bills use it). */
    private fun discardPendingQr(name: String) {
        if (name.isNotBlank() && name != settings.shop.value.payQrFile) shopFiles.delete(name)
    }

    /** Saves if valid. Only bills made from now on use the new details; old bills keep their own copy. */
    fun saveShop() {
        val f = shopForm ?: return
        val (details, errors) = ShopRules.validate(f.name, f.phone, f.address, f.address2, f.email, f.upiId, f.payNote)
        if (details == null) {
            shopForm = f.copy(errors = errors)
            return
        }
        settings.saveShop(details.copy(payQrFile = f.qrFile))
        shopForm = null
    }
}
