package com.dalmeda.store.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.data.customer.CustomerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class CustomerListUiState(
    val customers: List<Customer> = emptyList(),
    val activeCount: Int = 0,
    val archivedCount: Int = 0,
    val showArchived: Boolean = false,
    val isLoading: Boolean = true,
)

class CustomerListViewModel(private val repository: CustomerRepository) : ViewModel() {

    // Kept separate from uiState so typing in the search box never lags behind the database.
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val showArchived = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val results = combine(_query, showArchived) { q, archived -> q to archived }
        .flatMapLatest { (q, archived) -> repository.observeCustomers(q, archived) }

    val uiState: StateFlow<CustomerListUiState> = combine(
        results,
        repository.observeActiveCount(),
        repository.observeArchivedCount(),
        showArchived,
    ) { customers, active, archived, show ->
        CustomerListUiState(customers, active, archived, show, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerListUiState())

    fun onQueryChange(value: String) {
        _query.value = value.take(60)
    }

    fun toggleShowArchived() {
        showArchived.update { !it }
    }
}
