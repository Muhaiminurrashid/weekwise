package com.weekwise.app.domain.usecase

import androidx.room.withTransaction
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.SavingsDao
import com.weekwise.app.data.dao.TransactionDao
import com.weekwise.app.data.database.WeekWiseDatabase
import com.weekwise.app.data.entity.IncomeAllocation
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.data.entity.TransactionEntity
import com.weekwise.app.data.entity.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordIncomeUseCase @Inject constructor(
    private val database: WeekWiseDatabase,
    private val budgetCycleDao: BudgetCycleDao,
    private val transactionDao: TransactionDao,
    private val savingsDao: SavingsDao
) {
    suspend operator fun invoke(
        cycleId: Long,
        amountMinor: Long,
        categoryId: Long,
        sourceName: String,
        description: String,
        dateEpochDay: Long,
        allocation: IncomeAllocation,
        savingsPortionMinor: Long = 0L,
        targetSavingsAccountId: Long? = null
    ): Result<Long> = database.withTransaction {
        if (amountMinor <= 0L) {
            return@withTransaction Result.failure(IllegalArgumentException("Income amount must be greater than zero"))
        }
        val cycle = budgetCycleDao.getCycleById(cycleId)
            ?: return@withTransaction Result.failure(IllegalStateException("Active budget cycle not found"))

        val (toSpending, toSavings) = when (allocation) {
            IncomeAllocation.SPENDING -> amountMinor to 0L
            IncomeAllocation.SAVINGS -> 0L to amountMinor
            IncomeAllocation.SPLIT -> {
                val clampedSavings = savingsPortionMinor.coerceIn(0L, amountMinor)
                (amountMinor - clampedSavings) to clampedSavings
            }
        }

        val now = DateUtils.nowEpochMs()
        val txId = transactionDao.insert(
            TransactionEntity(
                budgetCycleId = cycleId,
                amountMinor = amountMinor,
                type = TransactionType.INCOME,
                categoryId = categoryId,
                title = sourceName.ifBlank { "Additional Income" },
                description = description.trim(),
                transactionDateEpochDay = dateEpochDay,
                paymentMethod = "",
                notes = "",
                incomeAllocation = allocation,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )

        budgetCycleDao.update(
            cycle.copy(
                totalIncomeMinor = cycle.totalIncomeMinor + amountMinor,
                extraBudgetAllocationMinor = cycle.extraBudgetAllocationMinor + toSpending,
                savingsAllocationMinor = cycle.savingsAllocationMinor + toSavings
            )
        )

        if (toSavings > 0L) {
            val accountId = targetSavingsAccountId ?: savingsDao.getPrimaryAccount()?.id
            if (accountId != null) {
                savingsDao.insertTransaction(
                    SavingsTransactionEntity(
                        savingsAccountId = accountId,
                        amountMinor = toSavings,
                        type = SavingsTransactionType.DEPOSIT,
                        dateEpochDay = dateEpochDay,
                        description = "From income: ${sourceName.ifBlank { "Additional Income" }}",
                        budgetCycleId = cycleId,
                        createdAtEpochMs = now
                    )
                )
            }
        }

        Result.success(txId)
    }
}
