package com.weekwise.app.data.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.data.repository.TransactionRepository
import com.weekwise.app.domain.calculation.FinancialCalculator
import com.weekwise.app.domain.model.BudgetHealth
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class ReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = preferencesDataStore.preferences.first()
        if (!prefs.notificationsEnabled) return Result.success()

        val activeCycle = budgetRepository.getActiveCycle()
        if (activeCycle == null) {
            if (prefs.dailyReminderEnabled) {
                notificationHelper.showNotification(
                    NotificationHelper.DAILY_REMINDER_ID,
                    "Start a New Week",
                    "Set up your next weekly budget cycle in WeekWise."
                )
            }
            return Result.success()
        }

        val txs = transactionRepository.getByCycle(activeCycle.id)
        val metrics = FinancialCalculator.calculateCycleMetrics(
            cycle = activeCycle,
            transactions = txs,
            todayEpochDay = DateUtils.todayEpochDay(),
            currencyCode = prefs.currencyCode
        )

        if (prefs.spendingWarningEnabled && metrics.budgetHealth == BudgetHealth.OVERSPENDING) {
            notificationHelper.showNotification(
                NotificationHelper.SPENDING_ALERT_ID,
                "Weekly Spending Alert",
                metrics.healthAdvice
            )
        } else if (prefs.dailyReminderEnabled) {
            val dailyStr = CurrencyFormatter.format(metrics.recommendedDailyBudgetMinor, prefs.currencyCode)
            notificationHelper.showNotification(
                NotificationHelper.DAILY_REMINDER_ID,
                "Daily Budget Check-In",
                "You can spend $dailyStr today. Log any expenses to keep your pace accurate."
            )
        }

        return Result.success()
    }
}
