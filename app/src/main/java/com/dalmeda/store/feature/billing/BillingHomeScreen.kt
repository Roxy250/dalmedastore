package com.dalmeda.store.feature.billing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Lock
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.R
import com.dalmeda.store.core.time.TimeFormat
import com.dalmeda.store.data.bill.BillSummary
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.EmptyState
import com.dalmeda.store.ui.components.SearchField
import com.dalmeda.store.ui.i18n.appString
import com.dalmeda.store.ui.theme.AmountTextStyle
import java.time.ZoneId

/** Billing tab: make a new bill, and find any bill made before. */
@Composable
fun BillingHomeScreen(
    onNewBill: () -> Unit,
    onOpenBill: (String) -> Unit,
    viewModel: BillingHomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    val locked by viewModel.locked.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var confirmUnlock by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = appString(R.string.billing_title),
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = appString(R.string.cd_more))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(appString(if (locked) R.string.bills_unlock else R.string.bills_lock)) },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                if (locked) confirmUnlock = true else viewModel.setLocked(true)
                            },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewBill,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(appString(R.string.bill_new)) },
            )
        },
    ) { padding ->
        if (confirmUnlock) {
            UnlockBillsDialog(
                onConfirm = { confirmUnlock = false; viewModel.setLocked(false) },
                onDismiss = { confirmUnlock = false },
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val list = bills
            if (list != null && (list.isNotEmpty() || query.isNotBlank())) {
                SearchField(
                    query = query,
                    onQueryChange = viewModel::onQueryChange,
                    placeholder = appString(R.string.bills_search_hint),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(
                    icon = Icons.Filled.ShoppingCart,
                    title = appString(if (query.isBlank()) R.string.bills_empty_title else R.string.bills_none_found),
                    body = if (query.isBlank()) appString(R.string.bills_empty_body) else "",
                )
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(list, key = { it.id }) { bill ->
                        BillRow(bill, zone, onClick = { onOpenBill(bill.id) })
                        HorizontalDivider(Modifier.padding(start = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun UnlockBillsDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appString(R.string.bills_unlock_title)) },
        text = { Text(appString(R.string.bills_unlock_body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(appString(R.string.bills_unlock)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(appString(R.string.action_cancel)) } },
    )
}

@Composable
private fun BillRow(bill: BillSummary, zone: ZoneId, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(bill.customerName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                appString(R.string.bill_no, bill.numberLabel) + " · " + TimeFormat.dateTime(bill.createdAt, zone),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (bill.edited) {
                Text(
                    appString(R.string.bill_edited_tag),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            if (bill.addedToCredit) {
                Text(
                    appString(R.string.bill_added_to_credit),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Text(bill.total.format(), style = AmountTextStyle)
    }
}
