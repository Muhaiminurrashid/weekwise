package com.weekwise.app.data.repository

import com.weekwise.app.data.dao.TransactionDao
import com.weekwise.app.data.entity.TransactionEntity
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.entity.TransactionWithCategory
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepository @Inject constructor(
    private val transactionDao: TransactionDao
) {
    fun observeByCycle(cycleId: Long): Flow<List<TransactionWithCategory>> =
        transactionDao.observeByCycle(cycleId)

    fun observeAll(): Flow<List<TransactionWithCategory>> = transactionDao.observeAll()

    fun observeById(id: Long): Flow<TransactionWithCategory?> = transactionDao.observeById(id)

    suspend fun getByCycle(cycleId: Long): List<TransactionWithCategory> =
        transactionDao.getByCycle(cycleId)

    suspend fun getById(id: Long): TransactionEntity? = transactionDao.getById(id)

    suspend fun sumExpensesForCycle(cycleId: Long): Long =
        transactionDao.sumByCycleAndType(cycleId, TransactionType.EXPENSE)

    suspend fun insert(transaction: TransactionEntity): Long =
        transactionDao.insert(transaction)

    suspend fun update(transaction: TransactionEntity) =
        transactionDao.update(transaction)

    suspend fun deleteById(id: Long) = transactionDao.deleteById(id)
}
