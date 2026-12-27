package com.weekwise.app.core.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Emits the current local epoch day immediately and updates whenever local midnight passes.
 */
@Singleton
class DateTicker @Inject constructor() {
    val todayEpochDay: Flow<Long> = flow {
        while (true) {
            val today = DateUtils.todayEpochDay()
            emit(today)
            val now = LocalDateTime.now()
            val nextMidnight = LocalDate.now().plusDays(1).atStartOfDay()
            val millisUntilMidnight = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
            delay(millisUntilMidnight)
        }
    }.distinctUntilChanged()
}
