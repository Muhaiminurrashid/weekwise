package com.weekwise.app.domain.usecase

import androidx.room.withTransaction
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.CategoryDao
import com.weekwise.app.data.dao.TransactionDao
import com.weekwise.app.data.database.WeekWiseDatabase
import com.weekwise.app.data.entity.TransactionEntity
import com.weekwise.app.data.entity.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordExpenseUseCase @Inject constructor(
    private val database: WeekWiseDatabase,
    private val budgetCycleDao: BudgetCycleDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao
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
    ): Result<Long> = database.withTransaction {
        if (amountMinor <= 0L) {
            return@withTransaction Result.failure(IllegalArgumentException("Expense amount must be greater than zero"))
        }
        val cycle = budgetCycleDao.getCycleById(cycleId)
            ?: return@withTransaction Result.failure(IllegalStateException("Budget cycle not found"))
        val category = categoryDao.getById(categoryId)
            ?: return@withTransaction Result.failure(IllegalArgumentException("Expense category not found"))
        if (category.type != TransactionType.EXPENSE) {
            return@withTransaction Result.failure(IllegalArgumentException("Selected category is not an expense category"))
        }

        val now = DateUtils.nowEpochMs()
        if (existingTransactionId != null && existingTransactionId > 0L) {
            val existing = transactionDao.getById(existingTransactionId)
                ?: return@withTransaction Result.failure(IllegalStateException("Transaction not found"))
            if (existing.type != TransactionType.EXPENSE) {
                return@withTransaction Result.failure(IllegalStateException("Transaction is not an expense entry"))
            }
            transactionDao.update(
                existing.copy(
                    budgetCycleId = cycle.id,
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
            return@withTransaction Result.success(existingTransactionId)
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
        Result.success(id)
    }

    suspend fun deleteExpense(transactionId: Long): Result<Unit> = database.withTransaction {
        val existing = transactionDao.getById(transactionId)
            ?: return@withTransaction Result.failure(IllegalStateException("Transaction not found"))
        if (existing.type != TransactionType.EXPENSE) {
            return@withTransaction Result.failure(IllegalStateException("Transaction is not an expense entry"))
        }
        transactionDao.deleteById(transactionId)
        Result.success(Unit)
    }
}
