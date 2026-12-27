package com.weekwise.app.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.TransactionWithCategory
import com.weekwise.app.data.preferences.UserPreferences
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.data.repository.SavingsRepository
import com.weekwise.app.data.repository.TransactionRepository
import com.weekwise.app.domain.calculation.FinancialCalculator
import com.weekwise.app.domain.model.CycleMetrics
import com.weekwise.app.domain.model.DailySpendingPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val preferences: UserPreferences = UserPreferences(),
    val metrics: CycleMetrics? = null,
    val dailySpending: List<DailySpendingPoint> = emptyList(),
    val recentTransactions: List<TransactionWithCategory> = emptyList(),
    val totalSavingsBalanceMinor: Long = 0L
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    budgetRepository: BudgetRepository,
    transactionRepository: TransactionRepository,
    savingsRepository: SavingsRepository,
    preferencesDataStore: UserPreferencesDataStore
) : ViewModel() {

    private val activeCycleTransactionsFlow = budgetRepository.observeActiveCycle()
        .flatMapLatest { cycle ->
            if (cycle == null) {
                flowOf(null to emptyList())
            } else {
                transactionRepository.observeByCycle(cycle.id).combine(flowOf(cycle)) { txs, c ->
                    c to txs
                }
            }
        }

    val uiState: StateFlow<HomeUiState> = combine(
        preferencesDataStore.preferences,
        activeCycleTransactionsFlow,
        savingsRepository.observeTotalSavingsBalance()
    ) { prefs, (cycle, transactions), totalSavings ->
        if (cycle == null) {
            HomeUiState(
                isLoading = false,
                preferences = prefs,
                metrics = null,
                totalSavingsBalanceMinor = totalSavings
            )
        } else {
            val today = DateUtils.todayEpochDay()
            val metrics = FinancialCalculator.calculateCycleMetrics(
                cycle = cycle,
                transactions = transactions,
                todayEpochDay = today,
                currencyCode = prefs.currencyCode
            )
            val dailySpending = FinancialCalculator.buildDailySpendingSeries(cycle, transactions)
            HomeUiState(
                isLoading = false,
                preferences = prefs,
                metrics = metrics,
                dailySpending = dailySpending,
                recentTransactions = transactions.take(5),
                totalSavingsBalanceMinor = totalSavings
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(isLoading = true)
    )
}
