package com.weekwise.app.domain.usecase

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
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.domain.calculation.FinancialCalculator
import com.weekwise.app.domain.model.RolloverOption
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

@Singleton
class CycleRolloverUseCase @Inject constructor(
    private val database: WeekWiseDatabase,
    private val budgetCycleDao: BudgetCycleDao,
    private val transactionDao: TransactionDao,
    private val savingsDao: SavingsDao
) {
    suspend operator fun invoke(
        previousCycleId: Long?,
        rolloverOption: RolloverOption,
        targetSavingsAccountId: Long?,
        newStartDateEpochDay: Long,
        durationDays: Int,
        newIncomeMinor: Long,
        newSavingsAllocationMinor: Long
    ): Long = database.withTransaction {
        require(durationDays in 1..365) { "Cycle duration must be between 1 and 365 days" }
        require(newIncomeMinor >= 0L) { "Cycle income cannot be negative" }
        require(newSavingsAllocationMinor in 0L..newIncomeMinor) {
            "Savings allocation must be between 0 and total income"
        }

        val now = DateUtils.nowEpochMs()
        var carryForwardMinor = 0L

        if (previousCycleId != null) {
            val prevCycle = budgetCycleDao.getCycleById(previousCycleId)
            if (prevCycle != null) {
                val prevExpenses = transactionDao.sumByCycleAndType(prevCycle.id, TransactionType.EXPENSE)
                val prevAvailable = max(
                    0L,
                    prevCycle.initialSpendingBudgetMinor +
                        prevCycle.carryForwardMinor +
                        prevCycle.extraBudgetAllocationMinor
                )
                val leftover = max(0L, prevAvailable - prevExpenses)

                when (rolloverOption) {
                    RolloverOption.CARRY_FORWARD -> {
                        carryForwardMinor = leftover
                    }
                    RolloverOption.ADD_TO_SAVINGS -> {
                        if (leftover > 0L) {
                            val accountId = targetSavingsAccountId ?: savingsDao.getPrimaryAccount()?.id
                                ?: throw IllegalStateException("No savings goal available to receive leftover rollover.")
                            savingsDao.insertTransaction(
                                SavingsTransactionEntity(
                                    savingsAccountId = accountId,
                                    amountMinor = leftover,
                                    type = SavingsTransactionType.ROLLOVER,
                                    dateEpochDay = newStartDateEpochDay,
                                    description = "Leftover rolled into savings from previous week",
                                    budgetCycleId = prevCycle.id,
                                    createdAtEpochMs = now
                                )
                            )
                        }
                    }
                    RolloverOption.KEEP_SEPARATE -> {
                        // Leftover is intentionally kept outside next week's spending budget
                        carryForwardMinor = 0L
                    }
                }

                budgetCycleDao.updateStatus(prevCycle.id, CycleStatus.COMPLETED)
            }
        }

        val endDate = newStartDateEpochDay + (durationDays.coerceAtLeast(1) - 1)
        val initialSpending = FinancialCalculator.calculateInitialSpendingBudget(
            totalIncomeMinor = newIncomeMinor,
            savingsAllocationMinor = newSavingsAllocationMinor
        )

        val newCycleId = budgetCycleDao.insert(
            BudgetCycleEntity(
                startDateEpochDay = newStartDateEpochDay,
                endDateEpochDay = endDate,
                totalIncomeMinor = newIncomeMinor,
                savingsAllocationMinor = newSavingsAllocationMinor,
                initialSpendingBudgetMinor = initialSpending,
                carryForwardMinor = carryForwardMinor,
                extraBudgetAllocationMinor = 0L,
                status = CycleStatus.ACTIVE,
                createdAtEpochMs = now
            )
        )
        budgetCycleDao.completeOtherActiveCycles(newCycleId)

        if (newSavingsAllocationMinor > 0L) {
            val accountId = targetSavingsAccountId ?: savingsDao.getPrimaryAccount()?.id
                ?: throw IllegalStateException("No savings goal available for weekly savings allocation.")
            savingsDao.insertTransaction(
                SavingsTransactionEntity(
                    savingsAccountId = accountId,
                    amountMinor = newSavingsAllocationMinor,
                    type = SavingsTransactionType.ALLOCATION,
                    dateEpochDay = newStartDateEpochDay,
                    description = "Weekly savings allocation",
                    budgetCycleId = newCycleId,
                    createdAtEpochMs = now
                )
            )
        }

        newCycleId
    }
}
