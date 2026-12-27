package com.weekwise.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.CategoryDao
import com.weekwise.app.data.dao.IncomeSourceDao
import com.weekwise.app.data.dao.SavingsDao
import com.weekwise.app.data.dao.TransactionDao
import com.weekwise.app.data.database.DatabaseSeeder
import com.weekwise.app.data.database.WeekWiseDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        categoryDaoProvider: Provider<CategoryDao>,
        incomeSourceDaoProvider: Provider<IncomeSourceDao>,
        savingsDaoProvider: Provider<SavingsDao>
    ): WeekWiseDatabase {
        return Room.databaseBuilder(
            context,
            WeekWiseDatabase::class.java,
            "weekwise.db"
        )
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        categoryDaoProvider.get().insertAll(
                            DatabaseSeeder.defaultExpenseCategories + DatabaseSeeder.defaultIncomeCategories
                        )
                        incomeSourceDaoProvider.get().insertAll(DatabaseSeeder.defaultIncomeSources)
                        savingsDaoProvider.get().insertAccount(
                            DatabaseSeeder.defaultSavingsAccount(DateUtils.nowEpochMs())
                        )
                    }
                }
            })
            .build()
    }

    @Provides
    fun provideBudgetCycleDao(db: WeekWiseDatabase): BudgetCycleDao = db.budgetCycleDao()

    @Provides
    fun provideTransactionDao(db: WeekWiseDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideCategoryDao(db: WeekWiseDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideSavingsDao(db: WeekWiseDatabase): SavingsDao = db.savingsDao()

    @Provides
    fun provideIncomeSourceDao(db: WeekWiseDatabase): IncomeSourceDao = db.incomeSourceDao()
}
