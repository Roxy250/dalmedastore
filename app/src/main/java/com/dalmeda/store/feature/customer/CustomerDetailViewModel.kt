package com.dalmeda.store.feature.customer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.data.customer.CustomerRepository
import com.dalmeda.store.ui.navigation.CustomerDetailRoute
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CustomerDetailUiState {
    data object Loading : CustomerDetailUiState
    data object NotFound : CustomerDetailUiState
    data class Loaded(val customer: Customer) : CustomerDetailUiState
}

class CustomerDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: CustomerRepository,
) : ViewModel() {

    val customerId: String = savedStateHandle.toRoute<CustomerDetailRoute>().customerId

    val uiState: StateFlow<CustomerDetailUiState> = repository.observeCustomer(customerId)
        .map { if (it == null) CustomerDetailUiState.NotFound else CustomerDetailUiState.Loaded(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerDetailUiState.Loading)

    fun archive() {
        viewModelScope.launch { repository.setArchived(customerId, true) }
    }

    fun restore() {
        viewModelScope.launch { repository.setArchived(customerId, false) }
    }
}
