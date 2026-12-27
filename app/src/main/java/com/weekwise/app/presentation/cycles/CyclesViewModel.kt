package com.weekwise.app.presentation.cycles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.data.entity.SavingsAccountSummary
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.data.repository.SavingsRepository
import com.weekwise.app.data.repository.TransactionRepository
import com.weekwise.app.domain.calculation.FinancialCalculator
import com.weekwise.app.domain.model.CycleMetrics
import com.weekwise.app.domain.model.RolloverOption
import com.weekwise.app.domain.usecase.CycleRolloverUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.max

data class CycleSummaryItem(
    val cycle: BudgetCycleEntity,
    val totalExpensesMinor: Long,
    val remainingMinor: Long
)

data class CyclesUiState(
    val cycles: List<CycleSummaryItem> = emptyList(),
    val currencyCode: String = "BDT"
)

data class NewCycleFormState(
    val previousCycleId: Long? = null,
    val previousMetrics: CycleMetrics? = null,
    val leftoverMinor: Long = 0L,
    val rolloverOption: RolloverOption = RolloverOption.CARRY_FORWARD,
    val targetSavingsAccountId: Long? = null,
    val startDateEpochDay: Long = DateUtils.todayEpochDay(),
    val durationDays: Int = 7,
    val durationText: String = "7",
    val incomeText: String = "",
    val savingsText: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class CyclesViewModel @Inject constructor(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val savingsRepository: SavingsRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val cycleRolloverUseCase: CycleRolloverUseCase
) : ViewModel() {

    val uiState: StateFlow<CyclesUiState> = combine(
        budgetRepository.observeAllCycles(),
        transactionRepository.observeAll(),
        preferencesDataStore.preferences
    ) { cycles, allTxs, prefs ->
        val expensesByCycle = allTxs
            .filter { it.transaction.type == com.weekwise.app.data.entity.TransactionType.EXPENSE }
            .groupBy { it.transaction.budgetCycleId }
            .mapValues { (_, list) -> list.sumOf { it.transaction.amountMinor } }
        val items = cycles.map { cycle ->
            val expenses = expensesByCycle[cycle.id] ?: 0L
            val available = max(0L, cycle.initialSpendingBudgetMinor + cycle.carryForwardMinor + cycle.extraBudgetAllocationMinor)
            CycleSummaryItem(
                cycle = cycle,
                totalExpensesMinor = expenses,
                remainingMinor = available - expenses
            )
        }
        CyclesUiState(cycles = items, currencyCode = prefs.currencyCode)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CyclesUiState())

    val savingsAccounts: StateFlow<List<SavingsAccountSummary>> =
        savingsRepository.observeAccountSummaries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencyCode: StateFlow<String> = preferencesDataStore.preferences
        .map { it.currencyCode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "BDT")

    private val _newCycleForm = MutableStateFlow(NewCycleFormState())
    val newCycleForm: StateFlow<NewCycleFormState> = _newCycleForm.asStateFlow()

    fun loadSetup(previousCycleId: Long?) {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferences.first()
            val prevCycle = if (previousCycleId != null) {
                budgetRepository.getCycleById(previousCycleId)
            } else {
                budgetRepository.getActiveCycle()
            }

            var prevMetrics: CycleMetrics? = null
            var leftover = 0L
            var suggestedStart = DateUtils.todayEpochDay()

            if (prevCycle != null) {
                val txs = transactionRepository.getByCycle(prevCycle.id)
                prevMetrics = FinancialCalculator.calculateCycleMetrics(prevCycle, txs, currencyCode = prefs.currencyCode)
                leftover = max(0L, prevMetrics.remainingSpendingBudgetMinor)
                suggestedStart = max(DateUtils.todayEpochDay(), prevCycle.endDateEpochDay + 1L)
            }

            _newCycleForm.value = NewCycleFormState(
                previousCycleId = prevCycle?.id,
                previousMetrics = prevMetrics,
                leftoverMinor = leftover,
                startDateEpochDay = suggestedStart,
                durationDays = prefs.defaultCycleDurationDays,
                durationText = prefs.defaultCycleDurationDays.toString(),
                incomeText = CurrencyFormatter.minorToEditableString(prefs.defaultWeeklyIncomeMinor),
                savingsText = CurrencyFormatter.minorToEditableString(prefs.defaultSavingsMinor)
            )
        }
    }

    fun updateRolloverOption(option: RolloverOption) =
        _newCycleForm.update { it.copy(rolloverOption = option) }

    fun updateTargetSavingsAccount(id: Long) =
        _newCycleForm.update { it.copy(targetSavingsAccountId = id) }

    fun updateStartDate(epochDay: Long) =
        _newCycleForm.update { it.copy(startDateEpochDay = epochDay) }

    fun updateDuration(days: Int) {
        val clamped = days.coerceIn(1, 365)
        _newCycleForm.update { it.copy(durationDays = clamped, durationText = clamped.toString(), errorMessage = null) }
    }

    fun updateDurationText(input: String) {
        val digits = input.filter { it.isDigit() }
        val parsed = digits.toIntOrNull()
        _newCycleForm.update {
            it.copy(
                durationText = digits,
                durationDays = if (parsed != null && parsed in 1..365) parsed else it.durationDays,
                errorMessage = null
            )
        }
    }

    fun updateIncomeText(v: String) =
        _newCycleForm.update { it.copy(incomeText = v, errorMessage = null) }

    fun updateSavingsText(v: String) =
        _newCycleForm.update { it.copy(savingsText = v, errorMessage = null) }

    fun startNewCycle(onSuccess: () -> Unit) {
        val state = _newCycleForm.value
        val parsedDuration = state.durationText.toIntOrNull()
        if (parsedDuration == null || parsedDuration !in 1..365) {
            _newCycleForm.update { it.copy(errorMessage = "Cycle duration must be between 1 and 365 days.") }
            return
        }
        val incomeMinor = CurrencyFormatter.parseToMinorUnits(state.incomeText)
        val savingsMinor = CurrencyFormatter.parseToMinorUnits(state.savingsText) ?: 0L

        if (incomeMinor == null || incomeMinor <= 0L) {
            _newCycleForm.update { it.copy(errorMessage = "Weekly income must be greater than zero.") }
            return
        }
        if (savingsMinor > incomeMinor) {
            _newCycleForm.update { it.copy(errorMessage = "Savings allocation cannot exceed income.") }
            return
        }

        viewModelScope.launch {
            _newCycleForm.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                cycleRolloverUseCase(
                    previousCycleId = state.previousCycleId,
                    rolloverOption = state.rolloverOption,
                    targetSavingsAccountId = state.targetSavingsAccountId ?: savingsAccounts.value.firstOrNull()?.id,
                    newStartDateEpochDay = state.startDateEpochDay,
                    durationDays = parsedDuration,
                    newIncomeMinor = incomeMinor,
                    newSavingsAllocationMinor = savingsMinor
                )
                _newCycleForm.update { it.copy(isSaving = false) }
                onSuccess()
            } catch (e: Exception) {
                _newCycleForm.update {
                    it.copy(isSaving = false, errorMessage = e.message ?: "Failed to start new cycle")
                }
            }
        }
    }

    private val _editCycleError = MutableStateFlow<String?>(null)
    val editCycleError: StateFlow<String?> = _editCycleError.asStateFlow()

    private val _isEditingCycle = MutableStateFlow(false)
    val isEditingCycle: StateFlow<Boolean> = _isEditingCycle.asStateFlow()

    fun clearEditCycleError() {
        _editCycleError.value = null
    }

    fun updateCycleDetails(
        cycleId: Long,
        startDateEpochDay: Long,
        endDateEpochDay: Long,
        totalIncomeMinor: Long,
        savingsAllocationMinor: Long,
        carryForwardMinor: Long,
        status: CycleStatus,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isEditingCycle.value = true
            _editCycleError.value = null
            val result = budgetRepository.updateCycleDetails(
                cycleId = cycleId,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                totalIncomeMinor = totalIncomeMinor,
                savingsAllocationMinor = savingsAllocationMinor,
                carryForwardMinor = carryForwardMinor,
                status = status
            )
            _isEditingCycle.value = false
            if (result.isSuccess) {
                onSuccess()
            } else {
                _editCycleError.value = result.exceptionOrNull()?.message ?: "Failed to update cycle"
            }
        }
    }

    private val _deleteCycleError = MutableStateFlow<String?>(null)
    val deleteCycleError: StateFlow<String?> = _deleteCycleError.asStateFlow()

    fun clearDeleteCycleError() {
        _deleteCycleError.value = null
    }

    fun deleteCycle(cycleId: Long) {
        viewModelScope.launch {
            _deleteCycleError.value = null
            budgetRepository.deleteCycle(cycleId)
                .onFailure { err ->
                    _deleteCycleError.value = err.message ?: "Could not delete budget cycle"
                }
        }
    }
}
