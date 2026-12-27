package com.weekwise.app.data.repository

import androidx.room.withTransaction
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.SavingsDao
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
    private val savingsDao: SavingsDao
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
        val cycleAccountIds = cyclePositiveTxs.map { it.savingsAccountId }.distinct()

        val targetAccountIds = when {
            cycleAccountIds.isNotEmpty() -> cycleAccountIds
            primaryAccount != null -> listOf(primaryAccount.id)
            else -> return@withTransaction Result.failure(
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

        Result.success(Unit)
    }
}
