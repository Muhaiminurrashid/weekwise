package com.weekwise.app.data.repository

import androidx.room.withTransaction
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.SavingsDao
import com.weekwise.app.data.database.WeekWiseDatabase
import com.weekwise.app.data.entity.SavingsAccountEntity
import com.weekwise.app.data.entity.SavingsAccountSummary
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SavingsRepository @Inject constructor(
    private val database: WeekWiseDatabase,
    private val savingsDao: SavingsDao
) {
    fun observeAccountSummaries(): Flow<List<SavingsAccountSummary>> =
        savingsDao.observeAccountSummaries()

    fun observeAccountSummary(accountId: Long): Flow<SavingsAccountSummary?> =
        savingsDao.observeAccountSummary(accountId)

    fun observeTotalSavingsBalance(): Flow<Long> = savingsDao.observeTotalSavingsBalance()

    fun observeAllTransactions(): Flow<List<SavingsTransactionEntity>> =
        savingsDao.observeAllTransactions()

    fun observeTransactionsForAccount(accountId: Long): Flow<List<SavingsTransactionEntity>> =
        savingsDao.observeTransactionsForAccount(accountId)

    suspend fun createGoal(name: String, targetAmountMinor: Long, iconKey: String = "savings"): Long {
        return savingsDao.insertAccount(
            SavingsAccountEntity(
                name = name.trim(),
                targetAmountMinor = targetAmountMinor,
                iconKey = iconKey,
                createdAtEpochMs = DateUtils.nowEpochMs()
            )
        )
    }

    suspend fun updateGoal(account: SavingsAccountEntity) = savingsDao.updateAccount(account)

    suspend fun deleteGoal(accountId: Long) = database.withTransaction {
        savingsDao.deleteTransactionsByAccountId(accountId)
        savingsDao.deleteAccountById(accountId)
    }

    suspend fun deleteTransaction(transactionId: Long) {
        savingsDao.deleteTransactionById(transactionId)
    }

    suspend fun recordSavingsTransaction(
        accountId: Long,
        amountMinor: Long,
        type: SavingsTransactionType,
        dateEpochDay: Long,
        description: String,
        budgetCycleId: Long? = null
    ): Result<Long> = database.withTransaction {
        if (amountMinor <= 0L) {
            return@withTransaction Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        }
        if (type == SavingsTransactionType.WITHDRAWAL) {
            val currentBalance = savingsDao.getAccountBalance(accountId)
            if (amountMinor > currentBalance) {
                return@withTransaction Result.failure(
                    IllegalStateException("Insufficient savings balance for withdrawal")
                )
            }
        }
        val id = savingsDao.insertTransaction(
            SavingsTransactionEntity(
                savingsAccountId = accountId,
                amountMinor = amountMinor,
                type = type,
                dateEpochDay = dateEpochDay,
                description = description.trim(),
                budgetCycleId = budgetCycleId,
                createdAtEpochMs = DateUtils.nowEpochMs()
            )
        )
        Result.success(id)
    }

    suspend fun getPrimaryAccountId(): Long? = savingsDao.getPrimaryAccount()?.id
}
