package com.weekwise.app.domain.model

import androidx.compose.runtime.Immutable
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.TransactionWithCategory

enum class BudgetHealth {
    HEALTHY,
    WARNING,
    OVERSPENDING
}

enum class RolloverOption {
    CARRY_FORWARD,
    ADD_TO_SAVINGS,
    KEEP_SEPARATE
}

@Immutable
data class CycleMetrics(
    val cycle: BudgetCycleEntity,
    val totalIncomeMinor: Long,
    val plannedSavingsMinor: Long,
    val initialSpendingBudgetMinor: Long,
    val totalAvailableSpendingBudgetMinor: Long,
    val totalExpensesMinor: Long,
    val remainingSpendingBudgetMinor: Long,
    val totalDays: Int,
    val elapsedDays: Int,
    val remainingDays: Int,
    val initialDailyBudgetMinor: Long,
    val recommendedDailyBudgetMinor: Long,
    val todaySpentMinor: Long,
    val todaySuggestedSpendingMinor: Long,
    val spentPercentage: Double,
    val remainingPercentage: Double,
    val savingsRatePercentage: Double,
    val averageDailySpendingMinor: Long,
    val projectedWeeklySpendingMinor: Long,
    val budgetHealth: BudgetHealth,
    val healthAdvice: String,
    val isCycleEnded: Boolean
)

@Immutable
data class DailySpendingPoint(
    val epochDay: Long,
    val dayLabel: String,
    val amountMinor: Long
)

@Immutable
data class CategoryBreakdown(
    val category: CategoryEntity,
    val totalAmountMinor: Long,
    val percentage: Double,
    val transactionCount: Int
)

@Immutable
data class InsightsSnapshot(
    val metrics: CycleMetrics?,
    val dailySpending: List<DailySpendingPoint>,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val highestSpendingDay: DailySpendingPoint?,
    val lowestSpendingDay: DailySpendingPoint?,
    val topCategory: CategoryBreakdown?,
    val previousCycleExpensesMinor: Long?,
    val expenseDeltaPercentage: Double?
)

@Immutable
data class WeeklyReportData(
    val metrics: CycleMetrics,
    val dailySpending: List<DailySpendingPoint>,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val extraSavingsMinor: Long,
    val previousCycleExpensesMinor: Long?,
    val previousCycleSavingsMinor: Long?,
    val transactions: List<TransactionWithCategory>
)
