package com.weekwise.app.data.repository

import androidx.room.withTransaction
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.SavingsDao
import com.weekwise.app.data.dao.TransactionDao
import com.weekwise.app.data.database.WeekWiseDatabase
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.data.entity.IncomeAllocation
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.data.entity.TransactionType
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
        budgetCycleDao.completeOtherActiveCycles(cycleId)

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

        val (_, _, extraSpendingTotal) = computeExtraIncomeTotals(cycleId)
        val baseSpending = FinancialCalculator.calculateInitialSpendingBudget(
            totalIncomeMinor = cycle.totalIncomeMinor,
            savingsAllocationMinor = newSavingsAllocationMinor
        )
        if (baseSpending < extraSpendingTotal) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Remaining spending budget cannot cover recorded extra spending income.")
            )
        }

        val syncResult = syncCycleSavingsDelta(cycleId, delta, requireFullWithdrawal = true)
        if (syncResult.isFailure) {
            return@withTransaction syncResult
        }

        val newInitialSpending = baseSpending - extraSpendingTotal
        budgetCycleDao.update(
            cycle.copy(
                savingsAllocationMinor = newSavingsAllocationMinor,
                initialSpendingBudgetMinor = newInitialSpending,
                extraBudgetAllocationMinor = extraSpendingTotal
            )
        )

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
            if (cycle.status == CycleStatus.COMPLETED) {
                return@withTransaction Result.failure(
                    IllegalStateException("Completed budget cycles cannot be reactivated because rollover funds have already been finalized. Start a new cycle instead.")
                )
            }
            val currentActive = budgetCycleDao.getActiveCycle()
            if (currentActive != null && currentActive.id != cycleId) {
                return@withTransaction Result.failure(
                    IllegalStateException("Another budget cycle is already active. Use Start New Cycle to close it with rollover handling.")
                )
            }
        } else if (cycle.status == CycleStatus.ACTIVE && status == CycleStatus.COMPLETED) {
            if (budgetCycleDao.countActiveCycles() <= 1) {
                return@withTransaction Result.failure(
                    IllegalStateException("Cannot complete the only active budget cycle directly. Use Start New Cycle to roll over into a new cycle.")
                )
            }
        }

        val (extraIncomeTotal, extraSavingsTotal, extraSpendingTotal) = computeExtraIncomeTotals(cycleId)

        if (totalIncomeMinor < extraIncomeTotal) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Total income cannot be less than recorded extra income transactions.")
            )
        }
        val baseSpending = FinancialCalculator.calculateInitialSpendingBudget(
            totalIncomeMinor = totalIncomeMinor,
            savingsAllocationMinor = savingsAllocationMinor
        )
        if (baseSpending < extraSpendingTotal) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Spending budget cannot be less than recorded extra spending income.")
            )
        }

        val delta = savingsAllocationMinor - cycle.savingsAllocationMinor
        val syncResult = syncCycleSavingsDelta(cycleId, delta, requireFullWithdrawal = true)
        if (syncResult.isFailure) {
            return@withTransaction syncResult
        }

        val newInitialSpending = baseSpending - extraSpendingTotal

        budgetCycleDao.update(
            cycle.copy(
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                totalIncomeMinor = totalIncomeMinor,
                savingsAllocationMinor = savingsAllocationMinor,
                initialSpendingBudgetMinor = newInitialSpending,
                carryForwardMinor = carryForwardMinor,
                extraBudgetAllocationMinor = extraSpendingTotal,
                status = status
            )
        )

        Result.success(Unit)
    }

    suspend fun setCycleActive(cycleId: Long): Result<Unit> = database.withTransaction {
        val cycle = budgetCycleDao.getCycleById(cycleId)
            ?: return@withTransaction Result.failure(IllegalStateException("Budget cycle not found"))
        if (cycle.status == CycleStatus.COMPLETED) {
            return@withTransaction Result.failure(
                IllegalStateException("Completed budget cycles cannot be reactivated because rollover funds have already been finalized.")
            )
        }
        val currentActive = budgetCycleDao.getActiveCycle()
        if (currentActive != null && currentActive.id != cycleId) {
            return@withTransaction Result.failure(
                IllegalStateException("Another budget cycle is already active. Complete it via Start New Cycle first.")
            )
        }
        budgetCycleDao.update(cycle.copy(status = CycleStatus.ACTIVE))
        Result.success(Unit)
    }

    suspend fun deleteCycle(cycleId: Long): Result<Unit> = database.withTransaction {
        val cycle = budgetCycleDao.getCycleById(cycleId)
            ?: return@withTransaction Result.failure(IllegalStateException("Budget cycle not found"))
        if (cycle.status == CycleStatus.ACTIVE) {
            return@withTransaction Result.failure(
                IllegalStateException("Cannot delete the active budget cycle. Start a new cycle to close it with rollover handling first.")
            )
        }
        savingsDao.unlinkCycleTransactions(cycleId)
        transactionDao.deleteByCycleId(cycleId)
        budgetCycleDao.deleteById(cycleId)
        Result.success(Unit)
    }

    private suspend fun computeExtraIncomeTotals(cycleId: Long): Triple<Long, Long, Long> {
        val incomeTxs = transactionDao.getByCycleAndType(cycleId, TransactionType.INCOME)
        val extraIncomeTotal = incomeTxs.sumOf { it.amountMinor }
        val extraSavingsTotal = incomeTxs.sumOf { tx ->
            when (tx.incomeAllocation) {
                IncomeAllocation.SAVINGS -> tx.amountMinor
                IncomeAllocation.SPLIT -> tx.incomeSavingsMinor
                else -> 0L
            }
        }
        val extraSpendingTotal = extraIncomeTotal - extraSavingsTotal
        return Triple(extraIncomeTotal, extraSavingsTotal, extraSpendingTotal)
    }

    private suspend fun syncCycleSavingsDelta(
        cycleId: Long,
        delta: Long,
        requireFullWithdrawal: Boolean
    ): Result<Unit> {
        if (delta == 0L) return Result.success(Unit)
        val cyclePositiveTxs = savingsDao.getPositiveTransactionsForCycle(cycleId)
        val primaryAccount = savingsDao.getPrimaryAccount()
        val cycleAccountIds = cyclePositiveTxs.map { it.savingsAccountId }.distinct()
        val targetAccountIds = when {
            cycleAccountIds.isNotEmpty() -> cycleAccountIds
            primaryAccount != null -> listOf(primaryAccount.id)
            else -> return Result.failure(
                IllegalStateException("No savings goal available to sync savings allocation.")
            )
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
            val neededReduction = -delta
            val balancesByAccount = targetAccountIds.associateWith {
                savingsDao.getAccountBalance(it).coerceAtLeast(0L)
            }
            if (requireFullWithdrawal) {
                val totalAvailable = balancesByAccount.values.sum()
                if (totalAvailable < neededReduction) {
                    return Result.failure(
                        IllegalStateException("Insufficient savings balance to reduce cycle savings allocation.")
                    )
                }
            }
            var remainingReduction = neededReduction
            for (accountId in targetAccountIds) {
                if (remainingReduction <= 0L) break
                val availableBalance = balancesByAccount[accountId] ?: 0L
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
        return Result.success(Unit)
    }
}
