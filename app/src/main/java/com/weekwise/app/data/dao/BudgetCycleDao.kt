package com.weekwise.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CycleStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetCycleDao {
    @Query("SELECT * FROM budget_cycles WHERE status = :status ORDER BY startDateEpochDay DESC LIMIT 1")
    fun observeActiveCycle(status: CycleStatus = CycleStatus.ACTIVE): Flow<BudgetCycleEntity?>

    @Query("SELECT * FROM budget_cycles WHERE status = :status ORDER BY startDateEpochDay DESC LIMIT 1")
    suspend fun getActiveCycle(status: CycleStatus = CycleStatus.ACTIVE): BudgetCycleEntity?

    @Query("SELECT * FROM budget_cycles ORDER BY startDateEpochDay DESC")
    fun observeAllCycles(): Flow<List<BudgetCycleEntity>>

    @Query("SELECT * FROM budget_cycles ORDER BY startDateEpochDay DESC")
    suspend fun getAllCycles(): List<BudgetCycleEntity>

    @Query("SELECT * FROM budget_cycles WHERE id = :id")
    suspend fun getCycleById(id: Long): BudgetCycleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(cycle: BudgetCycleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cycles: List<BudgetCycleEntity>)

    @Update
    suspend fun update(cycle: BudgetCycleEntity)

    @Query("UPDATE budget_cycles SET status = :newStatus WHERE id = :cycleId")
    suspend fun updateStatus(cycleId: Long, newStatus: CycleStatus)

    @Query("UPDATE budget_cycles SET status = 'COMPLETED' WHERE status = 'ACTIVE' AND id != :exceptCycleId")
    suspend fun completeOtherActiveCycles(exceptCycleId: Long)

    @Query("SELECT COUNT(*) FROM budget_cycles WHERE status = 'ACTIVE'")
    suspend fun countActiveCycles(): Int

    @Query("DELETE FROM budget_cycles WHERE id = :cycleId")
    suspend fun deleteById(cycleId: Long)

    @Query("DELETE FROM budget_cycles")
    suspend fun deleteAll()
}
