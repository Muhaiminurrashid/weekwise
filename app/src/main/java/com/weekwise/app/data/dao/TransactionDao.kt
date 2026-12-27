package com.weekwise.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.weekwise.app.data.entity.TransactionEntity
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.entity.TransactionWithCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Transaction
    @Query("SELECT * FROM transactions WHERE budgetCycleId = :cycleId ORDER BY transactionDateEpochDay DESC, createdAtEpochMs DESC")
    fun observeByCycle(cycleId: Long): Flow<List<TransactionWithCategory>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE budgetCycleId = :cycleId ORDER BY transactionDateEpochDay DESC, createdAtEpochMs DESC")
    suspend fun getByCycle(cycleId: Long): List<TransactionWithCategory>

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY transactionDateEpochDay DESC, createdAtEpochMs DESC")
    fun observeAll(): Flow<List<TransactionWithCategory>>

    @Query("SELECT * FROM transactions")
    suspend fun getAllRaw(): List<TransactionEntity>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id")
    fun observeById(id: Long): Flow<TransactionWithCategory?>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM transactions WHERE budgetCycleId = :cycleId AND type = :type")
    suspend fun sumByCycleAndType(cycleId: Long, type: TransactionType): Long

    @Query("SELECT * FROM transactions WHERE budgetCycleId = :cycleId AND type = :type")
    suspend fun getByCycleAndType(cycleId: Long, type: TransactionType): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("SELECT COUNT(*) FROM transactions WHERE targetSavingsAccountId = :accountId")
    suspend fun countByTargetSavingsAccountId(accountId: Long): Int

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions WHERE budgetCycleId = :cycleId")
    suspend fun deleteByCycleId(cycleId: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
