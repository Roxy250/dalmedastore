package com.dalmeda.store.core.time

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate

/** Emits today's date and again when the date changes, so "Today" totals roll over at midnight. */
fun TimeProvider.todayFlow(): Flow<LocalDate> = flow {
    while (true) {
        emit(today())
        delay(30_000)
    }
}.distinctUntilChanged()
