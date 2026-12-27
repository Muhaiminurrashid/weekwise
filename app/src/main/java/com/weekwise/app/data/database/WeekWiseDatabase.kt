package com.weekwise.app.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.CategoryDao
import com.weekwise.app.data.dao.IncomeSourceDao
import com.weekwise.app.data.dao.SavingsDao
import com.weekwise.app.data.dao.TransactionDao
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.IncomeSourceEntity
import com.weekwise.app.data.entity.SavingsAccountEntity
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.TransactionEntity

@Database(
    entities = [
        BudgetCycleEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        SavingsAccountEntity::class,
        SavingsTransactionEntity::class,
        IncomeSourceEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class WeekWiseDatabase : RoomDatabase() {
    abstract fun budgetCycleDao(): BudgetCycleDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun savingsDao(): SavingsDao
    abstract fun incomeSourceDao(): IncomeSourceDao
}
