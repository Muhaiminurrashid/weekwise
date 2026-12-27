package com.weekwise.app.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.IncomeAllocation
import com.weekwise.app.data.entity.IncomeSourceEntity
import com.weekwise.app.data.entity.SavingsAccountSummary
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.entity.TransactionWithCategory
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.data.repository.CategoryRepository
import com.weekwise.app.data.repository.SavingsRepository
import com.weekwise.app.data.repository.TransactionRepository
import com.weekwise.app.domain.calculation.FinancialCalculator
import com.weekwise.app.domain.usecase.RecordExpenseUseCase
import com.weekwise.app.domain.usecase.RecordIncomeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class TransactionSortOrder(val label: String) {
    NEWEST("Newest"),
    HIGHEST_AMOUNT("Highest")
}

data class TransactionHistoryFilter(
    val searchQuery: String = "",
    val typeFilter: TransactionType? = null,
    val categoryIdFilter: Long? = null,
    val startDateEpochDay: Long? = null,
    val endDateEpochDay: Long? = null,
    val sortOrder: TransactionSortOrder = TransactionSortOrder.NEWEST
)

data class TransactionHistoryUiState(
    val transactions: List<TransactionWithCategory> = emptyList(),
    val groupedByDate: Map<Long, List<TransactionWithCategory>> = emptyMap(),
    val filteredExpenseMinor: Long = 0L,
    val filteredIncomeMinor: Long = 0L,
    val categories: List<CategoryEntity> = emptyList(),
    val filter: TransactionHistoryFilter = TransactionHistoryFilter(),
    val currencyCode: String = "BDT"
)

data class ExpenseFormState(
    val transactionId: Long? = null,
    val selectedCycleId: Long? = null,
    val amountText: String = "",
    val selectedCategoryId: Long? = null,
    val title: String = "",
    val description: String = "",
    val dateEpochDay: Long = DateUtils.todayEpochDay(),
    val paymentMethod: String = "Cash",
    val notes: String = "",
    val isSaving: Boolean = false,
    val showOverspendWarning: Boolean = false,
    val overspendAmountFormatted: String = "",
    val errorMessage: String? = null
)

data class IncomeFormState(
    val transactionId: Long? = null,
    val selectedCycleId: Long? = null,
    val amountText: String = "",
    val selectedSourceName: String = "Freelance",
    val selectedCategoryId: Long? = null,
    val description: String = "",
    val dateEpochDay: Long = DateUtils.todayEpochDay(),
    val allocation: IncomeAllocation = IncomeAllocation.SPENDING,
    val splitSavingsText: String = "",
    val selectedSavingsAccountId: Long? = null,
    val notes: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(FlowPreview::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    private val categoryRepository: CategoryRepository,
    private val savingsRepository: SavingsRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val recordExpenseUseCase: RecordExpenseUseCase,
    private val recordIncomeUseCase: RecordIncomeUseCase
) : ViewModel() {

    private val _filter = MutableStateFlow(TransactionHistoryFilter())

    private val debouncedFilter = _filter
        .debounce { filter -> if (filter.searchQuery.isNotBlank()) 150L else 0L }

    val historyUiState: StateFlow<TransactionHistoryUiState> = combine(
        transactionRepository.observeAll(),
        categoryRepository.observeAllCategories(),
        debouncedFilter,
        preferencesDataStore.preferences
    ) { allTxs, categories, filter, prefs ->
        val filtered = allTxs.filter { item ->
            val tx = item.transaction
            val matchesQuery = filter.searchQuery.isBlank() ||
                tx.title.contains(filter.searchQuery, ignoreCase = true) ||
                tx.description.contains(filter.searchQuery, ignoreCase = true) ||
                item.category.name.contains(filter.searchQuery, ignoreCase = true)
            val matchesType = filter.typeFilter == null || tx.type == filter.typeFilter
            val matchesCat = filter.categoryIdFilter == null || tx.categoryId == filter.categoryIdFilter
            val matchesStart = filter.startDateEpochDay == null || tx.transactionDateEpochDay >= filter.startDateEpochDay
            val matchesEnd = filter.endDateEpochDay == null || tx.transactionDateEpochDay <= filter.endDateEpochDay
            matchesQuery && matchesType && matchesCat && matchesStart && matchesEnd
        }
        val sorted = when (filter.sortOrder) {
            TransactionSortOrder.NEWEST -> filtered
            TransactionSortOrder.HIGHEST_AMOUNT -> filtered.sortedByDescending { it.transaction.amountMinor }
        }
        var exp = 0L
        var inc = 0L
        sorted.forEach { item ->
            if (item.transaction.type == TransactionType.EXPENSE) exp += item.transaction.amountMinor
            else inc += item.transaction.amountMinor
        }
        TransactionHistoryUiState(
            transactions = sorted,
            groupedByDate = sorted.groupBy { it.transaction.transactionDateEpochDay },
            filteredExpenseMinor = exp,
            filteredIncomeMinor = inc,
            categories = categories,
            filter = filter,
            currencyCode = prefs.currencyCode
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionHistoryUiState())

    val expenseCategories: StateFlow<List<CategoryEntity>> =
        categoryRepository.observeCategoriesByType(TransactionType.EXPENSE)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val incomeCategories: StateFlow<List<CategoryEntity>> =
        categoryRepository.observeCategoriesByType(TransactionType.INCOME)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val incomeSources: StateFlow<List<IncomeSourceEntity>> =
        categoryRepository.observeIncomeSources()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savingsAccounts: StateFlow<List<SavingsAccountSummary>> =
        savingsRepository.observeAccountSummaries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cycles: StateFlow<List<BudgetCycleEntity>> =
        budgetRepository.observeAllCycles()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencyCode: StateFlow<String> = preferencesDataStore.preferences
        .map { it.currencyCode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "BDT")

    private val _expenseForm = MutableStateFlow(ExpenseFormState())
    val expenseForm: StateFlow<ExpenseFormState> = _expenseForm.asStateFlow()

    private val _incomeForm = MutableStateFlow(IncomeFormState())
    val incomeForm: StateFlow<IncomeFormState> = _incomeForm.asStateFlow()

    fun updateSearchQuery(query: String) = _filter.update { it.copy(searchQuery = query) }
    fun updateTypeFilter(type: TransactionType?) = _filter.update { it.copy(typeFilter = type) }
    fun updateCategoryFilter(catId: Long?) = _filter.update { it.copy(categoryIdFilter = catId) }
    fun updateSortOrder(order: TransactionSortOrder) = _filter.update { it.copy(sortOrder = order) }
    fun updateDateRange(startEpochDay: Long?, endEpochDay: Long?) =
        _filter.update { it.copy(startDateEpochDay = startEpochDay, endDateEpochDay = endEpochDay) }
    fun clearFilters() {
        _filter.value = TransactionHistoryFilter()
    }

    fun loadExpenseForEdit(transactionId: Long?) {
        if (transactionId == null || transactionId <= 0L) {
            _expenseForm.value = ExpenseFormState()
            return
        }
        viewModelScope.launch {
            val tx = transactionRepository.getById(transactionId) ?: return@launch
            _expenseForm.value = ExpenseFormState(
                transactionId = tx.id,
                selectedCycleId = tx.budgetCycleId,
                amountText = CurrencyFormatter.minorToEditableString(tx.amountMinor),
                selectedCategoryId = tx.categoryId,
                title = tx.title,
                description = tx.description,
                dateEpochDay = tx.transactionDateEpochDay,
                paymentMethod = tx.paymentMethod.ifBlank { "Cash" },
                notes = tx.notes
            )
        }
    }

    fun updateExpenseCycle(cycleId: Long) = _expenseForm.update { it.copy(selectedCycleId = cycleId) }

    fun updateExpenseAmount(v: String) = _expenseForm.update { it.copy(amountText = v, errorMessage = null) }
    fun updateExpenseCategory(id: Long) = _expenseForm.update { it.copy(selectedCategoryId = id, errorMessage = null) }
    fun updateExpenseTitle(v: String) = _expenseForm.update { it.copy(title = v, errorMessage = null) }
    fun updateExpenseDescription(v: String) = _expenseForm.update { it.copy(description = v, errorMessage = null) }
    fun updateExpenseDate(epochDay: Long) = _expenseForm.update { it.copy(dateEpochDay = epochDay, errorMessage = null) }
    fun updateExpensePaymentMethod(v: String) = _expenseForm.update { it.copy(paymentMethod = v) }
    fun updateExpenseNotes(v: String) = _expenseForm.update { it.copy(notes = v) }
    fun dismissOverspendWarning() = _expenseForm.update { it.copy(showOverspendWarning = false) }

    fun submitExpense(forceConfirmOverspend: Boolean = false, onSuccess: () -> Unit) {
        val state = _expenseForm.value
        val amountMinor = CurrencyFormatter.parseToMinorUnits(state.amountText)
        if (amountMinor == null || amountMinor <= 0L) {
            _expenseForm.update { it.copy(errorMessage = "Enter a valid amount greater than zero.") }
            return
        }
        val categoryId = state.selectedCategoryId ?: expenseCategories.value.firstOrNull()?.id
        if (categoryId == null) {
            _expenseForm.update { it.copy(errorMessage = "Please select a category.") }
            return
        }

        viewModelScope.launch {
            val targetCycle = state.selectedCycleId?.let { budgetRepository.getCycleById(it) }
                ?: budgetRepository.getActiveCycle()
                ?: cycles.value.firstOrNull()
            if (targetCycle == null) {
                _expenseForm.update { it.copy(errorMessage = "No budget cycle found. Create a cycle first.") }
                return@launch
            }

            if (!forceConfirmOverspend) {
                val txs = transactionRepository.getByCycle(targetCycle.id)
                val existingAmount = if (state.transactionId != null) {
                    txs.firstOrNull { it.transaction.id == state.transactionId }?.transaction?.amountMinor ?: 0L
                } else 0L
                val metrics = FinancialCalculator.calculateCycleMetrics(targetCycle, txs)
                val effectiveRemaining = metrics.remainingSpendingBudgetMinor + existingAmount
                if (amountMinor > effectiveRemaining) {
                    val code = preferencesDataStore.preferences.first().currencyCode
                    _expenseForm.update {
                        it.copy(
                            showOverspendWarning = true,
                            overspendAmountFormatted = CurrencyFormatter.format(effectiveRemaining, code)
                        )
                    }
                    return@launch
                }
            }

            _expenseForm.update { it.copy(isSaving = true, showOverspendWarning = false, errorMessage = null) }
            val result = recordExpenseUseCase.saveExpense(
                existingTransactionId = state.transactionId,
                cycleId = targetCycle.id,
                amountMinor = amountMinor,
                categoryId = categoryId,
                title = state.title,
                description = state.description,
                dateEpochDay = state.dateEpochDay,
                paymentMethod = state.paymentMethod,
                notes = state.notes
            )
            _expenseForm.update { it.copy(isSaving = false) }
            result.onSuccess {
                _expenseForm.value = ExpenseFormState()
                onSuccess()
            }.onFailure { err ->
                _expenseForm.update { it.copy(errorMessage = err.message ?: "Could not save expense") }
            }
        }
    }

    fun observeTransactionDetails(transactionId: Long) = transactionRepository.observeById(transactionId)

    fun deleteTransaction(
        transactionId: Long,
        onDeleted: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val tx = transactionRepository.getById(transactionId)
            if (tx?.type == TransactionType.INCOME) {
                recordIncomeUseCase.deleteIncome(transactionId)
                    .onSuccess { onDeleted() }
                    .onFailure { err -> onError(err.message ?: "Could not delete income transaction.") }
            } else {
                recordExpenseUseCase.deleteExpense(transactionId)
                onDeleted()
            }
        }
    }

    fun deleteExpenseWithUndo(
        transactionId: Long,
        onDeleted: (com.weekwise.app.data.entity.TransactionEntity) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val existing = transactionRepository.getById(transactionId)
            if (existing == null || existing.type != TransactionType.EXPENSE) {
                onError("Only expenses can be swipe-deleted.")
                return@launch
            }
            recordExpenseUseCase.deleteExpense(transactionId)
                .onSuccess { onDeleted(existing) }
                .onFailure { err -> onError(err.message ?: "Could not delete expense.") }
        }
    }

    fun restoreDeletedExpense(tx: com.weekwise.app.data.entity.TransactionEntity) {
        viewModelScope.launch {
            recordExpenseUseCase.saveExpense(
                cycleId = tx.budgetCycleId,
                amountMinor = tx.amountMinor,
                categoryId = tx.categoryId,
                title = tx.title,
                description = tx.description,
                dateEpochDay = tx.transactionDateEpochDay,
                paymentMethod = tx.paymentMethod,
                notes = tx.notes
            )
        }
    }

    fun duplicateTransaction(
        transactionId: Long,
        onDuplicated: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val tx = transactionRepository.getById(transactionId)
            if (tx == null) {
                onError("Transaction not found.")
                return@launch
            }
            val today = DateUtils.todayEpochDay()
            val result = if (tx.type == TransactionType.EXPENSE) {
                recordExpenseUseCase.saveExpense(
                    cycleId = tx.budgetCycleId,
                    amountMinor = tx.amountMinor,
                    categoryId = tx.categoryId,
                    title = tx.title,
                    description = tx.description,
                    dateEpochDay = today,
                    paymentMethod = tx.paymentMethod,
                    notes = tx.notes
                )
            } else {
                recordIncomeUseCase(
                    cycleId = tx.budgetCycleId,
                    amountMinor = tx.amountMinor,
                    categoryId = tx.categoryId,
                    sourceName = tx.title,
                    description = tx.description,
                    dateEpochDay = today,
                    allocation = tx.incomeAllocation ?: IncomeAllocation.SPENDING,
                    savingsPortionMinor = tx.incomeSavingsMinor,
                    targetSavingsAccountId = tx.targetSavingsAccountId,
                    notes = tx.notes
                )
            }
            result.onSuccess { onDuplicated() }
                .onFailure { err -> onError(err.message ?: "Could not duplicate transaction.") }
        }
    }

    // Income Form
    fun loadIncomeForEdit(transactionId: Long?) {
        if (transactionId == null || transactionId <= 0L) {
            _incomeForm.value = IncomeFormState()
            return
        }
        viewModelScope.launch {
            val tx = transactionRepository.getById(transactionId) ?: return@launch
            _incomeForm.value = IncomeFormState(
                transactionId = tx.id,
                selectedCycleId = tx.budgetCycleId,
                amountText = CurrencyFormatter.minorToEditableString(tx.amountMinor),
                selectedSourceName = tx.title.ifBlank { "Additional Income" },
                selectedCategoryId = tx.categoryId,
                description = tx.description,
                dateEpochDay = tx.transactionDateEpochDay,
                allocation = tx.incomeAllocation ?: IncomeAllocation.SPENDING,
                splitSavingsText = if (tx.incomeAllocation == IncomeAllocation.SPLIT) {
                    CurrencyFormatter.minorToEditableString(tx.incomeSavingsMinor)
                } else "",
                selectedSavingsAccountId = tx.targetSavingsAccountId,
                notes = tx.notes
            )
        }
    }

    fun updateIncomeCycle(cycleId: Long) = _incomeForm.update { it.copy(selectedCycleId = cycleId) }
    fun updateIncomeAmount(v: String) = _incomeForm.update { it.copy(amountText = v, errorMessage = null) }
    fun updateIncomeSource(name: String) = _incomeForm.update { it.copy(selectedSourceName = name, errorMessage = null) }
    fun updateIncomeCategory(id: Long) = _incomeForm.update { it.copy(selectedCategoryId = id) }
    fun updateIncomeDescription(v: String) = _incomeForm.update { it.copy(description = v) }
    fun updateIncomeNotes(v: String) = _incomeForm.update { it.copy(notes = v) }
    fun updateIncomeDate(epochDay: Long) = _incomeForm.update { it.copy(dateEpochDay = epochDay) }
    fun updateIncomeAllocation(allocation: IncomeAllocation) = _incomeForm.update { it.copy(allocation = allocation, errorMessage = null) }
    fun updateSplitSavingsText(v: String) = _incomeForm.update { it.copy(splitSavingsText = v, errorMessage = null) }
    fun updateIncomeSavingsAccount(id: Long) = _incomeForm.update { it.copy(selectedSavingsAccountId = id) }

    fun submitIncome(onSuccess: () -> Unit) {
        val state = _incomeForm.value
        val amountMinor = CurrencyFormatter.parseToMinorUnits(state.amountText)
        if (amountMinor == null || amountMinor <= 0L) {
            _incomeForm.update { it.copy(errorMessage = "Enter a valid income amount greater than zero.") }
            return
        }
        val splitSavingsMinor = if (state.allocation == IncomeAllocation.SPLIT) {
            val parsed = if (state.splitSavingsText.isBlank()) 0L
            else CurrencyFormatter.parseToMinorUnits(state.splitSavingsText)
            if (parsed == null || parsed < 0L || parsed > amountMinor) {
                _incomeForm.update { it.copy(errorMessage = "Savings split must be between 0 and total income.") }
                return
            }
            parsed
        } else 0L

        val catId = state.selectedCategoryId ?: incomeCategories.value.firstOrNull()?.id
        if (catId == null) {
            _incomeForm.update { it.copy(errorMessage = "No income category available.") }
            return
        }

        viewModelScope.launch {
            val targetCycle = state.selectedCycleId?.let { budgetRepository.getCycleById(it) }
                ?: budgetRepository.getActiveCycle()
                ?: cycles.value.firstOrNull()
            if (targetCycle == null) {
                _incomeForm.update { it.copy(errorMessage = "No budget cycle found. Create a cycle first.") }
                return@launch
            }
            _incomeForm.update { it.copy(isSaving = true, errorMessage = null) }
            val result = recordIncomeUseCase(
                existingTransactionId = state.transactionId,
                cycleId = targetCycle.id,
                amountMinor = amountMinor,
                categoryId = catId,
                sourceName = state.selectedSourceName,
                description = state.description,
                dateEpochDay = state.dateEpochDay,
                allocation = state.allocation,
                savingsPortionMinor = splitSavingsMinor,
                targetSavingsAccountId = state.selectedSavingsAccountId ?: savingsAccounts.value.firstOrNull()?.id,
                notes = state.notes
            )
            _incomeForm.update { it.copy(isSaving = false) }
            result.onSuccess {
                _incomeForm.value = IncomeFormState()
                onSuccess()
            }.onFailure { err ->
                _incomeForm.update { it.copy(errorMessage = err.message ?: "Failed to record income") }
            }
        }
    }
}
