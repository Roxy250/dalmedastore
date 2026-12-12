package com.dalmeda.store.feature.reports

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.core.share.Share
import com.dalmeda.store.core.time.TimeFormat
import com.dalmeda.store.data.ledger.PeriodSummary
import com.dalmeda.store.data.ledger.ReportPeriod
import com.dalmeda.store.data.ledger.TimeRange
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.ui.components.AmountKind
import com.dalmeda.store.ui.components.AmountText
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.BalanceLabel
import com.dalmeda.store.ui.components.LedgerRow
import com.dalmeda.store.ui.components.SearchField
import com.dalmeda.store.ui.theme.AmountTextStyle
import com.dalmeda.store.ui.theme.AppTheme
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DayFmt = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.forLanguageTag("en-IN"))
private val FullFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("en-IN"))

/** Daily closing summary, period totals, top balances and a filterable transaction list. */
@Composable
fun ReportsScreen(
    onBack: () -> Unit,
    onOpenCustomer: (String) -> Unit,
    viewModel: ReportsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val search by viewModel.searchQuery.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val zone = viewModel.zone
    val shareTitle = stringResource(R.string.share_with)
    val shareText = summaryText(state.range, state.summary, state.outstanding.totalOutstanding)

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.reports_title),
                onBack = onBack,
                actions = {
                    IconButton(onClick = { Share.text(context, shareText, shareTitle) }) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.reports_share))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item(key = "periods") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReportPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = state.period == p,
                            onClick = { viewModel.setPeriod(p) },
                            label = { Text(stringResource(periodLabel(p))) },
                        )
                    }
                }
            }
            item(key = "range") {
                state.range?.let {
                    Text(
                        rangeText(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
            item(key = "summary") { SummaryCard(state.summary) }
            item(key = "outstanding") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.dash_total_outstanding), style = MaterialTheme.typography.labelLarge)
                        Text(
                            state.outstanding.totalOutstanding.format(),
                            style = AmountTextStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                            color = AppTheme.ledger.credit,
                        )
                        val out = state.outstanding
                        Text(
                            (if (out.customersOwing == 1) stringResource(R.string.dash_customers_owe_one)
                            else stringResource(R.string.dash_customers_owe_many, out.customersOwing)) +
                                (if (out.customersInAdvance > 0) " · " + stringResource(R.string.dash_advance, out.totalAdvance.format()) else ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state.days.isNotEmpty()) {
                item(key = "days_header") { SectionHeader(stringResource(R.string.reports_by_day)) }
                items(state.days, key = { "day_" + it.date }) { day ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(day.date.format(DayFmt), modifier = Modifier.weight(1f))
                        AmountText(day.summary.creditTotal, AmountKind.CREDIT, modifier = Modifier.padding(end = 16.dp))
                        AmountText(day.summary.paymentTotal, AmountKind.PAYMENT)
                    }
                }
            }

            if (state.topBalances.isNotEmpty()) {
                item(key = "top_header") { SectionHeader(stringResource(R.string.reports_top_balances)) }
                items(state.topBalances, key = { "top_" + it.customer.id }) { s ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenCustomer(s.customer.id) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(s.customer.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BalanceLabel(s.balance)
                    }
                }
            }

            item(key = "tx_header") { SectionHeader(stringResource(R.string.reports_transactions)) }
            item(key = "tx_filters") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SearchField(
                        query = search,
                        onQueryChange = viewModel::onSearchChange,
                        placeholder = stringResource(R.string.reports_search_hint),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        FilterChip(state.typeFilter == TypeFilter.ALL, { viewModel.setTypeFilter(TypeFilter.ALL) }, { Text(stringResource(R.string.filter_all)) })
                        FilterChip(state.typeFilter == TypeFilter.CREDIT, { viewModel.setTypeFilter(TypeFilter.CREDIT) }, { Text(ledgerString(R.string.entry_type_credit)) })
                        FilterChip(state.typeFilter == TypeFilter.PAYMENT, { viewModel.setTypeFilter(TypeFilter.PAYMENT) }, { Text(ledgerString(R.string.entry_type_payment)) })
                    }
                }
            }
            if (state.entries.isEmpty() && !state.isLoading) {
                item(key = "tx_empty") {
                    Text(
                        stringResource(R.string.reports_no_transactions),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(state.entries, key = { "tx_" + it.id }) { e ->
                LedgerRow(
                    type = e.type,
                    amount = e.amount,
                    title = e.customerName,
                    subtitle = listOfNotNull(
                        if (state.range?.isSingleDay == true) TimeFormat.time(e.occurredAt, zone) else TimeFormat.dateTime(e.occurredAt, zone),
                        e.note,
                        if (e.itemCount > 0) stringResource(R.string.entry_items_count, e.itemCount) else null,
                    ).joinToString(" · "),
                    reversed = e.reversed,
                    onClick = { onOpenCustomer(e.customerId) },
                )
                HorizontalDivider(Modifier.padding(start = 16.dp))
            }
        }
    }
}

@Composable
private fun SummaryCard(summary: PeriodSummary) {
    val ledger = AppTheme.ledger
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Figure(stringResource(R.string.reports_credit_given), summary.creditTotal, summary.creditCount, ledger.credit, Modifier.weight(1f))
                Figure(stringResource(R.string.reports_payments_received), summary.paymentTotal, summary.paymentCount, ledger.payment, Modifier.weight(1f))
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reports_net), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(
                    (if (summary.net.isNegative) "−" else if (summary.net.isPositive) "+" else "") + summary.net.abs().format(),
                    style = AmountTextStyle,
                )
            }
            Text(
                stringResource(R.string.reports_net_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Figure(label: String, amount: Money, count: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(amount.format(), style = AmountTextStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold), color = color)
        Text(
            if (count == 1) stringResource(R.string.entries_one) else stringResource(R.string.entries_many, count),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

private fun periodLabel(p: ReportPeriod): Int = when (p) {
    ReportPeriod.TODAY -> R.string.period_today
    ReportPeriod.YESTERDAY -> R.string.period_yesterday
    ReportPeriod.THIS_WEEK -> R.string.period_this_week
    ReportPeriod.THIS_MONTH -> R.string.period_this_month
    ReportPeriod.LAST_MONTH -> R.string.period_last_month
}

private fun rangeText(range: TimeRange): String =
    if (range.isSingleDay) range.firstDay.format(FullFmt)
    else range.firstDay.format(FullFmt) + " – " + range.lastDay.format(FullFmt)

@Composable
private fun summaryText(range: TimeRange?, summary: PeriodSummary, outstanding: Money): String {
    val period = range?.let(::rangeText) ?: ""
    return stringResource(
        R.string.reports_share_text,
        stringResource(R.string.app_name),
        period,
        summary.creditTotal.format(), summary.creditCount,
        summary.paymentTotal.format(), summary.paymentCount,
        outstanding.format(),
    )
}
