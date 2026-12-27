package com.weekwise.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.weekwise.app.data.entity.SavingsAccountEntity
import com.weekwise.app.data.entity.SavingsAccountSummary
import com.weekwise.app.data.entity.SavingsTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsDao {
    @Query(
        """
        SELECT sa.id, sa.name, sa.targetAmountMinor, sa.iconKey, sa.createdAtEpochMs,
        COALESCE(SUM(
            CASE
                WHEN st.type = 'WITHDRAWAL' THEN -st.amountMinor
                ELSE st.amountMinor
            END
        ), 0) AS currentBalanceMinor
        FROM savings_accounts sa
        LEFT JOIN savings_transactions st ON sa.id = st.savingsAccountId
        GROUP BY sa.id
        ORDER BY sa.createdAtEpochMs ASC
        """
    )
    fun observeAccountSummaries(): Flow<List<SavingsAccountSummary>>

    @Query(
        """
        SELECT sa.id, sa.name, sa.targetAmountMinor, sa.iconKey, sa.createdAtEpochMs,
        COALESCE(SUM(
            CASE
                WHEN st.type = 'WITHDRAWAL' THEN -st.amountMinor
                ELSE st.amountMinor
            END
        ), 0) AS currentBalanceMinor
        FROM savings_accounts sa
        LEFT JOIN savings_transactions st ON sa.id = st.savingsAccountId
        WHERE sa.id = :accountId
        GROUP BY sa.id
        """
    )
    fun observeAccountSummary(accountId: Long): Flow<SavingsAccountSummary?>

    @Query("SELECT * FROM savings_accounts ORDER BY createdAtEpochMs ASC")
    suspend fun getAllAccounts(): List<SavingsAccountEntity>

    @Query("SELECT * FROM savings_accounts ORDER BY createdAtEpochMs ASC LIMIT 1")
    suspend fun getPrimaryAccount(): SavingsAccountEntity?

    @Query("SELECT * FROM savings_accounts WHERE id = :accountId LIMIT 1")
    suspend fun getAccountById(accountId: Long): SavingsAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: SavingsAccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<SavingsAccountEntity>)

    @Update
    suspend fun updateAccount(account: SavingsAccountEntity)

    @Query("SELECT * FROM savings_transactions ORDER BY dateEpochDay DESC, createdAtEpochMs DESC")
    fun observeAllTransactions(): Flow<List<SavingsTransactionEntity>>

    @Query("SELECT * FROM savings_transactions WHERE savingsAccountId = :accountId ORDER BY dateEpochDay DESC, createdAtEpochMs DESC")
    fun observeTransactionsForAccount(accountId: Long): Flow<List<SavingsTransactionEntity>>

    @Query("SELECT * FROM savings_transactions")
    suspend fun getAllTransactions(): List<SavingsTransactionEntity>

    @Query(
        """
        SELECT COALESCE(SUM(
            CASE
                WHEN type = 'WITHDRAWAL' THEN -amountMinor
                ELSE amountMinor
            END
        ), 0)
        FROM savings_transactions
        WHERE savingsAccountId = :accountId
        """
    )
    suspend fun getAccountBalance(accountId: Long): Long

    @Query(
        """
        SELECT COALESCE(SUM(
            CASE
                WHEN type = 'WITHDRAWAL' THEN -amountMinor
                ELSE amountMinor
            END
        ), 0)
        FROM savings_transactions
        """
    )
    fun observeTotalSavingsBalance(): Flow<Long>

    @Query(
        """
        SELECT * FROM savings_transactions
        WHERE budgetCycleId = :cycleId
          AND type IN ('ALLOCATION', 'DEPOSIT', 'ROLLOVER')
        ORDER BY createdAtEpochMs ASC
        """
    )
    suspend fun getPositiveTransactionsForCycle(cycleId: Long): List<SavingsTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: SavingsTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<SavingsTransactionEntity>)

    @Update
    suspend fun updateTransaction(tx: SavingsTransactionEntity)

    @Query("SELECT * FROM savings_transactions WHERE sourceTransactionId = :sourceTransactionId LIMIT 1")
    suspend fun getBySourceTransactionId(sourceTransactionId: Long): SavingsTransactionEntity?

    @Query("SELECT * FROM savings_transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): SavingsTransactionEntity?

    @Query("DELETE FROM savings_transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("UPDATE savings_transactions SET budgetCycleId = NULL, sourceTransactionId = NULL WHERE budgetCycleId = :cycleId")
    suspend fun unlinkCycleTransactions(cycleId: Long)

    @Query("SELECT COUNT(*) FROM savings_transactions WHERE savingsAccountId = :accountId AND budgetCycleId IS NOT NULL")
    suspend fun countCycleTransactionsForAccount(accountId: Long): Int

    @Query("DELETE FROM savings_transactions WHERE budgetCycleId = :cycleId")
    suspend fun deleteTransactionsByCycleId(cycleId: Long)

    @Query("DELETE FROM savings_transactions WHERE savingsAccountId = :accountId")
    suspend fun deleteTransactionsByAccountId(accountId: Long)

    @Query("DELETE FROM savings_accounts WHERE id = :accountId")
    suspend fun deleteAccountById(accountId: Long)

    @Query("DELETE FROM savings_transactions")
    suspend fun deleteAllTransactions()

    @Query("DELETE FROM savings_accounts")
    suspend fun deleteAllAccounts()
}
