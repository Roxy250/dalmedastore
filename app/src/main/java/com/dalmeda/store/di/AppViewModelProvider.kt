package com.dalmeda.store.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dalmeda.store.DAlmedaApp
import com.dalmeda.store.feature.billing.BillViewViewModel
import com.dalmeda.store.feature.billing.BillingHomeViewModel
import com.dalmeda.store.feature.billing.NewBillViewModel
import com.dalmeda.store.feature.customer.AddEditCustomerViewModel
import com.dalmeda.store.feature.customer.CustomerDetailViewModel
import com.dalmeda.store.feature.entry.EntryViewModel
import com.dalmeda.store.feature.ledger.CustomerListViewModel
import com.dalmeda.store.feature.pricelist.PriceListViewModel
import com.dalmeda.store.feature.reports.ReportsViewModel
import com.dalmeda.store.feature.settings.SettingsViewModel

/** One factory for every ViewModel: `viewModel(factory = AppViewModelProvider.Factory)`. */
object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val c = container()
            CustomerListViewModel(c.customerRepository, c.ledgerRepository, c.timeProvider)
        }
        initializer {
            val c = container()
            AddEditCustomerViewModel(createSavedStateHandle(), c.customerRepository, c.photoStore)
        }
        initializer {
            val c = container()
            CustomerDetailViewModel(createSavedStateHandle(), c.customerRepository, c.ledgerRepository, c.statementPdfWriter, c.timeProvider)
        }
        initializer {
            val c = container()
            EntryViewModel(createSavedStateHandle(), c.customerRepository, c.ledgerRepository, c.productRepository, c.timeProvider, c.appSettings)
        }
        initializer {
            PriceListViewModel(container().productRepository, container().appSettings)
        }
        initializer {
            val c = container()
            ReportsViewModel(c.ledgerRepository, c.timeProvider)
        }
        initializer { SettingsViewModel(container().appSettings, container().shopFiles, container().backupManager) }
        initializer { BillingHomeViewModel(container().billRepository, container().appSettings) }
        initializer {
            val c = container()
            NewBillViewModel(
                createSavedStateHandle(), c.customerRepository, c.ledgerRepository, c.billRepository,
                c.billPdfWriter, c.appSettings, c.productRepository,
            )
        }
        initializer {
            val c = container()
            BillViewViewModel(createSavedStateHandle(), c.billRepository, c.billPdfWriter, c.billReceiptWriter, c.timeProvider, c.appSettings)
        }
    }
}

private fun CreationExtras.container(): AppContainer =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as DAlmedaApp).container
