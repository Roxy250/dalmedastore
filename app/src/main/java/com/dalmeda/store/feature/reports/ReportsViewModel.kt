package com.dalmeda.store.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.core.time.todayFlow
import com.dalmeda.store.data.customer.CustomerSummary
import com.dalmeda.store.data.ledger.DaySummary
import com.dalmeda.store.data.ledger.EntryType
import com.dalmeda.store.data.ledger.LedgerRepository
import com.dalmeda.store.data.ledger.OutstandingSummary
import com.dalmeda.store.data.ledger.PeriodSummary
import com.dalmeda.store.data.ledger.ReportEntry
import com.dalmeda.store.data.ledger.ReportMath
import com.dalmeda.store.data.ledger.ReportPeriod
import com.dalmeda.store.data.ledger.TimeRange
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId

/** Which transactions to list under the totals. */
enum class TypeFilter { ALL, CREDIT, PAYMENT }

data class ReportsUiState(
    val period: ReportPeriod = ReportPeriod.TODAY,
    val range: TimeRange? = null,
    val summary: PeriodSummary = PeriodSummary.EMPTY,
    val days: List<DaySummary> = emptyList(),
    val entries: List<ReportEntry> = emptyList(),
    val outstanding: OutstandingSummary = OutstandingSummary.EMPTY,
    val topBalances: List<CustomerSummary> = emptyList(),
    val typeFilter: TypeFilter = TypeFilter.ALL,
    val search: String = "",
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModel(
    ledger: LedgerRepository,
    private val time: TimeProvider,
) : ViewModel() {

    val zone: ZoneId get() = time.zone()

    private val period = MutableStateFlow(ReportPeriod.TODAY)
    private val typeFilter = MutableStateFlow(TypeFilter.ALL)
    private val search = MutableStateFlow("")
    /** Read directly by the text field so typing never lags. */
    val searchQuery: StateFlow<String> = search

    private val rangeFlow = combine(period, time.todayFlow()) { p, today -> p to ReportMath.range(p, today, time.zone()) }

    private val periodData = rangeFlow.flatMapLatest { (p, range) ->
        ledger.observeEntriesBetween(range).map { entries -> Triple(p, range, entries) }
    }

    private val filters = combine(typeFilter, search) { t, s -> t to s }

    val state: StateFlow<ReportsUiState> = combine(
        periodData,
        ledger.observeOutstanding(),
        ledger.observeTopBalances(TOP_LIMIT),
        filters,
    ) { (p, range, entries), outstanding, top, (type, query) ->
        val q = query.trim().lowercase()
        val visible = entries.filter { e ->
            (type == TypeFilter.ALL || (type == TypeFilter.CREDIT && e.type == EntryType.CREDIT) ||
                (type == TypeFilter.PAYMENT && e.type == EntryType.PAYMENT)) &&
                (q.isEmpty() || e.customerName.lowercase().contains(q) || e.note?.lowercase()?.contains(q) == true)
        }
        ReportsUiState(
            period = p,
            range = range,
            summary = ReportMath.summarize(entries),
            days = if (range.isSingleDay) emptyList() else ReportMath.byDay(entries, time.zone()),
            entries = visible,
            outstanding = outstanding,
            topBalances = top,
            typeFilter = type,
            search = query,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState())

    fun setPeriod(value: ReportPeriod) {
        period.value = value
    }

    fun setTypeFilter(value: TypeFilter) {
        typeFilter.value = value
    }

    fun onSearchChange(value: String) {
        search.value = value.take(60)
    }

    private companion object {
        const val TOP_LIMIT = 10
    }
}
