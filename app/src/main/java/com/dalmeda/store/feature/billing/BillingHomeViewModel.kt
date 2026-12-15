package com.dalmeda.store.feature.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dalmeda.store.core.settings.AppSettings
import com.dalmeda.store.data.bill.BillRepository
import com.dalmeda.store.data.bill.BillSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class BillingHomeViewModel(bills: BillRepository, private val settings: AppSettings) : ViewModel() {

    /** While locked, bills cannot be edited or deleted. */
    val locked: StateFlow<Boolean> = settings.billsLocked

    fun setLocked(value: Boolean) = settings.setBillsLocked(value)


    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** null until the first load, so the screen doesn't flash "no bills yet". */
    val bills: StateFlow<List<BillSummary>?> = _query
        .flatMapLatest { bills.observeBills(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onQueryChange(value: String) {
        _query.value = value.take(60)
    }
}
