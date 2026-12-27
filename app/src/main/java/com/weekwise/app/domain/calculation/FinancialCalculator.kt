package com.weekwise.app.domain.calculation

import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.entity.TransactionWithCategory
import com.weekwise.app.domain.model.BudgetHealth
import com.weekwise.app.domain.model.CategoryBreakdown
import com.weekwise.app.domain.model.CycleMetrics
import com.weekwise.app.domain.model.DailySpendingPoint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

object FinancialCalculator {

    fun calculateInitialSpendingBudget(
        totalIncomeMinor: Long,
        savingsAllocationMinor: Long
    ): Long {
        if (totalIncomeMinor <= 0L) return 0L
        val clampedSavings = savingsAllocationMinor.coerceIn(0L, totalIncomeMinor)
        return totalIncomeMinor - clampedSavings
    }

    fun calculateCycleMetrics(
        cycle: BudgetCycleEntity,
        transactions: List<TransactionWithCategory>,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        currencyCode: String = "BDT"
    ): CycleMetrics {
        val expenses = transactions.filter { it.transaction.type == TransactionType.EXPENSE }
        val totalExpensesMinor = expenses.sumOf { it.transaction.amountMinor }
        val todaySpentMinor = expenses
            .filter { it.transaction.transactionDateEpochDay == todayEpochDay }
            .sumOf { it.transaction.amountMinor }

        val totalAvailableSpendingBudgetMinor = max(
            0L,
            cycle.initialSpendingBudgetMinor + cycle.carryForwardMinor + cycle.extraBudgetAllocationMinor
        )
        val remainingSpendingBudgetMinor = totalAvailableSpendingBudgetMinor - totalExpensesMinor

        val totalDays = max(1, (cycle.endDateEpochDay - cycle.startDateEpochDay + 1L).toInt())
        val isCycleEnded = todayEpochDay > cycle.endDateEpochDay

        val remainingDays = when {
            todayEpochDay < cycle.startDateEpochDay -> totalDays
            todayEpochDay > cycle.endDateEpochDay -> 0
            else -> (cycle.endDateEpochDay - todayEpochDay + 1L).toInt()
        }

        val elapsedDays = when {
            todayEpochDay < cycle.startDateEpochDay -> 0
            todayEpochDay > cycle.endDateEpochDay -> totalDays
            else -> (todayEpochDay - cycle.startDateEpochDay + 1L).toInt()
        }

        val initialDailyBudgetMinor = if (totalDays > 0 && totalAvailableSpendingBudgetMinor > 0L) {
            totalAvailableSpendingBudgetMinor / totalDays
        } else {
            0L
        }

        val recommendedDailyBudgetMinor = when {
            remainingDays <= 0 -> 0L
            remainingSpendingBudgetMinor <= 0L -> 0L
            else -> remainingSpendingBudgetMinor / remainingDays
        }

        val todaySuggestedSpendingMinor = if (
            todayEpochDay < cycle.startDateEpochDay ||
            remainingDays <= 0 ||
            remainingSpendingBudgetMinor <= 0L
        ) {
            0L
        } else {
            // Remaining budget excluding today's spending? Or how much of today's allowance remains:
            // If user spent today, recommendedDailyBudgetMinor already reflects remaining / remainingDays.
            // To show a distinct "today's suggested spending" that accounts for what's left today:
            // Start-of-today budget = (remainingSpendingBudgetMinor + todaySpentMinor) / remainingDays
            val startOfTodayBudget = (remainingSpendingBudgetMinor + todaySpentMinor) / remainingDays
            max(0L, min(remainingSpendingBudgetMinor, startOfTodayBudget - todaySpentMinor))
        }

        val spentPercentage = if (totalAvailableSpendingBudgetMinor <= 0L) {
            if (totalExpensesMinor > 0L) 100.0 else 0.0
        } else {
            (totalExpensesMinor.toDouble() / totalAvailableSpendingBudgetMinor.toDouble()) * 100.0
        }

        val remainingPercentage = if (totalAvailableSpendingBudgetMinor <= 0L) {
            0.0
        } else {
            max(0.0, (remainingSpendingBudgetMinor.toDouble() / totalAvailableSpendingBudgetMinor.toDouble()) * 100.0)
        }

        val savingsRatePercentage = if (cycle.totalIncomeMinor <= 0L) {
            0.0
        } else {
            (cycle.savingsAllocationMinor.toDouble() / cycle.totalIncomeMinor.toDouble()) * 100.0
        }

        val averageDailySpendingMinor = if (elapsedDays <= 0) {
            0L
        } else {
            totalExpensesMinor / elapsedDays
        }

        val projectedWeeklySpendingMinor = if (elapsedDays <= 0) {
            0L
        } else {
            (totalExpensesMinor * totalDays) / elapsedDays
        }

        val (health, advice) = evaluateBudgetHealth(
            totalAvailableBudget = totalAvailableSpendingBudgetMinor,
            totalExpenses = totalExpensesMinor,
            remainingBudget = remainingSpendingBudgetMinor,
            elapsedDays = elapsedDays,
            totalDays = totalDays,
            spentPercentage = spentPercentage,
            initialDailyBudget = initialDailyBudgetMinor,
            recommendedDailyBudget = recommendedDailyBudgetMinor,
            projectedWeeklySpending = projectedWeeklySpendingMinor,
            currencyCode = currencyCode
        )

        return CycleMetrics(
            cycle = cycle,
            totalIncomeMinor = cycle.totalIncomeMinor,
            plannedSavingsMinor = cycle.savingsAllocationMinor,
            initialSpendingBudgetMinor = cycle.initialSpendingBudgetMinor,
            totalAvailableSpendingBudgetMinor = totalAvailableSpendingBudgetMinor,
            totalExpensesMinor = totalExpensesMinor,
            remainingSpendingBudgetMinor = remainingSpendingBudgetMinor,
            totalDays = totalDays,
            elapsedDays = elapsedDays,
            remainingDays = remainingDays,
            initialDailyBudgetMinor = initialDailyBudgetMinor,
            recommendedDailyBudgetMinor = recommendedDailyBudgetMinor,
            todaySpentMinor = todaySpentMinor,
            todaySuggestedSpendingMinor = todaySuggestedSpendingMinor,
            spentPercentage = spentPercentage,
            remainingPercentage = remainingPercentage,
            savingsRatePercentage = savingsRatePercentage,
            averageDailySpendingMinor = averageDailySpendingMinor,
            projectedWeeklySpendingMinor = projectedWeeklySpendingMinor,
            budgetHealth = health,
            healthAdvice = advice,
            isCycleEnded = isCycleEnded
        )
    }

    private fun evaluateBudgetHealth(
        totalAvailableBudget: Long,
        totalExpenses: Long,
        remainingBudget: Long,
        elapsedDays: Int,
        totalDays: Int,
        spentPercentage: Double,
        initialDailyBudget: Long,
        recommendedDailyBudget: Long,
        projectedWeeklySpending: Long,
        currencyCode: String
    ): Pair<BudgetHealth, String> {
        if (remainingBudget < 0L) {
            val overBy = CurrencyFormatter.format(-remainingBudget, currencyCode)
            return BudgetHealth.OVERSPENDING to
                "You have exceeded your weekly spending budget by $overBy. Pause non-essential spending."
        }

        if (totalAvailableBudget <= 0L) {
            return if (totalExpenses > 0L) {
                BudgetHealth.OVERSPENDING to "No spending budget is allocated, yet expenses were recorded."
            } else {
                BudgetHealth.HEALTHY to "Your budget cycle is ready."
            }
        }

        if (elapsedDays <= 0) {
            return BudgetHealth.HEALTHY to "Your new weekly cycle starts soon. Stay within your daily target."
        }

        val expectedPacePct = (elapsedDays.toDouble() / totalDays.toDouble()) * 100.0
        val paceDelta = spentPercentage - expectedPacePct

        return when {
            paceDelta > 20.0 && projectedWeeklySpending > totalAvailableBudget -> {
                val pctRounded = spentPercentage.roundToLong()
                BudgetHealth.OVERSPENDING to
                    "You spent $pctRounded% of your weekly budget in $elapsedDays day(s). Consider slowing down."
            }
            paceDelta > 8.0 || (initialDailyBudget > 0L && (recommendedDailyBudget * 100L) < (initialDailyBudget * 70L)) -> {
                val dailyFormatted = CurrencyFormatter.format(recommendedDailyBudget, currencyCode)
                BudgetHealth.WARNING to
                    "Spending is slightly ahead of pace. Keep daily spending near $dailyFormatted to finish on track."
            }
            else -> {
                val dailyFormatted = CurrencyFormatter.format(recommendedDailyBudget, currencyCode)
                BudgetHealth.HEALTHY to
                    "You're on track! You can comfortably spend $dailyFormatted per day for the rest of the cycle."
            }
        }
    }

    fun buildDailySpendingSeries(
        cycle: BudgetCycleEntity,
        transactions: List<TransactionWithCategory>
    ): List<DailySpendingPoint> {
        val expensesByDay = transactions
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .groupBy { it.transaction.transactionDateEpochDay }
            .mapValues { (_, list) -> list.sumOf { it.transaction.amountMinor } }

        val result = mutableListOf<DailySpendingPoint>()
        val maxSpanDays = 366L
        val clampedEnd = min(cycle.endDateEpochDay, cycle.startDateEpochDay + maxSpanDays - 1L)
        var day = cycle.startDateEpochDay
        while (day <= clampedEnd) {
            result.add(
                DailySpendingPoint(
                    epochDay = day,
                    dayLabel = DateUtils.formatShortDayName(day),
                    amountMinor = expensesByDay[day] ?: 0L
                )
            )
            day++
        }
        return result
    }

    fun buildCategoryBreakdown(
        transactions: List<TransactionWithCategory>,
        type: TransactionType = TransactionType.EXPENSE
    ): List<CategoryBreakdown> {
        val filtered = transactions.filter { it.transaction.type == type }
        val total = filtered.sumOf { it.transaction.amountMinor }
        if (filtered.isEmpty()) return emptyList()

        return filtered
            .groupBy { it.category }
            .map { (category, list) ->
                val sum = list.sumOf { it.transaction.amountMinor }
                val pct = if (total <= 0L) 0.0 else (sum.toDouble() / total.toDouble()) * 100.0
                CategoryBreakdown(
                    category = category,
                    totalAmountMinor = sum,
                    percentage = pct,
                    transactionCount = list.size
                )
            }
            .sortedByDescending { it.totalAmountMinor }
    }
}
