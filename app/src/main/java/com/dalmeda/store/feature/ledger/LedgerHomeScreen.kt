package com.dalmeda.store.feature.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.R
import com.dalmeda.store.data.customer.CustomerSummary
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.ui.components.AmountKind
import com.dalmeda.store.ui.components.AmountText
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.BalanceLabel
import com.dalmeda.store.ui.components.CustomerAvatar
import com.dalmeda.store.ui.components.EmptyState
import com.dalmeda.store.ui.components.ListAvatarSize
import com.dalmeda.store.ui.components.SearchField
import com.dalmeda.store.ui.theme.AmountTextStyle
import com.dalmeda.store.ui.theme.AppTheme

/** Home tab: today's totals, total outstanding, and the customer list with balances. */
@Composable
fun LedgerHomeScreen(
    onNewEntry: () -> Unit,
    onAddCustomer: () -> Unit,
    onOpenCustomer: (String) -> Unit,
    onOpenReports: () -> Unit,
    viewModel: CustomerListViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    val hasCustomers = state.activeCount > 0 || state.archivedCount > 0

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.app_name),
                actions = {
                    IconButton(onClick = onOpenReports) {
                        Icon(Icons.Filled.DateRange, contentDescription = stringResource(R.string.reports_title))
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.customer_add)) },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onAddCustomer()
                                },
                            )
                            if (state.archivedCount > 0) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.customer_show_archived)) },
                                    trailingIcon = { Checkbox(checked = state.showArchived, onCheckedChange = null) },
                                    onClick = {
                                        viewModel.toggleShowArchived()
                                        menuOpen = false
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (!state.isLoading && hasCustomers) {
                ExtendedFloatingActionButton(
                    onClick = onNewEntry,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.entry_new)) },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading -> Unit
                !hasCustomers -> EmptyState(
                    icon = Icons.Filled.Person,
                    title = stringResource(R.string.ledger_empty_title),
                    body = stringResource(R.string.ledger_empty_body),
                    modifier = Modifier.weight(1f),
                    action = { Button(onClick = onAddCustomer) { Text(stringResource(R.string.customer_add)) } },
                )
                else -> {
                    SearchField(
                        query = query,
                        onQueryChange = viewModel::onQueryChange,
                        placeholder = stringResource(R.string.search_customers_hint),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp), // keep the last row clear of the FAB
                    ) {
                        if (query.isEmpty()) {
                            item(key = "dashboard") { DashboardCard(state.dashboard, onOpenReports) }
                        }
                        item(key = "filters") {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilterChip(
                                    selected = !state.onlyOwing,
                                    onClick = { viewModel.setOnlyOwing(false) },
                                    label = { Text(stringResource(R.string.filter_all)) },
                                )
                                FilterChip(
                                    selected = state.onlyOwing,
                                    onClick = { viewModel.setOnlyOwing(true) },
                                    label = { Text(stringResource(R.string.filter_owing)) },
                                )
                                Text(
                                    text = if (state.customers.size == 1) stringResource(R.string.customer_count_one)
                                    else stringResource(R.string.customer_count_many, state.customers.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                            }
                        }
                        if (state.customers.isEmpty()) {
                            item(key = "none") {
                                EmptyState(
                                    icon = Icons.Filled.Search,
                                    title = stringResource(R.string.customer_no_results_title),
                                    body = if (query.isNotBlank()) stringResource(R.string.customer_no_results_body, query.trim())
                                    else stringResource(R.string.filter_owing_none),
                                )
                            }
                        }
                        items(state.customers, key = { it.customer.id }) { summary ->
                            CustomerRow(summary, onClick = { onOpenCustomer(summary.customer.id) })
                            HorizontalDivider(modifier = Modifier.padding(start = 76.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardCard(dashboard: DashboardSummary, onClick: () -> Unit) {
    val ledger = AppTheme.ledger
    val out = dashboard.outstanding
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.dash_total_outstanding),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                out.totalOutstanding.format(),
                style = AmountTextStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
                color = if (out.totalOutstanding.isPositive) ledger.credit else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                (if (out.customersOwing == 1) stringResource(R.string.dash_customers_owe_one)
                else stringResource(R.string.dash_customers_owe_many, out.customersOwing)) +
                    (if (out.customersInAdvance > 0) " · " + stringResource(R.string.dash_advance, out.totalAdvance.format()) else ""),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(Modifier.fillMaxWidth()) {
                TodayFigure(
                    label = stringResource(R.string.dash_credit_today),
                    count = dashboard.today.creditCount,
                    modifier = Modifier.weight(1f),
                ) { AmountText(dashboard.today.creditTotal, AmountKind.CREDIT) }
                TodayFigure(
                    label = stringResource(R.string.dash_received_today),
                    count = dashboard.today.paymentCount,
                    modifier = Modifier.weight(1f),
                ) { AmountText(dashboard.today.paymentTotal, AmountKind.PAYMENT) }
            }
        }
    }
}

@Composable
private fun TodayFigure(label: String, count: Int, modifier: Modifier, amount: @Composable () -> Unit) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        amount()
        Text(
            if (count == 1) stringResource(R.string.entries_one) else stringResource(R.string.entries_many, count),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CustomerRow(summary: CustomerSummary, onClick: () -> Unit) {
    val customer = summary.customer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CustomerAvatar(initials = customer.initials, photoFile = customer.photoFile, size = ListAvatarSize, colorKey = customer.id)
        Column(Modifier.weight(1f)) {
            Text(customer.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                customer.phoneDisplay ?: stringResource(R.string.customer_no_phone),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!summary.balance.isZero || summary.lastEntryAt != null) BalanceLabel(summary.balance)
            if (customer.archived) {
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        stringResource(R.string.customer_archived_tag),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}
