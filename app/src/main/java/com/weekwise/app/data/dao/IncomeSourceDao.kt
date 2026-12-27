package com.weekwise.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.weekwise.app.data.entity.IncomeSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IncomeSourceDao {
    @Query("SELECT * FROM income_sources ORDER BY isDefault DESC, name ASC")
    fun observeAll(): Flow<List<IncomeSourceEntity>>

    @Query("SELECT * FROM income_sources ORDER BY isDefault DESC, name ASC")
    suspend fun getAll(): List<IncomeSourceEntity>

    @Query("SELECT * FROM income_sources WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByNameIgnoreCase(name: String): IncomeSourceEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(sources: List<IncomeSourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(source: IncomeSourceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(sources: List<IncomeSourceEntity>)

    @Delete
    suspend fun delete(source: IncomeSourceEntity)

    @Query("DELETE FROM income_sources")
    suspend fun deleteAll()
}
