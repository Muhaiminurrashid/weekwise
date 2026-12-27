package com.weekwise.app.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.data.entity.TransactionWithCategory
import com.weekwise.app.data.preferences.UserPreferences
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.data.repository.TransactionRepository
import com.weekwise.app.domain.calculation.FinancialCalculator
import com.weekwise.app.domain.model.CycleMetrics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditSavingsDialogState(
    val isOpen: Boolean = false,
    val errorMessage: String? = null,
    val isSaving: Boolean = false
)

data class EditCycleDialogState(
    val isOpen: Boolean = false,
    val errorMessage: String? = null,
    val isSaving: Boolean = false
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val preferences: UserPreferences = UserPreferences(),
    val metrics: CycleMetrics? = null,
    val recentTransactions: List<TransactionWithCategory> = emptyList(),
    val editSavingsDialog: EditSavingsDialogState = EditSavingsDialogState(),
    val editCycleDialog: EditCycleDialogState = EditCycleDialogState()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val budgetRepository: BudgetRepository,
    transactionRepository: TransactionRepository,
    preferencesDataStore: UserPreferencesDataStore
) : ViewModel() {

    private val _dialogState = MutableStateFlow(EditSavingsDialogState())
    private val _editCycleDialogState = MutableStateFlow(EditCycleDialogState())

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
        _dialogState,
        _editCycleDialogState
    ) { prefs, (cycle, transactions), dialogState, editCycleState ->
        if (cycle == null) {
            HomeUiState(
                isLoading = false,
                preferences = prefs,
                metrics = null,
                editSavingsDialog = EditSavingsDialogState(),
                editCycleDialog = EditCycleDialogState()
            )
        } else {
            val today = DateUtils.todayEpochDay()
            val metrics = FinancialCalculator.calculateCycleMetrics(
                cycle = cycle,
                transactions = transactions,
                todayEpochDay = today,
                currencyCode = prefs.currencyCode
            )
            HomeUiState(
                isLoading = false,
                preferences = prefs,
                metrics = metrics,
                recentTransactions = transactions.take(5),
                editSavingsDialog = dialogState,
                editCycleDialog = editCycleState
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(isLoading = true)
    )

    fun openEditSavingsDialog() {
        _dialogState.value = EditSavingsDialogState(isOpen = true)
    }

    fun dismissEditSavingsDialog() {
        _dialogState.value = EditSavingsDialogState(isOpen = false)
    }

    fun clearEditSavingsError() {
        _dialogState.update { it.copy(errorMessage = null) }
    }

    fun updateCycleSavings(cycleId: Long, amountText: String) {
        val parsed = CurrencyFormatter.parseToMinorUnits(amountText)
        if (parsed == null) {
            _dialogState.update { it.copy(errorMessage = "Enter a valid amount") }
            return
        }
        viewModelScope.launch {
            _dialogState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = budgetRepository.updateCycleSavingsAllocation(cycleId, parsed)
            if (result.isSuccess) {
                _dialogState.value = EditSavingsDialogState(isOpen = false)
            } else {
                _dialogState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Failed to update savings"
                    )
                }
            }
        }
    }

    fun openEditCycleDialog() {
        _editCycleDialogState.value = EditCycleDialogState(isOpen = true)
    }

    fun dismissEditCycleDialog() {
        _editCycleDialogState.value = EditCycleDialogState(isOpen = false)
    }

    fun clearEditCycleError() {
        _editCycleDialogState.update { it.copy(errorMessage = null) }
    }

    fun updateActiveCycle(
        cycleId: Long,
        startDateEpochDay: Long,
        endDateEpochDay: Long,
        totalIncomeMinor: Long,
        savingsAllocationMinor: Long,
        carryForwardMinor: Long,
        status: CycleStatus
    ) {
        viewModelScope.launch {
            _editCycleDialogState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = budgetRepository.updateCycleDetails(
                cycleId = cycleId,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                totalIncomeMinor = totalIncomeMinor,
                savingsAllocationMinor = savingsAllocationMinor,
                carryForwardMinor = carryForwardMinor,
                status = status
            )
            if (result.isSuccess) {
                _editCycleDialogState.value = EditCycleDialogState(isOpen = false)
            } else {
                _editCycleDialogState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Failed to update cycle"
                    )
                }
            }
        }
    }
}
