package com.dalmeda.store.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dalmeda.store.DAlmedaApp
import com.dalmeda.store.feature.customer.AddEditCustomerViewModel
import com.dalmeda.store.feature.customer.CustomerDetailViewModel
import com.dalmeda.store.feature.ledger.CustomerListViewModel

/** One factory for every ViewModel: `viewModel(factory = AppViewModelProvider.Factory)`. */
object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            CustomerListViewModel(container().customerRepository)
        }
        initializer {
            AddEditCustomerViewModel(createSavedStateHandle(), container().customerRepository, container().photoStore)
        }
        initializer {
            CustomerDetailViewModel(createSavedStateHandle(), container().customerRepository)
        }
    }
}

private fun CreationExtras.container(): AppContainer =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as DAlmedaApp).container
