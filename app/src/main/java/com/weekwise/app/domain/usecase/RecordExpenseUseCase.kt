package com.weekwise.app.domain.usecase

import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.TransactionDao
import com.weekwise.app.data.entity.TransactionEntity
import com.weekwise.app.data.entity.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordExpenseUseCase @Inject constructor(
    private val budgetCycleDao: BudgetCycleDao,
    private val transactionDao: TransactionDao
) {
    suspend fun saveExpense(
        existingTransactionId: Long? = null,
        cycleId: Long,
        amountMinor: Long,
        categoryId: Long,
        title: String,
        description: String,
        dateEpochDay: Long,
        paymentMethod: String,
        notes: String
    ): Result<Long> {
        if (amountMinor <= 0L) {
            return Result.failure(IllegalArgumentException("Expense amount must be greater than zero"))
        }
        val cycle = budgetCycleDao.getCycleById(cycleId)
            ?: return Result.failure(IllegalStateException("Budget cycle not found"))

        if (dateEpochDay < cycle.startDateEpochDay || dateEpochDay > cycle.endDateEpochDay) {
            return Result.failure(
                IllegalArgumentException(
                    "Date must be within the active budget cycle (${DateUtils.formatDateRange(cycle.startDateEpochDay, cycle.endDateEpochDay)})"
                )
            )
        }

        val now = DateUtils.nowEpochMs()
        if (existingTransactionId != null && existingTransactionId > 0L) {
            val existing = transactionDao.getById(existingTransactionId)
                ?: return Result.failure(IllegalStateException("Transaction not found"))
            transactionDao.update(
                existing.copy(
                    amountMinor = amountMinor,
                    categoryId = categoryId,
                    title = title.trim().ifBlank { description.trim().ifBlank { "Expense" } },
                    description = description.trim(),
                    transactionDateEpochDay = dateEpochDay,
                    paymentMethod = paymentMethod.trim(),
                    notes = notes.trim(),
                    updatedAtEpochMs = now
                )
            )
            return Result.success(existingTransactionId)
        }

        val id = transactionDao.insert(
            TransactionEntity(
                budgetCycleId = cycleId,
                amountMinor = amountMinor,
                type = TransactionType.EXPENSE,
                categoryId = categoryId,
                title = title.trim().ifBlank { description.trim().ifBlank { "Expense" } },
                description = description.trim(),
                transactionDateEpochDay = dateEpochDay,
                paymentMethod = paymentMethod.trim(),
                notes = notes.trim(),
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )
        return Result.success(id)
    }

    suspend fun deleteExpense(transactionId: Long) {
        transactionDao.deleteById(transactionId)
    }
}
