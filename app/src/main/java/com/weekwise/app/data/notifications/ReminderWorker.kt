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
        return try {
        val prefs = preferencesDataStore.preferences.first()
        if (!prefs.notificationsEnabled) return Result.success()

        val activeCycle = budgetRepository.getActiveCycle()
        if (activeCycle == null) {
            if (prefs.dailyReminderEnabled) {
                notificationHelper.showNotification(
                    id = NotificationHelper.DAILY_REMINDER_ID,
                    title = "Start a New Week",
                    message = "Set up your next weekly budget cycle in WeekWise."
                )
            }
            return Result.success()
        }

        val today = DateUtils.todayEpochDay()
        val txs = transactionRepository.getByCycle(activeCycle.id)
        val metrics = FinancialCalculator.calculateCycleMetrics(
            cycle = activeCycle,
            transactions = txs,
            todayEpochDay = today,
            currencyCode = prefs.currencyCode
        )

        if (metrics.isCycleEnded) {
            if (prefs.weeklyReportEnabled || prefs.dailyReminderEnabled) {
                val spentStr = CurrencyFormatter.format(metrics.totalExpensesMinor, prefs.currencyCode)
                val remainingStr = CurrencyFormatter.format(
                    metrics.remainingSpendingBudgetMinor.coerceAtLeast(0L),
                    prefs.currencyCode
                )
                notificationHelper.showNotification(
                    id = NotificationHelper.WEEKLY_REPORT_ID,
                    title = "Budget Cycle Complete",
                    message = "You spent $spentStr with $remainingStr remaining. Tap to review and start your next cycle."
                )
            }
            return Result.success()
        }

        if (prefs.spendingWarningEnabled &&
            (metrics.budgetHealth == BudgetHealth.OVERSPENDING || metrics.budgetHealth == BudgetHealth.WARNING)
        ) {
            val alertTitle = if (metrics.budgetHealth == BudgetHealth.OVERSPENDING) {
                "Weekly Spending Alert"
            } else {
                "Budget Pace Warning"
            }
            notificationHelper.showNotification(
                id = NotificationHelper.SPENDING_ALERT_ID,
                title = alertTitle,
                message = metrics.healthAdvice,
                isAlert = true
            )
        }

        if (prefs.dailyReminderEnabled) {
            val dailyStr = CurrencyFormatter.format(metrics.recommendedDailyBudgetMinor, prefs.currencyCode)
            notificationHelper.showNotification(
                id = NotificationHelper.DAILY_REMINDER_ID,
                title = "Daily Budget Check-In",
                message = "You can spend $dailyStr today. Log any expenses to keep your pace accurate."
            )
        }

        if (prefs.weeklyReportEnabled && today == activeCycle.endDateEpochDay) {
            val spentStr = CurrencyFormatter.format(metrics.totalExpensesMinor, prefs.currencyCode)
            notificationHelper.showNotification(
                id = NotificationHelper.WEEKLY_REPORT_ID,
                title = "Weekly Report Ready",
                message = "Last day of your cycle! Total spent so far: $spentStr."
            )
        }

        Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
