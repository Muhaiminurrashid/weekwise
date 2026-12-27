package com.weekwise.app.presentation.savings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.SavingsAccountEntity
import com.weekwise.app.data.entity.SavingsAccountSummary
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.data.repository.SavingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SavingsUiState(
    val totalSavingsMinor: Long = 0L,
    val currentWeekAllocationMinor: Long = 0L,
    val extraSavingsMinor: Long = 0L,
    val accounts: List<SavingsAccountSummary> = emptyList(),
    val recentTransactions: List<SavingsTransactionEntity> = emptyList(),
    val currencyCode: String = "BDT"
)

data class SavingsTxFormState(
    val accountId: Long = 0L,
    val isWithdrawal: Boolean = false,
    val amountText: String = "",
    val description: String = "",
    val dateEpochDay: Long = DateUtils.todayEpochDay(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class SavingsViewModel @Inject constructor(
    private val savingsRepository: SavingsRepository,
    budgetRepository: BudgetRepository,
    preferencesDataStore: UserPreferencesDataStore
) : ViewModel() {

    val uiState: StateFlow<SavingsUiState> = combine(
        savingsRepository.observeTotalSavingsBalance(),
        savingsRepository.observeAccountSummaries(),
        savingsRepository.observeAllTransactions(),
        budgetRepository.observeActiveCycle(),
        preferencesDataStore.preferences
    ) { total, accounts, txs, activeCycle, prefs ->
        val weekAlloc = activeCycle?.savingsAllocationMinor ?: 0L
        val extra = txs
            .filter { it.type == SavingsTransactionType.DEPOSIT || it.type == SavingsTransactionType.ROLLOVER }
            .sumOf { it.amountMinor }

        SavingsUiState(
            totalSavingsMinor = total,
            currentWeekAllocationMinor = weekAlloc,
            extraSavingsMinor = extra,
            accounts = accounts,
            recentTransactions = txs.take(20),
            currencyCode = prefs.currencyCode
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SavingsUiState())

    private val _txForm = MutableStateFlow(SavingsTxFormState())
    val txForm: StateFlow<SavingsTxFormState> = _txForm.asStateFlow()

    fun observeGoal(accountId: Long) = savingsRepository.observeAccountSummary(accountId)

    fun observeGoalTransactions(accountId: Long) = savingsRepository.observeTransactionsForAccount(accountId)

    fun createGoal(name: String, targetText: String, iconKey: String, onDone: () -> Unit) {
        val targetMinor = CurrencyFormatter.parseToMinorUnits(targetText) ?: 0L
        if (name.isBlank() || targetMinor <= 0L) return
        viewModelScope.launch {
            savingsRepository.createGoal(name, targetMinor, iconKey)
            onDone()
        }
    }

    fun updateGoalTarget(
        account: SavingsAccountSummary,
        newName: String,
        newTargetText: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (newName.isBlank()) {
            onError("Goal name cannot be empty.")
            return
        }
        val targetMinor = CurrencyFormatter.parseToMinorUnits(newTargetText)
        if (targetMinor == null || targetMinor <= 0L) {
            onError("Target amount must be greater than zero.")
            return
        }
        viewModelScope.launch {
            savingsRepository.updateGoal(
                SavingsAccountEntity(
                    id = account.id,
                    name = newName.trim(),
                    targetAmountMinor = targetMinor,
                    iconKey = account.iconKey,
                    createdAtEpochMs = account.createdAtEpochMs
                )
            )
            onSuccess()
        }
    }

    fun initTxForm(accountId: Long, isWithdrawal: Boolean) {
        _txForm.value = SavingsTxFormState(accountId = accountId, isWithdrawal = isWithdrawal)
    }

    fun updateTxAmount(v: String) = _txForm.update { it.copy(amountText = v, errorMessage = null) }
    fun updateTxDescription(v: String) = _txForm.update { it.copy(description = v) }
    fun updateTxIsWithdrawal(w: Boolean) = _txForm.update { it.copy(isWithdrawal = w, errorMessage = null) }
    fun updateTxDate(epochDay: Long) = _txForm.update { it.copy(dateEpochDay = epochDay) }

    fun deleteGoal(
        accountId: Long,
        onDone: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            savingsRepository.deleteGoal(accountId)
                .onSuccess { onDone() }
                .onFailure { err -> onError(err.message ?: "Could not delete savings goal.") }
        }
    }

    fun deleteSavingsTransaction(
        transactionId: Long,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            savingsRepository.deleteTransaction(transactionId)
                .onFailure { err -> onError(err.message ?: "Could not delete savings entry.") }
        }
    }

    fun submitSavingsTransaction(onSuccess: () -> Unit) {
        val state = _txForm.value
        val amountMinor = CurrencyFormatter.parseToMinorUnits(state.amountText)
        if (amountMinor == null || amountMinor <= 0L) {
            _txForm.update { it.copy(errorMessage = "Enter a valid amount greater than zero.") }
            return
        }

        viewModelScope.launch {
            _txForm.update { it.copy(isSaving = true, errorMessage = null) }
            val result = savingsRepository.recordSavingsTransaction(
                accountId = state.accountId,
                amountMinor = amountMinor,
                type = if (state.isWithdrawal) SavingsTransactionType.WITHDRAWAL else SavingsTransactionType.DEPOSIT,
                dateEpochDay = state.dateEpochDay,
                description = state.description.ifBlank {
                    if (state.isWithdrawal) "Savings withdrawal" else "Manual savings deposit"
                }
            )
            _txForm.update { it.copy(isSaving = false) }
            result.onSuccess {
                _txForm.value = SavingsTxFormState()
                onSuccess()
            }.onFailure { err ->
                _txForm.update { it.copy(errorMessage = err.message ?: "Transaction failed") }
            }
        }
    }
}
