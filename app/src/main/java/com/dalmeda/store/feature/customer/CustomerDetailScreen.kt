package com.dalmeda.store.feature.customer

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.R
import com.dalmeda.store.ui.i18n.ledgerString
import com.dalmeda.store.data.customer.Aadhaar
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.share.Share
import com.dalmeda.store.core.time.TimeFormat
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.data.ledger.EntryRules
import com.dalmeda.store.data.ledger.EntryType
import com.dalmeda.store.data.ledger.Quantity
import com.dalmeda.store.data.ledger.Statement
import com.dalmeda.store.data.ledger.StatementLine
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.CustomerAvatar
import com.dalmeda.store.ui.components.EmptyState
import com.dalmeda.store.ui.components.LedgerRow
import com.dalmeda.store.ui.components.entryDescription
import com.dalmeda.store.ui.theme.AmountTextStyle
import com.dalmeda.store.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Customer profile: balance, Give credit / Receive payment, and the full
 * statement (newest first, running balance, reversed entries marked).
 */
@Composable
fun CustomerDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onNewEntry: (customerId: String, type: EntryType) -> Unit,
    onCorrectEntry: (customerId: String, entryId: String, type: EntryType) -> Unit,
    viewModel: CustomerDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val loaded = state as? CustomerDetailUiState.Loaded
    val customer = loaded?.customer
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var confirmArchive by rememberSaveable { mutableStateOf(false) }
    var selectedEntryId by rememberSaveable { mutableStateOf<String?>(null) }
    var reversingEntryId by rememberSaveable { mutableStateOf<String?>(null) }
    val shareTitle = stringResource(R.string.share_with)

    Scaffold(
        topBar = {
            AppTopBar(
                title = customer?.name.orEmpty(),
                onBack = onBack,
                actions = {
                    if (customer != null) {
                        IconButton(onClick = { onEdit(customer.id) }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        if (!customer.archived) {
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_archive)) },
                                        onClick = {
                                            menuOpen = false
                                            confirmArchive = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (val s = state) {
            CustomerDetailUiState.Loading -> Unit
            CustomerDetailUiState.NotFound -> EmptyState(
                icon = Icons.Filled.Person,
                title = stringResource(R.string.customer_not_found),
                body = stringResource(R.string.customer_not_found_body),
                modifier = Modifier.padding(padding),
            )
            is CustomerDetailUiState.Loaded -> {
                val reminderText = reminderText(s.customer, s.statement.balance, viewModel.zone)
                CustomerLedger(
                    customer = s.customer,
                    statement = s.statement,
                    zone = viewModel.zone,
                    isBuildingPdf = viewModel.isBuildingPdf,
                    onRestore = viewModel::restore,
                    onGiveCredit = { onNewEntry(s.customer.id, EntryType.CREDIT) },
                    onReceivePayment = { onNewEntry(s.customer.id, EntryType.PAYMENT) },
                    onSendReminder = { Share.text(context, reminderText, shareTitle) },
                    onSharePdf = {
                        viewModel.buildPdf { file -> Share.file(context, file, "application/pdf", shareTitle) }
                    },
                    onEntryClick = { selectedEntryId = it },
                    modifier = Modifier.padding(padding),
                )
            }
        }
    }

    // ---- Dialogs ----

    val selectedLine = selectedEntryId?.let { id -> loaded?.statement?.lines?.firstOrNull { it.entry.id == id } }
    if (selectedLine != null && loaded != null) {
        EntryDetailDialog(
            line = selectedLine,
            zone = viewModel.zone,
            onDismiss = { selectedEntryId = null },
            onCorrect = {
                selectedEntryId = null
                onCorrectEntry(loaded.customer.id, selectedLine.entry.id, selectedLine.entry.type)
            },
            onReverse = {
                selectedEntryId = null
                reversingEntryId = selectedLine.entry.id
            },
        )
    }

    reversingEntryId?.let { id ->
        ReverseDialog(
            onConfirm = { reason ->
                reversingEntryId = null
                viewModel.reverse(id, reason)
            },
            onDismiss = { reversingEntryId = null },
        )
    }

    if (confirmArchive && customer != null) {
        val balance = loaded?.statement?.balance ?: Money.ZERO
        AlertDialog(
            onDismissRequest = { confirmArchive = false },
            title = { Text(stringResource(R.string.archive_title, customer.name)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!balance.isZero) {
                        Text(
                            stringResource(R.string.archive_balance_warning, balance.abs().format()),
                            color = AppTheme.ledger.credit,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(stringResource(R.string.archive_body))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmArchive = false
                    viewModel.archive()
                }) { Text(stringResource(R.string.archive_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmArchive = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (viewModel.actionError) {
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            text = { Text(stringResource(R.string.error_action_failed)) },
            confirmButton = { TextButton(onClick = viewModel::dismissError) { Text("OK") } },
        )
    }
}

@Composable
private fun reminderText(customer: Customer, balance: Money, zone: ZoneId): String {
    val today = TimeFormat.date(System.currentTimeMillis(), zone)
    val shop = stringResource(R.string.app_name)
    return when {
        balance.isPositive -> stringResource(R.string.reminder_due, customer.name, shop, balance.format(), today)
        balance.isNegative -> stringResource(R.string.reminder_advance, customer.name, shop, balance.abs().format(), today)
        else -> stringResource(R.string.reminder_settled, customer.name, shop, today)
    }
}

@Composable
private fun CustomerLedger(
    customer: Customer,
    statement: Statement,
    zone: ZoneId,
    isBuildingPdf: Boolean,
    onRestore: () -> Unit,
    onGiveCredit: () -> Unit,
    onReceivePayment: () -> Unit,
    onSendReminder: () -> Unit,
    onSharePdf: () -> Unit,
    onEntryClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dialerUnavailable = stringResource(R.string.dialer_unavailable)
    val ledger = AppTheme.ledger

    // Group lines by day (statement is already newest first).
    val groups: List<Pair<LocalDate, List<StatementLine>>> = remember(statement, zone) {
        statement.lines.groupBy { Instant.ofEpochMilli(it.entry.occurredAt).atZone(zone).toLocalDate() }.toList()
    }

    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        if (customer.archived) {
            item(key = "archived") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.archived_banner), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = onRestore) { Text(stringResource(R.string.action_restore)) }
                    }
                }
            }
        }

        // Header: avatar, contact
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CustomerAvatar(initials = customer.initials, photoFile = customer.photoFile, size = 64.dp, colorKey = customer.id)
                Column(Modifier.weight(1f)) {
                    Text(customer.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        customer.phoneDisplay ?: stringResource(R.string.customer_no_phone),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.customer_since, TimeFormat.date(customer.createdAt, zone)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val phone = customer.phone
                if (phone != null) {
                    IconButton(onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(context, dialerUnavailable, Toast.LENGTH_SHORT).show()
                        }
                    }) { Icon(Icons.Filled.Call, contentDescription = stringResource(R.string.action_call)) }
                }
            }
            customer.aadhaar?.let { aadhaar ->
                var revealed by remember { mutableStateOf(false) }
                Row(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .clickable { revealed = !revealed },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.aadhaar_label, if (revealed) Aadhaar.format(aadhaar) else Aadhaar.masked(aadhaar)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(if (revealed) R.string.aadhaar_hide else R.string.aadhaar_show),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (customer.address != null || customer.notes != null) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    customer.address?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    customer.notes?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }

        // Balance card + actions
        item(key = "balance") {
            val balance = statement.balance
            val (label, color) = when {
                balance.isPositive -> stringResource(R.string.label_outstanding) to ledger.credit
                balance.isNegative -> stringResource(R.string.label_advance) to ledger.payment
                else -> stringResource(R.string.label_settled) to MaterialTheme.colorScheme.onSurface
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        balance.abs().format(),
                        style = AmountTextStyle.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold),
                        color = color,
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text(
                            stringResource(R.string.total_credit, statement.totalCredit.format()),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(stringResource(R.string.total_paid, statement.totalPaid.format()), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onGiveCredit,
                            modifier = Modifier.weight(1f).height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ledger.credit, contentColor = Color.White),
                        ) { Text(ledgerString(R.string.entry_give_credit)) }
                        Button(
                            onClick = onReceivePayment,
                            modifier = Modifier.weight(1f).height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ledger.payment, contentColor = Color.White),
                        ) { Text(ledgerString(R.string.entry_receive_payment)) }
                    }
                    if (statement.lines.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(onClick = onSendReminder, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.action_send_reminder))
                            }
                            OutlinedButton(onClick = onSharePdf, enabled = !isBuildingPdf, modifier = Modifier.weight(1f)) {
                                if (isBuildingPdf) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                else Text(stringResource(R.string.action_statement_pdf))
                            }
                        }
                    }
                }
            }
        }

        item(key = "history_title") {
            Text(
                stringResource(R.string.history_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (statement.lines.isEmpty()) {
                Text(
                    stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        groups.forEach { (day, lines) ->
            item(key = "day_$day") {
                Text(
                    TimeFormat.date(day.atStartOfDay(zone).toInstant().toEpochMilli(), zone),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                )
            }
            items(lines, key = { it.entry.id }) { line ->
                val e = line.entry
                LedgerRow(
                    type = e.type,
                    amount = e.amount,
                    title = entryDescription(e.type, e.note, e.items.map { it.name }),
                    subtitle = TimeFormat.time(e.occurredAt, zone) +
                        (if (e.replacesEntryId != null) " · " + stringResource(R.string.entry_corrected_tag) else ""),
                    reversed = line.isReversed,
                    balanceAfter = line.balanceAfter,
                    onClick = { onEntryClick(e.id) },
                )
                HorizontalDivider(Modifier.padding(start = 64.dp))
            }
        }
    }
}

@Composable
private fun EntryDetailDialog(
    line: StatementLine,
    zone: ZoneId,
    onDismiss: () -> Unit,
    onCorrect: () -> Unit,
    onReverse: () -> Unit,
) {
    val e = line.entry
    val ledger = AppTheme.ledger
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(ledgerString(if (e.type == EntryType.CREDIT) R.string.label_credit else R.string.label_payment))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    (if (e.type == EntryType.CREDIT) "+" else "−") + e.amount.format(),
                    style = AmountTextStyle.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                    color = if (e.type == EntryType.CREDIT) ledger.credit else ledger.payment,
                )
                Text(stringResource(R.string.entry_date_label, TimeFormat.dateTime(e.occurredAt, zone)), style = MaterialTheme.typography.bodyMedium)
                if (e.createdAt - e.occurredAt > 60 * 60 * 1000L) {
                    Text(
                        stringResource(R.string.entry_recorded_label, TimeFormat.dateTime(e.createdAt, zone)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (e.items.isNotEmpty()) {
                    HorizontalDivider()
                    e.items.forEach { item ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                "${item.name}  ${Quantity.format(item.quantityMilli)}${item.unit?.let { " $it" } ?: ""} × ${item.unitPrice.format()}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(item.lineTotal.format(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider()
                }
                e.note?.let { Text(stringResource(R.string.entry_note_label, it), style = MaterialTheme.typography.bodyMedium) }
                if (e.replacesEntryId != null && e.reason != null) {
                    Text(stringResource(R.string.entry_correction_reason, e.reason), style = MaterialTheme.typography.bodyMedium)
                }
                line.reversal?.let { r ->
                    Text(
                        stringResource(R.string.entry_reversed_info, TimeFormat.dateTime(r.occurredAt, zone), r.reason.orEmpty()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ledger.credit,
                    )
                }
                if (!line.isReversed) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        OutlinedButton(onClick = onCorrect) { Text(stringResource(R.string.action_correct)) }
                        OutlinedButton(onClick = onReverse) { Text(stringResource(R.string.action_reverse)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

@Composable
private fun ReverseDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var reason by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reverse_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.reverse_body))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200); showError = false },
                    label = { Text(stringResource(R.string.field_reason)) },
                    isError = showError,
                    supportingText = { if (showError) Text(stringResource(R.string.error_reason_required)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (EntryRules.isReasonValid(reason)) onConfirm(reason.trim()) else showError = true
            }) { Text(stringResource(R.string.action_reverse)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
