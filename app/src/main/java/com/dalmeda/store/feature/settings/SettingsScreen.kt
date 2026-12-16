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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import com.dalmeda.store.core.settings.ThemeMode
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
            ShopProfileCard(shop, onEdit = viewModel::startEditShop)
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val billFormat by viewModel.billFormat.collectAsStateWithLifecycle()
            SettingsSection(appString(R.string.settings_section_appearance)) {
                ToggleRow(
                    title = appString(R.string.settings_theme),
                    options = listOf(
                        appString(R.string.theme_light) to (themeMode == ThemeMode.LIGHT),
                        appString(R.string.theme_dark) to (themeMode == ThemeMode.DARK),
                        appString(R.string.theme_amoled) to (themeMode == ThemeMode.AMOLED),
                    ),
                    onSelect = { viewModel.setThemeMode(ThemeMode.entries[it]) },
                )
                HorizontalDivider()
                ToggleRow(
                    title = appString(R.string.settings_section_language),
                    options = listOf("English" to (language == AppLanguage.ENGLISH), "ಕನ್ನಡ" to (language == AppLanguage.KANNADA)),
                    onSelect = { viewModel.setLanguage(if (it == 0) AppLanguage.ENGLISH else AppLanguage.KANNADA) },
                    help = appString(R.string.settings_language_help),
                )
                HorizontalDivider()
                ToggleRow(
                    title = appString(R.string.settings_section_bill_format),
                    options = listOf(
                        appString(R.string.bill_format_pdf_short) to (billFormat == BillFormat.PDF),
                        appString(R.string.bill_format_receipt_short) to (billFormat == BillFormat.RECEIPT),
                    ),
                    onSelect = { viewModel.setBillFormat(if (it == 0) BillFormat.PDF else BillFormat.RECEIPT) },
                    help = appString(R.string.bill_format_help),
                )
            }
            SettingsSection(appString(R.string.settings_section_backup)) {
                BackupSection(viewModel)
            }
            Text(
                "D Almeda Store · " + appString(R.string.settings_app_version) + " " + BuildConfig.VERSION_NAME,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** The shop shown like a profile: a round initial, the name large, the details under it. */
@Composable
private fun ShopProfileCard(shop: com.dalmeda.store.data.bill.ShopDetails, onEdit: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = AppTheme.cardBorder,
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    shop.name.trim().firstOrNull()?.uppercase() ?: "D",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(shop.name, style = MaterialTheme.typography.titleLarge)
                if (shop.address.isNotBlank()) Text(shop.address, style = MaterialTheme.typography.bodyMedium)
                if (shop.address2.isNotBlank()) Text(shop.address2, style = MaterialTheme.typography.bodyMedium)
                if (shop.phone.isNotBlank()) Text(appString(R.string.shop_mobile_line, shop.phoneDisplay), style = MaterialTheme.typography.bodyMedium)
                if (shop.email.isNotBlank()) Text(shop.email, style = MaterialTheme.typography.bodyMedium)
                if (shop.upiId.isNotBlank()) Text(appString(R.string.shop_upi_line, shop.upiId), style = MaterialTheme.typography.bodyMedium)
                if (shop.payQrFile.isNotBlank()) Text(appString(R.string.shop_qr_added), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onEdit, contentPadding = PaddingValues(0.dp)) { Text(appString(R.string.action_edit)) }
            }
        }
    }
}

/** A title with a segmented toggle under it. [options] are (label, isSelected). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToggleRow(
    title: String,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
    help: String? = null,
) {
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (label, selected) ->
                SegmentedButton(
                    selected = selected,
                    onClick = { onSelect(i) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(label, maxLines = 1) }
            }
        }
        if (help != null) {
            Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
            border = AppTheme.cardBorder,
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { content() }
        }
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
