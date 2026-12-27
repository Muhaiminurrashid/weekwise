package com.weekwise.app.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.domain.calculation.FinancialCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import javax.inject.Inject

data class OnboardingUiState(
    val name: String = "",
    val currencyCode: String = "BDT",
    val weeklyIncomeText: String = "1500",
    val savingsTargetText: String = "400",
    val cycleStartDay: DayOfWeek = DayOfWeek.SATURDAY,
    val startDateEpochDay: Long = DateUtils.computeCycleStartEpochDay(DayOfWeek.SATURDAY),
    val durationDays: Int = 7,
    val durationText: String = "7",
    val isSaving: Boolean = false,
    val errorMessage: String? = null
) {
    val incomeMinor: Long
        get() = CurrencyFormatter.parseToMinorUnits(weeklyIncomeText) ?: 0L

    val savingsMinor: Long
        get() = CurrencyFormatter.parseToMinorUnits(savingsTargetText) ?: 0L

    val spendingBudgetMinor: Long
        get() = FinancialCalculator.calculateInitialSpendingBudget(incomeMinor, savingsMinor)

    val validDurationDays: Int?
        get() = durationText.toIntOrNull()?.takeIf { it in 1..365 }

    val dailyBudgetMinor: Long
        get() {
            val days = validDurationDays ?: return 0L
            return spendingBudgetMinor / days
        }
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val preferencesDataStore: UserPreferencesDataStore,
    private val budgetRepository: BudgetRepository
) : ViewModel() {

    val isOnboardingCompleted: StateFlow<Boolean?> = preferencesDataStore.preferences
        .map { it.onboardingCompleted }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun updateName(name: String) = _uiState.update { it.copy(name = name, errorMessage = null) }
    fun updateCurrency(code: String) = _uiState.update { it.copy(currencyCode = code, errorMessage = null) }
    fun updateWeeklyIncome(text: String) = _uiState.update { it.copy(weeklyIncomeText = text, errorMessage = null) }
    fun updateSavingsTarget(text: String) = _uiState.update { it.copy(savingsTargetText = text, errorMessage = null) }
    fun updateCycleStartDay(day: DayOfWeek) = _uiState.update {
        it.copy(
            cycleStartDay = day,
            startDateEpochDay = DateUtils.computeCycleStartEpochDay(day),
            errorMessage = null
        )
    }
    fun updateStartDate(epochDay: Long) = _uiState.update { it.copy(startDateEpochDay = epochDay, errorMessage = null) }
    fun updateDurationDays(days: Int) {
        val clamped = days.coerceIn(1, 365)
        _uiState.update { it.copy(durationDays = clamped, durationText = clamped.toString(), errorMessage = null) }
    }

    fun updateDurationText(input: String) {
        val digits = input.filter { it.isDigit() }
        val parsed = digits.toIntOrNull()
        _uiState.update {
            it.copy(
                durationText = digits,
                durationDays = if (parsed != null && parsed in 1..365) parsed else it.durationDays,
                errorMessage = null
            )
        }
    }

    fun completeSetup(onSuccess: () -> Unit) {
        val state = _uiState.value
        val parsedDuration = state.durationText.toIntOrNull()
        if (parsedDuration == null || parsedDuration !in 1..365) {
            _uiState.update { it.copy(errorMessage = "Cycle duration must be between 1 and 365 days.") }
            return
        }
        val incomeMinor = CurrencyFormatter.parseToMinorUnits(state.weeklyIncomeText)
        val savingsMinor = CurrencyFormatter.parseToMinorUnits(state.savingsTargetText) ?: 0L

        if (incomeMinor == null || incomeMinor <= 0L) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid weekly income greater than zero.") }
            return
        }
        if (savingsMinor > incomeMinor) {
            _uiState.update { it.copy(errorMessage = "Savings allocation cannot exceed your weekly income.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                preferencesDataStore.updateProfile(state.name, state.currencyCode)
                preferencesDataStore.updateBudgetDefaults(
                    weeklyIncomeMinor = incomeMinor,
                    savingsMinor = savingsMinor,
                    cycleStartDay = state.cycleStartDay,
                    durationDays = parsedDuration
                )
                budgetRepository.createInitialCycle(
                    startDateEpochDay = state.startDateEpochDay,
                    durationDays = parsedDuration,
                    totalIncomeMinor = incomeMinor,
                    savingsAllocationMinor = savingsMinor
                )
                preferencesDataStore.setOnboardingCompleted(true)
                _uiState.update { it.copy(isSaving = false) }
                onSuccess()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = e.message ?: "Failed to create budget cycle")
                }
            }
        }
    }
}
