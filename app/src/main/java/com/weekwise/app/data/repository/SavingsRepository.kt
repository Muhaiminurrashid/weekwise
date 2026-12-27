package com.weekwise.app.data.repository

import androidx.room.withTransaction
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.SavingsDao
import com.weekwise.app.data.dao.TransactionDao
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
    private val savingsDao: SavingsDao,
    private val transactionDao: TransactionDao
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

    suspend fun deleteGoal(accountId: Long): Result<Unit> = database.withTransaction {
        val accounts = savingsDao.getAllAccounts()
        if (accounts.size <= 1) {
            return@withTransaction Result.failure(
                IllegalStateException("At least one savings goal must remain.")
            )
        }
        if (savingsDao.countCycleTransactionsForAccount(accountId) > 0 ||
            transactionDao.countByTargetSavingsAccountId(accountId) > 0
        ) {
            return@withTransaction Result.failure(
                IllegalStateException("Cannot delete a savings goal that is referenced by budget cycles or income transactions.")
            )
        }
        savingsDao.deleteTransactionsByAccountId(accountId)
        savingsDao.deleteAccountById(accountId)
        Result.success(Unit)
    }

    suspend fun deleteTransaction(transactionId: Long): Result<Unit> = database.withTransaction {
        val tx = savingsDao.getTransactionById(transactionId)
            ?: return@withTransaction Result.failure(IllegalStateException("Savings transaction not found"))

        val isSystemEntry = tx.type == SavingsTransactionType.ALLOCATION ||
            tx.type == SavingsTransactionType.ROLLOVER ||
            tx.sourceTransactionId != null ||
            tx.budgetCycleId != null

        if (isSystemEntry) {
            return@withTransaction Result.failure(
                IllegalStateException("System-generated savings entries cannot be deleted directly. Edit the linked budget cycle or income transaction instead.")
            )
        }

        val balanceDelta = if (tx.type == SavingsTransactionType.WITHDRAWAL) tx.amountMinor else -tx.amountMinor
        val currentBalance = savingsDao.getAccountBalance(tx.savingsAccountId)
        if (currentBalance + balanceDelta < 0L) {
            return@withTransaction Result.failure(
                IllegalStateException("Cannot delete this entry because the savings balance would become negative.")
            )
        }

        savingsDao.deleteTransactionById(transactionId)
        Result.success(Unit)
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
