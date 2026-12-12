package com.dalmeda.store.feature.customer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.data.customer.CustomerRepository
import com.dalmeda.store.data.ledger.LedgerRepository
import com.dalmeda.store.data.ledger.Statement
import com.dalmeda.store.ui.navigation.CustomerDetailRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.ZoneId

sealed interface CustomerDetailUiState {
    data object Loading : CustomerDetailUiState
    data object NotFound : CustomerDetailUiState
    data class Loaded(val customer: Customer, val statement: Statement) : CustomerDetailUiState
}

class CustomerDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val customers: CustomerRepository,
    private val ledger: LedgerRepository,
    private val pdfWriter: StatementPdfWriter,
    private val time: TimeProvider,
) : ViewModel() {

    val customerId: String = savedStateHandle.toRoute<CustomerDetailRoute>().customerId

    val zone: ZoneId get() = time.zone()

    val uiState: StateFlow<CustomerDetailUiState> = combine(
        customers.observeCustomer(customerId),
        ledger.observeStatement(customerId),
    ) { customer, statement ->
        if (customer == null) CustomerDetailUiState.NotFound else CustomerDetailUiState.Loaded(customer, statement)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerDetailUiState.Loading)

    /** Shown as a dialog when a reverse or PDF action fails. */
    var actionError by mutableStateOf(false)
        private set

    var isBuildingPdf by mutableStateOf(false)
        private set

    fun archive() {
        viewModelScope.launch { customers.setArchived(customerId, true) }
    }

    fun restore() {
        viewModelScope.launch { customers.setArchived(customerId, false) }
    }

    fun reverse(entryId: String, reason: String) {
        viewModelScope.launch {
            try {
                ledger.reverse(entryId, reason)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionError = true
            }
        }
    }

    /** Builds the PDF statement and hands the file to [onReady] (on the main thread). */
    fun buildPdf(onReady: (File) -> Unit) {
        val loaded = uiState.value as? CustomerDetailUiState.Loaded ?: return
        if (isBuildingPdf) return
        isBuildingPdf = true
        viewModelScope.launch {
            try {
                val file = pdfWriter.write(loaded.customer, ledger.getStatement(customerId), time.zone(), time.nowMillis())
                onReady(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionError = true
            } finally {
                isBuildingPdf = false
            }
        }
    }

    fun dismissError() {
        actionError = false
    }
}
