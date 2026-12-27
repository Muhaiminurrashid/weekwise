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
        existingTransactionId: Long? = null,
        cycleId: Long,
        amountMinor: Long,
        categoryId: Long,
        sourceName: String,
        description: String,
        dateEpochDay: Long,
        allocation: IncomeAllocation,
        savingsPortionMinor: Long = 0L,
        targetSavingsAccountId: Long? = null,
        notes: String = ""
    ): Result<Long> = database.withTransaction {
        if (amountMinor <= 0L) {
            return@withTransaction Result.failure(IllegalArgumentException("Income amount must be greater than zero"))
        }
        val cycle = budgetCycleDao.getCycleById(cycleId)
            ?: return@withTransaction Result.failure(IllegalStateException("Budget cycle not found"))

        val (toSpending, toSavings) = when (allocation) {
            IncomeAllocation.SPENDING -> amountMinor to 0L
            IncomeAllocation.SAVINGS -> 0L to amountMinor
            IncomeAllocation.SPLIT -> {
                if (savingsPortionMinor < 0L || savingsPortionMinor > amountMinor) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException("Savings split must be between 0 and total income")
                    )
                }
                (amountMinor - savingsPortionMinor) to savingsPortionMinor
            }
        }

        val resolvedAccountId: Long? = if (toSavings > 0L) {
            val candidateId = targetSavingsAccountId ?: savingsDao.getPrimaryAccount()?.id
                ?: return@withTransaction Result.failure(
                    IllegalStateException("No savings goal available. Create a savings goal first.")
                )
            if (savingsDao.getAccountById(candidateId) == null) {
                return@withTransaction Result.failure(
                    IllegalStateException("Selected savings goal was not found.")
                )
            }
            candidateId
        } else {
            null
        }

        val now = DateUtils.nowEpochMs()
        val displayTitle = sourceName.ifBlank { "Additional Income" }

        if (existingTransactionId != null && existingTransactionId > 0L) {
            val existing = transactionDao.getById(existingTransactionId)
                ?: return@withTransaction Result.failure(IllegalStateException("Income transaction not found"))
            if (existing.type != TransactionType.INCOME) {
                return@withTransaction Result.failure(IllegalStateException("Transaction is not an income entry"))
            }

            val oldCycle = budgetCycleDao.getCycleById(existing.budgetCycleId)
                ?: return@withTransaction Result.failure(IllegalStateException("Original budget cycle not found"))

            val linkedSavingsTx = savingsDao.getBySourceTransactionId(existingTransactionId)
            val oldToSavings = when (existing.incomeAllocation) {
                IncomeAllocation.SAVINGS -> existing.amountMinor
                IncomeAllocation.SPLIT -> existing.incomeSavingsMinor.takeIf { it > 0L }
                    ?: (linkedSavingsTx?.amountMinor ?: 0L)
                IncomeAllocation.SPENDING, null -> 0L
            }
            val oldToSpending = existing.amountMinor - oldToSavings

            if (oldCycle.totalIncomeMinor < existing.amountMinor ||
                oldCycle.extraBudgetAllocationMinor < oldToSpending ||
                oldCycle.savingsAllocationMinor < oldToSavings
            ) {
                return@withTransaction Result.failure(
                    IllegalStateException("Cycle totals are inconsistent with the existing income transaction")
                )
            }

            when {
                linkedSavingsTx != null && toSavings == 0L -> {
                    val balance = savingsDao.getAccountBalance(linkedSavingsTx.savingsAccountId)
                    if (balance - linkedSavingsTx.amountMinor < 0L) {
                        return@withTransaction Result.failure(
                            IllegalStateException("Cannot remove savings deposit: account balance would become negative.")
                        )
                    }
                    savingsDao.deleteTransactionById(linkedSavingsTx.id)
                }
                linkedSavingsTx != null && toSavings > 0L -> {
                    val newAccountId = checkNotNull(resolvedAccountId)
                    if (newAccountId == linkedSavingsTx.savingsAccountId) {
                        val delta = toSavings - linkedSavingsTx.amountMinor
                        if (delta < 0L && savingsDao.getAccountBalance(newAccountId) + delta < 0L) {
                            return@withTransaction Result.failure(
                                IllegalStateException("Cannot reduce savings deposit: account balance would become negative.")
                            )
                        }
                    } else {
                        if (savingsDao.getAccountBalance(linkedSavingsTx.savingsAccountId) - linkedSavingsTx.amountMinor < 0L) {
                            return@withTransaction Result.failure(
                                IllegalStateException("Cannot move savings deposit: original goal balance would become negative.")
                            )
                        }
                    }
                    savingsDao.updateTransaction(
                        linkedSavingsTx.copy(
                            savingsAccountId = newAccountId,
                            amountMinor = toSavings,
                            dateEpochDay = dateEpochDay,
                            description = "From income: $displayTitle",
                            budgetCycleId = cycleId
                        )
                    )
                }
                linkedSavingsTx == null && toSavings > 0L -> {
                    savingsDao.insertTransaction(
                        SavingsTransactionEntity(
                            savingsAccountId = checkNotNull(resolvedAccountId),
                            amountMinor = toSavings,
                            type = SavingsTransactionType.DEPOSIT,
                            dateEpochDay = dateEpochDay,
                            description = "From income: $displayTitle",
                            budgetCycleId = cycleId,
                            sourceTransactionId = existingTransactionId,
                            createdAtEpochMs = now
                        )
                    )
                }
            }

            budgetCycleDao.update(
                oldCycle.copy(
                    totalIncomeMinor = oldCycle.totalIncomeMinor - existing.amountMinor,
                    extraBudgetAllocationMinor = oldCycle.extraBudgetAllocationMinor - oldToSpending,
                    savingsAllocationMinor = oldCycle.savingsAllocationMinor - oldToSavings
                )
            )

            transactionDao.update(
                existing.copy(
                    budgetCycleId = cycleId,
                    amountMinor = amountMinor,
                    categoryId = categoryId,
                    title = displayTitle,
                    description = description.trim(),
                    transactionDateEpochDay = dateEpochDay,
                    notes = notes.trim(),
                    incomeAllocation = allocation,
                    incomeSavingsMinor = toSavings,
                    targetSavingsAccountId = resolvedAccountId,
                    updatedAtEpochMs = now
                )
            )

            val refreshedCycle = budgetCycleDao.getCycleById(cycleId) ?: cycle
            budgetCycleDao.update(
                refreshedCycle.copy(
                    totalIncomeMinor = refreshedCycle.totalIncomeMinor + amountMinor,
                    extraBudgetAllocationMinor = refreshedCycle.extraBudgetAllocationMinor + toSpending,
                    savingsAllocationMinor = refreshedCycle.savingsAllocationMinor + toSavings
                )
            )
            return@withTransaction Result.success(existingTransactionId)
        }

        val txId = transactionDao.insert(
            TransactionEntity(
                budgetCycleId = cycleId,
                amountMinor = amountMinor,
                type = TransactionType.INCOME,
                categoryId = categoryId,
                title = displayTitle,
                description = description.trim(),
                transactionDateEpochDay = dateEpochDay,
                paymentMethod = "",
                notes = notes.trim(),
                incomeAllocation = allocation,
                incomeSavingsMinor = toSavings,
                targetSavingsAccountId = resolvedAccountId,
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
            savingsDao.insertTransaction(
                SavingsTransactionEntity(
                    savingsAccountId = checkNotNull(resolvedAccountId),
                    amountMinor = toSavings,
                    type = SavingsTransactionType.DEPOSIT,
                    dateEpochDay = dateEpochDay,
                    description = "From income: $displayTitle",
                    budgetCycleId = cycleId,
                    sourceTransactionId = txId,
                    createdAtEpochMs = now
                )
            )
        }

        Result.success(txId)
    }

    suspend fun deleteIncome(transactionId: Long): Result<Unit> = database.withTransaction {
        val existing = transactionDao.getById(transactionId)
            ?: return@withTransaction Result.failure(IllegalStateException("Income transaction not found"))
        if (existing.type != TransactionType.INCOME) {
            return@withTransaction Result.failure(IllegalStateException("Transaction is not an income entry"))
        }

        val cycle = budgetCycleDao.getCycleById(existing.budgetCycleId)
            ?: return@withTransaction Result.failure(IllegalStateException("Budget cycle not found"))
        val linkedSavingsTx = savingsDao.getBySourceTransactionId(transactionId)
        if (linkedSavingsTx != null) {
            val balance = savingsDao.getAccountBalance(linkedSavingsTx.savingsAccountId)
            if (balance - linkedSavingsTx.amountMinor < 0L) {
                return@withTransaction Result.failure(
                    IllegalStateException("Cannot delete income: savings account balance would become negative.")
                )
            }
        }

        val toSavings = when (existing.incomeAllocation) {
            IncomeAllocation.SAVINGS -> existing.amountMinor
            IncomeAllocation.SPLIT -> existing.incomeSavingsMinor.takeIf { it > 0L }
                ?: (linkedSavingsTx?.amountMinor ?: 0L)
            IncomeAllocation.SPENDING, null -> 0L
        }
        val toSpending = existing.amountMinor - toSavings

        if (cycle.totalIncomeMinor < existing.amountMinor ||
            cycle.extraBudgetAllocationMinor < toSpending ||
            cycle.savingsAllocationMinor < toSavings
        ) {
            return@withTransaction Result.failure(
                IllegalStateException("Cycle totals are inconsistent with the income transaction")
            )
        }

        if (linkedSavingsTx != null) {
            savingsDao.deleteTransactionById(linkedSavingsTx.id)
        }
        budgetCycleDao.update(
            cycle.copy(
                totalIncomeMinor = cycle.totalIncomeMinor - existing.amountMinor,
                extraBudgetAllocationMinor = cycle.extraBudgetAllocationMinor - toSpending,
                savingsAllocationMinor = cycle.savingsAllocationMinor - toSavings
            )
        )
        transactionDao.deleteById(transactionId)
        Result.success(Unit)
    }
}
