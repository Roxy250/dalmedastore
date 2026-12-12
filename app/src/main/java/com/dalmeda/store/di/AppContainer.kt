package com.dalmeda.store.di

import android.content.Context
import com.dalmeda.store.core.time.SystemTimeProvider
import com.dalmeda.store.core.time.TimeProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container (see docs/ARCHITECTURE.md, ADR-003).
 *
 * One instance lives in [com.dalmeda.store.DAlmedaApp]. Repositories are
 * added here as each phase lands, created lazily so startup stays fast:
 *
 *   Phase 2: database, customerRepository
 *   Phase 3: ledgerRepository
 *   Phase 4: productRepository
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val timeProvider: TimeProvider = SystemTimeProvider

    /** For work that must finish even if the screen that started it closes (e.g. a save). */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
