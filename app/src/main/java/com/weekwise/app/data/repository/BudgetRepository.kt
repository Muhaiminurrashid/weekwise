package com.weekwise.app.data.repository

import androidx.room.withTransaction
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.SavingsDao
import com.weekwise.app.data.database.WeekWiseDatabase
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.domain.calculation.FinancialCalculator
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepository @Inject constructor(
    private val database: WeekWiseDatabase,
    private val budgetCycleDao: BudgetCycleDao,
    private val savingsDao: SavingsDao
) {
    fun observeActiveCycle(): Flow<BudgetCycleEntity?> = budgetCycleDao.observeActiveCycle()

    fun observeAllCycles(): Flow<List<BudgetCycleEntity>> = budgetCycleDao.observeAllCycles()

    fun observeCycleById(id: Long): Flow<BudgetCycleEntity?> = budgetCycleDao.observeCycleById(id)

    suspend fun getActiveCycle(): BudgetCycleEntity? = budgetCycleDao.getActiveCycle()

    suspend fun getAllCycles(): List<BudgetCycleEntity> = budgetCycleDao.getAllCycles()

    suspend fun getCycleById(id: Long): BudgetCycleEntity? = budgetCycleDao.getCycleById(id)

    suspend fun createInitialCycle(
        startDateEpochDay: Long,
        durationDays: Int,
        totalIncomeMinor: Long,
        savingsAllocationMinor: Long
    ): Long = database.withTransaction {
        val now = DateUtils.nowEpochMs()
        val endDate = startDateEpochDay + (durationDays.coerceAtLeast(1) - 1)
        val initialSpending = FinancialCalculator.calculateInitialSpendingBudget(
            totalIncomeMinor = totalIncomeMinor,
            savingsAllocationMinor = savingsAllocationMinor
        )
        val cycleId = budgetCycleDao.insert(
            BudgetCycleEntity(
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDate,
                totalIncomeMinor = totalIncomeMinor,
                savingsAllocationMinor = savingsAllocationMinor,
                initialSpendingBudgetMinor = initialSpending,
                status = CycleStatus.ACTIVE,
                createdAtEpochMs = now
            )
        )

        if (savingsAllocationMinor > 0L) {
            val primaryAccount = savingsDao.getPrimaryAccount()
            if (primaryAccount != null) {
                savingsDao.insertTransaction(
                    SavingsTransactionEntity(
                        savingsAccountId = primaryAccount.id,
                        amountMinor = savingsAllocationMinor,
                        type = SavingsTransactionType.ALLOCATION,
                        dateEpochDay = startDateEpochDay,
                        description = "Weekly savings allocation",
                        budgetCycleId = cycleId,
                        createdAtEpochMs = now
                    )
                )
            }
        }
        cycleId
    }

    suspend fun updateCycle(cycle: BudgetCycleEntity) = budgetCycleDao.update(cycle)
}
