package com.dalmeda.store.feature.settings

import com.dalmeda.store.ui.i18n.appString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import android.graphics.BitmapFactory
import java.time.ZoneId
import com.dalmeda.store.data.backup.RestoreResult
import com.dalmeda.store.core.time.TimeFormat
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.dalmeda.store.data.bill.ShopFiles
import com.dalmeda.store.data.customer.PhoneNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.dalmeda.store.data.bill.ShopNameError
import com.dalmeda.store.data.bill.ShopRules
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.core.settings.BillFormat
import com.dalmeda.store.ui.i18n.AppLanguage
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dalmeda.store.BuildConfig
import com.dalmeda.store.R
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.theme.AppTheme

/**
 * Settings tab. Later phases add sections here:
 *   Phase 4: manage categories · Phase 6: backup, restore, export
 *   Phase 7: shop account and sync · Phase 8: PIN / biometric lock
 * The "Build status" card is for the trial period in the shop and is removed in Phase 8.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val shop by viewModel.shop.collectAsStateWithLifecycle()
    viewModel.shopForm?.let { ShopDialog(it, viewModel) }
    Scaffold(topBar = { AppTopBar(title = appString(R.string.settings_title)) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsSection(appString(R.string.settings_section_language)) {
                LanguageRow("English", language == AppLanguage.ENGLISH) { viewModel.setLanguage(AppLanguage.ENGLISH) }
                HorizontalDivider()
                LanguageRow("ಕನ್ನಡ (Kannada)", language == AppLanguage.KANNADA) { viewModel.setLanguage(AppLanguage.KANNADA) }
                HorizontalDivider()
                Text(
                    appString(R.string.settings_language_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
            val billFormat by viewModel.billFormat.collectAsStateWithLifecycle()
            SettingsSection(appString(R.string.settings_section_bill_format)) {
                LanguageRow(appString(R.string.bill_format_pdf), billFormat == BillFormat.PDF) { viewModel.setBillFormat(BillFormat.PDF) }
                HorizontalDivider()
                LanguageRow(appString(R.string.bill_format_receipt), billFormat == BillFormat.RECEIPT) { viewModel.setBillFormat(BillFormat.RECEIPT) }
                HorizontalDivider()
                Text(
                    appString(R.string.bill_format_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
            SettingsSection(appString(R.string.settings_section_shop)) {
                Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(shop.name, style = MaterialTheme.typography.titleMedium)
                    if (shop.address.isNotBlank()) Text(shop.address, style = MaterialTheme.typography.bodyMedium)
                    if (shop.address2.isNotBlank()) Text(shop.address2, style = MaterialTheme.typography.bodyMedium)
                    if (shop.phone.isNotBlank()) Text(appString(R.string.shop_mobile_line, shop.phoneDisplay), style = MaterialTheme.typography.bodyMedium)
                    if (shop.email.isNotBlank()) Text(shop.email, style = MaterialTheme.typography.bodyMedium)
                    if (shop.upiId.isNotBlank()) Text(stringResourceUpi(shop.upiId), style = MaterialTheme.typography.bodyMedium)
                    if (shop.payQrFile.isNotBlank()) Text(appString(R.string.shop_qr_added), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        appString(R.string.shop_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    TextButton(onClick = viewModel::startEditShop) { Text(appString(R.string.action_edit)) }
                }
            }
            SettingsSection(appString(R.string.settings_section_backup)) {
                BackupSection(viewModel)
            }
            SettingsSection(appString(R.string.settings_section_about)) {
                InfoRow(appString(R.string.settings_app_version), BuildConfig.VERSION_NAME)
                HorizontalDivider()
                InfoRow(appString(R.string.settings_storage), appString(R.string.settings_storage_value))
            }
            SettingsSection(appString(R.string.settings_section_build)) {
                BuildPhase.entries.forEachIndexed { i, phase ->
                    if (i > 0) HorizontalDivider()
                    PhaseRow(phase)
                }
            }
        }
    }
}

/** Mirrors docs/PROGRESS.md. Update `done` as each phase ships. */
private enum class BuildPhase(val title: String, val done: Boolean) {
    P1("1 · App foundation & navigation", true),
    P2("2 · Customers", true),
    P3("3 · Credit ledger & payments", true),
    P4("4 · Price list", true),
    P5("5 · Dashboard & reports", true),
    PB("Billing & PDF bills", true),
    P6("6 · Backup & export", false),
    P7("7 · Multi-device sync", false),
    P8("8 · App lock & polish", false),
}

@Composable
private fun LanguageRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { content() }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PhaseRow(phase: BuildPhase) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (phase.done) Icons.Filled.CheckCircle else Icons.Outlined.Info,
            contentDescription = if (phase.done) "Done" else "Pending",
            tint = if (phase.done) AppTheme.ledger.payment else MaterialTheme.colorScheme.outline,
        )
        Text(phase.title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ShopDialog(form: ShopForm, viewModel: SettingsViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::cancelShopEdit,
        title = { Text(appString(R.string.settings_section_shop)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { v -> viewModel.updateShopForm { it.copy(name = v.take(ShopRules.MAX_NAME + 5)) } },
                    label = { Text(appString(R.string.field_shop_name)) },
                    isError = form.errors.name != null,
                    supportingText = {
                        form.errors.name?.let {
                            Text(appString(if (it == ShopNameError.REQUIRED) R.string.error_shop_name_required else R.string.error_name_too_long))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.phone,
                    onValueChange = { v -> viewModel.updateShopForm { it.copy(phone = PhoneNumber.typing(v)) } },
                    label = { Text(appString(R.string.field_phone)) },
                    isError = form.errors.phone != null,
                    supportingText = { if (form.errors.phone != null) Text(appString(R.string.error_phone_invalid)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.address,
                    onValueChange = { v -> viewModel.updateShopForm { it.copy(address = v.take(ShopRules.MAX_LINE)) } },
                    label = { Text(appString(R.string.field_shop_address)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.address2,
                    onValueChange = { v -> viewModel.updateShopForm { it.copy(address2 = v.take(ShopRules.MAX_LINE)) } },
                    label = { Text(appString(R.string.field_shop_address2)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.email,
                    onValueChange = { v -> viewModel.updateShopForm { it.copy(email = v.take(ShopRules.MAX_EMAIL + 5)) } },
                    label = { Text(appString(R.string.field_shop_email)) },
                    isError = form.errors.email != null,
                    supportingText = { if (form.errors.email != null) Text(appString(R.string.error_email_invalid)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Payment details printed in the footer of every bill.
                Text(appString(R.string.shop_payment_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                QrPicker(form, viewModel)
                OutlinedTextField(
                    value = form.upiId,
                    onValueChange = { v -> viewModel.updateShopForm { it.copy(upiId = v.filter { c -> !c.isWhitespace() }.take(60)) } },
                    label = { Text(appString(R.string.field_shop_upi)) },
                    isError = form.errors.upi != null,
                    supportingText = { Text(appString(if (form.errors.upi != null) R.string.error_upi_invalid else R.string.field_shop_upi_help)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.payNote,
                    onValueChange = { v -> viewModel.updateShopForm { it.copy(payNote = v.take(ShopRules.MAX_PAY_NOTE)) } },
                    label = { Text(appString(R.string.field_shop_pay_note)) },
                    supportingText = { Text(appString(R.string.field_shop_pay_note_help)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = viewModel::saveShop) { Text(appString(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = viewModel::cancelShopEdit) { Text(appString(R.string.action_cancel)) } },
    )
}

@Composable
private fun stringResourceUpi(upi: String): String = appString(R.string.shop_upi_line, upi)

/** Choose (or remove) the picture of the shop's UPI QR code. */
@Composable
private fun QrPicker(form: ShopForm, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.onQrPicked(uri)
    }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(form.qrFile) {
        preview = if (form.qrFile.isBlank()) null else withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(ShopFiles.fileIn(context, form.qrFile).path)?.asImageBitmap() }.getOrNull()
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .size(84.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val image = preview
            if (image != null) {
                Image(bitmap = image, contentDescription = appString(R.string.shop_qr_added), modifier = Modifier.fillMaxSize().padding(4.dp))
            } else {
                Text("QR", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(onClick = { picker.launch("image/*") }) {
                Text(appString(if (form.qrFile.isBlank()) R.string.shop_qr_choose else R.string.shop_qr_change))
            }
            if (form.qrFile.isNotBlank()) {
                TextButton(onClick = viewModel::removeQr) { Text(appString(R.string.action_remove)) }
            }
            if (form.qrFailed) {
                Text(appString(R.string.shop_qr_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun BackupSection(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val last by viewModel.lastBackupAt.collectAsStateWithLifecycle()
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }

    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingRestore = uri
    }

    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(appString(R.string.backup_help), style = MaterialTheme.typography.bodyMedium)
        Text(
            if (last == 0L) appString(R.string.backup_never)
            else appString(R.string.backup_last, TimeFormat.dateTime(last, ZoneId.systemDefault())),
            style = MaterialTheme.typography.bodySmall,
            color = if (last == 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (viewModel.backupBusy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        Button(
            onClick = { exportPicker.launch(viewModel.suggestedBackupName()) },
            enabled = !viewModel.backupBusy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(appString(R.string.backup_now)) }
        OutlinedButton(
            onClick = { importPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
            enabled = !viewModel.backupBusy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(appString(R.string.backup_restore)) }
        Text(appString(R.string.backup_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(appString(R.string.restore_confirm_title)) },
            text = { Text(appString(R.string.restore_confirm_body)) },
            confirmButton = {
                TextButton(onClick = { pendingRestore = null; viewModel.restoreFrom(uri) }) {
                    Text(appString(R.string.restore_confirm_go), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(appString(R.string.action_cancel)) } },
        )
    }

    viewModel.backupMessage?.let { message ->
        val text = when (message) {
            is BackupMessage.Exported -> appString(if (message.ok) R.string.backup_done else R.string.backup_failed)
            is BackupMessage.Restored -> when (val r = message.result) {
                is RestoreResult.Success -> appString(R.string.restore_done, r.customers, r.entries, r.bills, r.products)
                RestoreResult.NotABackup -> appString(R.string.restore_not_backup)
                RestoreResult.NewerVersion -> appString(R.string.restore_newer)
                RestoreResult.Failed -> appString(R.string.restore_failed)
            }
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissBackupMessage,
            text = { Text(text) },
            confirmButton = { TextButton(onClick = viewModel::dismissBackupMessage) { Text(appString(R.string.action_close)) } },
        )
    }
}
