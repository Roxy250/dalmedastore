package com.dalmeda.store.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.core.time.todayFlow
import com.dalmeda.store.data.customer.CustomerRepository
import com.dalmeda.store.data.customer.CustomerSummary
import com.dalmeda.store.data.ledger.LedgerRepository
import com.dalmeda.store.data.ledger.OutstandingSummary
import com.dalmeda.store.data.ledger.PeriodSummary
import com.dalmeda.store.data.ledger.ReportMath
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class DashboardSummary(
    val outstanding: OutstandingSummary = OutstandingSummary.EMPTY,
    val today: PeriodSummary = PeriodSummary.EMPTY,
)

data class CustomerListUiState(
    val customers: List<CustomerSummary> = emptyList(),
    val activeCount: Int = 0,
    val archivedCount: Int = 0,
    val showArchived: Boolean = false,
    val onlyOwing: Boolean = false,
    val dashboard: DashboardSummary = DashboardSummary(),
    val isLoading: Boolean = true,
)

/** Home tab: dashboard totals + customer list with balances. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerListViewModel(
    private val customers: CustomerRepository,
    ledger: LedgerRepository,
    time: TimeProvider,
) : ViewModel() {

    // Kept separate from uiState so typing in the search box never lags behind the database.
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val showArchived = MutableStateFlow(false)
    private val onlyOwing = MutableStateFlow(false)

    private val filters = combine(_query, showArchived, onlyOwing) { q, a, o -> Triple(q, a, o) }

    private val results = filters.flatMapLatest { (q, archived, owing) -> customers.observeCustomers(q, archived, owing) }

    private val dashboard = combine(
        ledger.observeOutstanding(),
        time.todayFlow().flatMapLatest { day -> ledger.observeEntriesBetween(ReportMath.dayRange(day, time.zone())) },
    ) { outstanding, todayEntries -> DashboardSummary(outstanding, ReportMath.summarize(todayEntries)) }

    val uiState: StateFlow<CustomerListUiState> = combine(
        results,
        customers.observeActiveCount(),
        customers.observeArchivedCount(),
        filters,
        dashboard,
    ) { list, active, archived, f, dash ->
        CustomerListUiState(
            customers = list,
            activeCount = active,
            archivedCount = archived,
            showArchived = f.second,
            onlyOwing = f.third,
            dashboard = dash,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerListUiState())

    fun onQueryChange(value: String) {
        _query.value = value.take(60)
    }

    fun toggleShowArchived() = showArchived.update { !it }

    fun setOnlyOwing(value: Boolean) {
        onlyOwing.value = value
    }
}
