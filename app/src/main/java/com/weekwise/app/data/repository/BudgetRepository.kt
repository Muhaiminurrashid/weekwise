package com.weekwise.app.data.repository

import androidx.room.withTransaction
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.SavingsDao
import com.weekwise.app.data.dao.TransactionDao
import com.weekwise.app.data.database.WeekWiseDatabase
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.domain.calculation.FinancialCalculator
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepository @Inject constructor(
    private val database: WeekWiseDatabase,
    private val budgetCycleDao: BudgetCycleDao,
    private val savingsDao: SavingsDao,
    private val transactionDao: TransactionDao
) {
    fun observeActiveCycle(): Flow<BudgetCycleEntity?> = budgetCycleDao.observeActiveCycle()

    fun observeAllCycles(): Flow<List<BudgetCycleEntity>> = budgetCycleDao.observeAllCycles()

    suspend fun getActiveCycle(): BudgetCycleEntity? = budgetCycleDao.getActiveCycle()

    suspend fun getAllCycles(): List<BudgetCycleEntity> = budgetCycleDao.getAllCycles()

    suspend fun getCycleById(id: Long): BudgetCycleEntity? = budgetCycleDao.getCycleById(id)

    suspend fun createInitialCycle(
        startDateEpochDay: Long,
        durationDays: Int,
        totalIncomeMinor: Long,
        savingsAllocationMinor: Long
    ): Long = database.withTransaction {
        val now = DateUtils.nowEpochMs()
        val endDate = startDateEpochDay + (durationDays.coerceAtLeast(1) - 1)
        val initialSpending = FinancialCalculator.calculateInitialSpendingBudget(
            totalIncomeMinor = totalIncomeMinor,
            savingsAllocationMinor = savingsAllocationMinor
        )
        val cycleId = budgetCycleDao.insert(
            BudgetCycleEntity(
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDate,
                totalIncomeMinor = totalIncomeMinor,
                savingsAllocationMinor = savingsAllocationMinor,
                initialSpendingBudgetMinor = initialSpending,
                status = CycleStatus.ACTIVE,
                createdAtEpochMs = now
            )
        )

        if (savingsAllocationMinor > 0L) {
            val primaryAccount = savingsDao.getPrimaryAccount()
            if (primaryAccount != null) {
                savingsDao.insertTransaction(
                    SavingsTransactionEntity(
                        savingsAccountId = primaryAccount.id,
                        amountMinor = savingsAllocationMinor,
                        type = SavingsTransactionType.ALLOCATION,
                        dateEpochDay = startDateEpochDay,
                        description = "Weekly savings allocation",
                        budgetCycleId = cycleId,
                        createdAtEpochMs = now
                    )
                )
            }
        }
        cycleId
    }

    suspend fun updateCycleSavingsAllocation(
        cycleId: Long,
        newSavingsAllocationMinor: Long
    ): Result<Unit> = database.withTransaction {
        // Validate all failure conditions before any writes so nothing needs rollback.
        if (newSavingsAllocationMinor < 0L) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Savings amount cannot be negative")
            )
        }
        val cycle = budgetCycleDao.getCycleById(cycleId)
            ?: return@withTransaction Result.failure(
                IllegalStateException("Active budget cycle not found")
            )
        if (cycle.status != CycleStatus.ACTIVE) {
            return@withTransaction Result.failure(
                IllegalStateException("Only the active budget cycle can be edited")
            )
        }
        if (newSavingsAllocationMinor > cycle.totalIncomeMinor) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Savings cannot exceed total cycle income")
            )
        }

        val delta = newSavingsAllocationMinor - cycle.savingsAllocationMinor
        if (delta == 0L) {
            return@withTransaction Result.success(Unit)
        }

        val cyclePositiveTxs = savingsDao.getPositiveTransactionsForCycle(cycleId)
        val primaryAccount = savingsDao.getPrimaryAccount()
        if (cyclePositiveTxs.isEmpty() && primaryAccount == null) {
            return@withTransaction Result.failure(
                IllegalStateException("No savings account available")
            )
        }

        // Recalculated initial spending includes all cycle income (base + any added income),
        // so extraBudgetAllocationMinor must be reset to 0L to avoid double-counting income.
        // carryForwardMinor is preserved unchanged.
        val newInitialSpending = FinancialCalculator.calculateInitialSpendingBudget(
            totalIncomeMinor = cycle.totalIncomeMinor,
            savingsAllocationMinor = newSavingsAllocationMinor
        )
        budgetCycleDao.update(
            cycle.copy(
                savingsAllocationMinor = newSavingsAllocationMinor,
                initialSpendingBudgetMinor = newInitialSpending,
                extraBudgetAllocationMinor = 0L
            )
        )

        syncCycleSavingsDelta(cycleId, delta)
        Result.success(Unit)
    }

    /**
     * Full user-editable cycle update: dates, income/allowance, savings, carry-forward, and status.
     */
    suspend fun updateCycleDetails(
        cycleId: Long,
        startDateEpochDay: Long,
        endDateEpochDay: Long,
        totalIncomeMinor: Long,
        savingsAllocationMinor: Long,
        carryForwardMinor: Long,
        status: CycleStatus
    ): Result<Unit> = database.withTransaction {
        if (endDateEpochDay < startDateEpochDay) {
            return@withTransaction Result.failure(
                IllegalArgumentException("End date cannot be before start date")
            )
        }
        if (totalIncomeMinor < 0L || savingsAllocationMinor < 0L || carryForwardMinor < 0L) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Amounts cannot be negative")
            )
        }
        if (savingsAllocationMinor > totalIncomeMinor) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Savings allocation cannot exceed total income")
            )
        }
        val cycle = budgetCycleDao.getCycleById(cycleId)
            ?: return@withTransaction Result.failure(IllegalStateException("Budget cycle not found"))

        if (status == CycleStatus.ACTIVE) {
            budgetCycleDao.completeOtherActiveCycles(cycleId)
        }

        val delta = savingsAllocationMinor - cycle.savingsAllocationMinor
        val newInitialSpending = FinancialCalculator.calculateInitialSpendingBudget(
            totalIncomeMinor = totalIncomeMinor,
            savingsAllocationMinor = savingsAllocationMinor
        )

        budgetCycleDao.update(
            cycle.copy(
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                totalIncomeMinor = totalIncomeMinor,
                savingsAllocationMinor = savingsAllocationMinor,
                initialSpendingBudgetMinor = newInitialSpending,
                carryForwardMinor = carryForwardMinor,
                extraBudgetAllocationMinor = 0L,
                status = status
            )
        )

        if (delta != 0L) {
            syncCycleSavingsDelta(cycleId, delta)
        }

        Result.success(Unit)
    }

    suspend fun setCycleActive(cycleId: Long): Result<Unit> = database.withTransaction {
        val cycle = budgetCycleDao.getCycleById(cycleId)
            ?: return@withTransaction Result.failure(IllegalStateException("Budget cycle not found"))
        budgetCycleDao.completeOtherActiveCycles(cycleId)
        budgetCycleDao.update(cycle.copy(status = CycleStatus.ACTIVE))
        Result.success(Unit)
    }

    suspend fun deleteCycle(cycleId: Long) = database.withTransaction {
        transactionDao.deleteByCycleId(cycleId)
        savingsDao.deleteTransactionsByCycleId(cycleId)
        budgetCycleDao.deleteById(cycleId)
    }

    private suspend fun syncCycleSavingsDelta(cycleId: Long, delta: Long) {
        if (delta == 0L) return
        val cyclePositiveTxs = savingsDao.getPositiveTransactionsForCycle(cycleId)
        val primaryAccount = savingsDao.getPrimaryAccount()
        val cycleAccountIds = cyclePositiveTxs.map { it.savingsAccountId }.distinct()
        val targetAccountIds = when {
            cycleAccountIds.isNotEmpty() -> cycleAccountIds
            primaryAccount != null -> listOf(primaryAccount.id)
            else -> return
        }
        val now = DateUtils.nowEpochMs()
        if (delta > 0L) {
            savingsDao.insertTransaction(
                SavingsTransactionEntity(
                    savingsAccountId = targetAccountIds.first(),
                    amountMinor = delta,
                    type = SavingsTransactionType.ALLOCATION,
                    dateEpochDay = DateUtils.todayEpochDay(),
                    description = "Weekly savings adjustment",
                    budgetCycleId = cycleId,
                    createdAtEpochMs = now
                )
            )
        } else {
            var remainingReduction = -delta
            for (accountId in targetAccountIds) {
                if (remainingReduction <= 0L) break
                val availableBalance = savingsDao.getAccountBalance(accountId)
                val withdrawAmount = minOf(remainingReduction, availableBalance).coerceAtLeast(0L)
                if (withdrawAmount > 0L) {
                    savingsDao.insertTransaction(
                        SavingsTransactionEntity(
                            savingsAccountId = accountId,
                            amountMinor = withdrawAmount,
                            type = SavingsTransactionType.WITHDRAWAL,
                            dateEpochDay = DateUtils.todayEpochDay(),
                            description = "Weekly savings adjustment",
                            budgetCycleId = cycleId,
                            createdAtEpochMs = now
                        )
                    )
                    remainingReduction -= withdrawAmount
                }
            }
        }
    }
}
