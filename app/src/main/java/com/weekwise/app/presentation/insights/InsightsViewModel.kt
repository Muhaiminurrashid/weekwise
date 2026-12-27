package com.weekwise.app.presentation.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateTicker
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.data.repository.SavingsRepository
import com.weekwise.app.data.repository.TransactionRepository
import com.weekwise.app.domain.calculation.FinancialCalculator
import com.weekwise.app.domain.model.InsightsSnapshot
import com.weekwise.app.domain.model.WeeklyReportData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class InsightsUiState(
    val snapshot: InsightsSnapshot = InsightsSnapshot(
        metrics = null,
        dailySpending = emptyList(),
        categoryBreakdowns = emptyList(),
        highestSpendingDay = null,
        lowestSpendingDay = null,
        topCategory = null,
        previousCycleExpensesMinor = null,
        expenseDeltaPercentage = null
    ),
    val currencyCode: String = "BDT"
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val savingsRepository: SavingsRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val dateTicker: DateTicker
) : ViewModel() {

    val uiState: StateFlow<InsightsUiState> = combine(
        budgetRepository.observeAllCycles(),
        transactionRepository.observeAll(),
        preferencesDataStore.preferences,
        dateTicker.todayEpochDay
    ) { allCycles, allTxs, prefs, today ->
        val active = allCycles.firstOrNull { it.status == com.weekwise.app.data.entity.CycleStatus.ACTIVE }
            ?: allCycles.firstOrNull()

        if (active == null) {
            InsightsUiState(currencyCode = prefs.currencyCode)
        } else {
            val cycleTxs = allTxs.filter { it.transaction.budgetCycleId == active.id }
            val metrics = FinancialCalculator.calculateCycleMetrics(
                cycle = active,
                transactions = cycleTxs,
                todayEpochDay = today,
                currencyCode = prefs.currencyCode
            )
            val daily = FinancialCalculator.buildDailySpendingSeries(active, cycleTxs)
            val categories = FinancialCalculator.buildCategoryBreakdown(cycleTxs, TransactionType.EXPENSE)
            val activeDays = daily.filter { it.epochDay <= today }
            val highest = activeDays.maxByOrNull { it.amountMinor }
            val lowest = activeDays.minByOrNull { it.amountMinor }

            val previous = allCycles.firstOrNull { it.id != active.id && it.startDateEpochDay < active.startDateEpochDay }
            val prevExpenses = previous?.let { prev ->
                allTxs
                    .filter { it.transaction.budgetCycleId == prev.id && it.transaction.type == TransactionType.EXPENSE }
                    .sumOf { it.transaction.amountMinor }
            }
            val deltaPct = if (prevExpenses != null && prevExpenses > 0L) {
                ((metrics.totalExpensesMinor - prevExpenses).toDouble() / prevExpenses.toDouble()) * 100.0
            } else null

            InsightsUiState(
                snapshot = InsightsSnapshot(
                    metrics = metrics,
                    dailySpending = daily,
                    categoryBreakdowns = categories,
                    highestSpendingDay = highest,
                    lowestSpendingDay = lowest,
                    topCategory = categories.firstOrNull(),
                    previousCycleExpensesMinor = prevExpenses,
                    expenseDeltaPercentage = deltaPct
                ),
                currencyCode = prefs.currencyCode
            )
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InsightsUiState())

    fun observeWeeklyReport(cycleId: Long?): Flow<Pair<WeeklyReportData?, String>> {
        return combine(
            budgetRepository.observeAllCycles(),
            transactionRepository.observeAll(),
            savingsRepository.observeAllTransactions(),
            preferencesDataStore.preferences,
            dateTicker.todayEpochDay
        ) { allCycles, allTxs, savingsTxs, prefs, today ->
            val targetCycle = if (cycleId != null && cycleId > 0L) {
                allCycles.firstOrNull { it.id == cycleId }
            } else {
                allCycles.firstOrNull { it.status == com.weekwise.app.data.entity.CycleStatus.ACTIVE }
                    ?: allCycles.firstOrNull()
            }

            if (targetCycle == null) {
                null to prefs.currencyCode
            } else {
                val cycleTxs = allTxs.filter { it.transaction.budgetCycleId == targetCycle.id }
                val metrics = FinancialCalculator.calculateCycleMetrics(
                    cycle = targetCycle,
                    transactions = cycleTxs,
                    todayEpochDay = today,
                    currencyCode = prefs.currencyCode
                )
                val daily = FinancialCalculator.buildDailySpendingSeries(targetCycle, cycleTxs)
                val breakdowns = FinancialCalculator.buildCategoryBreakdown(cycleTxs, TransactionType.EXPENSE)
                val extraSavings = savingsTxs
                    .filter {
                        it.budgetCycleId == targetCycle.id &&
                            (it.type == SavingsTransactionType.DEPOSIT || it.type == SavingsTransactionType.ROLLOVER)
                    }
                    .sumOf { it.amountMinor }

                val prev = allCycles.firstOrNull { it.startDateEpochDay < targetCycle.startDateEpochDay }
                val prevExpenses = prev?.let { p ->
                    allTxs
                        .filter { it.transaction.budgetCycleId == p.id && it.transaction.type == TransactionType.EXPENSE }
                        .sumOf { it.transaction.amountMinor }
                }

                WeeklyReportData(
                    metrics = metrics,
                    dailySpending = daily,
                    categoryBreakdowns = breakdowns,
                    extraSavingsMinor = extraSavings,
                    previousCycleExpensesMinor = prevExpenses,
                    previousCycleSavingsMinor = prev?.savingsAllocationMinor,
                    transactions = cycleTxs
                ) to prefs.currencyCode
            }
        }.flowOn(Dispatchers.Default)
    }

    fun formatShareableReport(report: WeeklyReportData, currencyCode: String): String {
        val m = report.metrics
        val range = DateUtils.formatDateRange(m.cycle.startDateEpochDay, m.cycle.endDateEpochDay)
        return buildString {
            appendLine("WeekWise Weekly Report ($range)")
            appendLine("------------------------------")
            appendLine("Income: ${CurrencyFormatter.format(m.totalIncomeMinor, currencyCode)}")
            appendLine("Planned Savings: ${CurrencyFormatter.format(m.plannedSavingsMinor, currencyCode)}")
            appendLine("Total Expenses: ${CurrencyFormatter.format(m.totalExpensesMinor, currencyCode)}")
            appendLine("Remaining Spending: ${CurrencyFormatter.format(m.remainingSpendingBudgetMinor, currencyCode)}")
            appendLine("Avg Daily Spend: ${CurrencyFormatter.format(m.averageDailySpendingMinor, currencyCode)}")
            if (report.categoryBreakdowns.isNotEmpty()) {
                appendLine()
                appendLine("Top Categories:")
                report.categoryBreakdowns.take(5).forEach { cat ->
                    appendLine("- ${cat.category.name}: ${CurrencyFormatter.format(cat.totalAmountMinor, currencyCode)}")
                }
            }
        }
    }
}
