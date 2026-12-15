package com.dalmeda.store.di

import android.content.Context
import com.dalmeda.store.core.DeviceId
import com.dalmeda.store.core.settings.AppSettings
import com.dalmeda.store.core.time.SystemTimeProvider
import com.dalmeda.store.core.time.TimeProvider
import com.dalmeda.store.data.bill.BillPdfWriter
import com.dalmeda.store.data.bill.BillReceiptWriter
import com.dalmeda.store.data.bill.BillRepository
import com.dalmeda.store.data.backup.BackupManager
import com.dalmeda.store.data.bill.ShopFiles
import com.dalmeda.store.data.customer.CustomerRepository
import com.dalmeda.store.data.db.AppDatabase
import com.dalmeda.store.data.ledger.LedgerRepository
import com.dalmeda.store.data.photo.PhotoStore
import com.dalmeda.store.data.product.ProductRepository
import com.dalmeda.store.feature.customer.StatementPdfWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container (see docs/ARCHITECTURE.md, ADR-003).
 * One instance lives in [com.dalmeda.store.DAlmedaApp]. Everything is lazy
 * so app start stays fast.
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val timeProvider: TimeProvider = SystemTimeProvider

    val appSettings: AppSettings by lazy { AppSettings(appContext) }

    /** For work that must finish even if the screen that started it closes. */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }

    private val deviceId: DeviceId by lazy { DeviceId(appContext) }

    val photoStore: PhotoStore by lazy { PhotoStore(appContext) }

    val customerRepository: CustomerRepository by lazy {
        CustomerRepository(database.customerDao(), photoStore, timeProvider)
    }

    val ledgerRepository: LedgerRepository by lazy {
        LedgerRepository(database, customerRepository, timeProvider) { deviceId.value }
    }

    val productRepository: ProductRepository by lazy { ProductRepository(database, timeProvider) }

    val billRepository: BillRepository by lazy {
        BillRepository(database, ledgerRepository, timeProvider) { deviceId.value }
    }

    val billPdfWriter: BillPdfWriter by lazy { BillPdfWriter(appContext) }
    val billReceiptWriter: BillReceiptWriter by lazy { BillReceiptWriter(appContext) }
    val shopFiles: ShopFiles by lazy { ShopFiles(appContext) }
    val backupManager: BackupManager by lazy { BackupManager(appContext, database, appSettings, timeProvider) }

    val statementPdfWriter: StatementPdfWriter by lazy { StatementPdfWriter(appContext) }
}
