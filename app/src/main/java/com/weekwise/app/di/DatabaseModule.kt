package com.weekwise.app.di

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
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
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): WeekWiseDatabase {
        return Room.databaseBuilder(
            context,
            WeekWiseDatabase::class.java,
            "weekwise.db"
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    db.beginTransaction()
                    try {
                        val allCategories = DatabaseSeeder.defaultExpenseCategories + DatabaseSeeder.defaultIncomeCategories
                        allCategories.forEach { category ->
                            val values = ContentValues().apply {
                                put("name", category.name)
                                put("iconKey", category.iconKey)
                                put("colorHex", category.colorHex)
                                put("type", category.type.name)
                                put("isCustom", if (category.isCustom) 1 else 0)
                            }
                            db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, values)
                        }
                        DatabaseSeeder.defaultIncomeSources.forEach { source ->
                            val values = ContentValues().apply {
                                put("name", source.name)
                                put("iconKey", source.iconKey)
                                put("isDefault", if (source.isDefault) 1 else 0)
                            }
                            db.insert("income_sources", SQLiteDatabase.CONFLICT_IGNORE, values)
                        }
                        val defaultAccount = DatabaseSeeder.defaultSavingsAccount(DateUtils.nowEpochMs())
                        val accountValues = ContentValues().apply {
                            put("name", defaultAccount.name)
                            put("targetAmountMinor", defaultAccount.targetAmountMinor)
                            put("iconKey", defaultAccount.iconKey)
                            put("createdAtEpochMs", defaultAccount.createdAtEpochMs)
                        }
                        db.insert("savings_accounts", SQLiteDatabase.CONFLICT_IGNORE, accountValues)
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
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

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN incomeSavingsMinor INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE transactions ADD COLUMN targetSavingsAccountId INTEGER DEFAULT NULL")
            db.execSQL(
                "UPDATE transactions SET incomeSavingsMinor = amountMinor WHERE type = 'INCOME' AND incomeAllocation = 'SAVINGS'"
            )
            db.execSQL("ALTER TABLE savings_transactions ADD COLUMN sourceTransactionId INTEGER DEFAULT NULL")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_savings_transactions_sourceTransactionId ON savings_transactions(sourceTransactionId)"
            )

            data class LegacyIncome(
                val id: Long,
                val cycleId: Long,
                val amountMinor: Long,
                val title: String,
                val dateEpochDay: Long,
                val allocation: String,
                val createdAtEpochMs: Long
            )
            data class LegacyDeposit(
                val id: Long,
                val accountId: Long,
                val amountMinor: Long,
                val dateEpochDay: Long,
                val description: String,
                val cycleId: Long,
                val createdAtEpochMs: Long
            )

            val incomes = mutableListOf<LegacyIncome>()
            db.query(
                """
                SELECT id, budgetCycleId, amountMinor, title, transactionDateEpochDay, incomeAllocation, createdAtEpochMs
                FROM transactions
                WHERE type = 'INCOME' AND incomeAllocation IN ('SAVINGS', 'SPLIT')
                ORDER BY createdAtEpochMs ASC, id ASC
                """.trimIndent()
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    incomes.add(
                        LegacyIncome(
                            id = cursor.getLong(0),
                            cycleId = cursor.getLong(1),
                            amountMinor = cursor.getLong(2),
                            title = cursor.getString(3) ?: "",
                            dateEpochDay = cursor.getLong(4),
                            allocation = cursor.getString(5),
                            createdAtEpochMs = cursor.getLong(6)
                        )
                    )
                }
            }

            val deposits = mutableListOf<LegacyDeposit>()
            db.query(
                """
                SELECT id, savingsAccountId, amountMinor, dateEpochDay, description, budgetCycleId, createdAtEpochMs
                FROM savings_transactions
                WHERE type = 'DEPOSIT' AND sourceTransactionId IS NULL AND budgetCycleId IS NOT NULL
                ORDER BY createdAtEpochMs ASC, id ASC
                """.trimIndent()
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    deposits.add(
                        LegacyDeposit(
                            id = cursor.getLong(0),
                            accountId = cursor.getLong(1),
                            amountMinor = cursor.getLong(2),
                            dateEpochDay = cursor.getLong(3),
                            description = cursor.getString(4) ?: "",
                            cycleId = cursor.getLong(5),
                            createdAtEpochMs = cursor.getLong(6)
                        )
                    )
                }
            }

            val usedDepositIds = mutableSetOf<Long>()
            for (inc in incomes) {
                val expectedDesc = "From income: ${inc.title.ifBlank { "Additional Income" }}"
                val match = deposits
                    .filter { dep ->
                        dep.id !in usedDepositIds &&
                            dep.cycleId == inc.cycleId &&
                            dep.dateEpochDay == inc.dateEpochDay &&
                            dep.description == expectedDesc &&
                            if (inc.allocation == "SAVINGS") dep.amountMinor == inc.amountMinor
                            else dep.amountMinor in 1L..inc.amountMinor
                    }
                    .minByOrNull { kotlin.math.abs(it.createdAtEpochMs - inc.createdAtEpochMs) }
                if (match != null) {
                    usedDepositIds.add(match.id)
                    db.execSQL(
                        "UPDATE savings_transactions SET sourceTransactionId = ? WHERE id = ?",
                        arrayOf<Any>(inc.id, match.id)
                    )
                    db.execSQL(
                        "UPDATE transactions SET incomeSavingsMinor = ?, targetSavingsAccountId = ? WHERE id = ?",
                        arrayOf<Any>(match.amountMinor, match.accountId, inc.id)
                    )
                }
            }
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_budget_cycles_status_startDateEpochDay ON budget_cycles(status, startDateEpochDay)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_budget_cycles_startDateEpochDay ON budget_cycles(startDateEpochDay)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_transactions_targetSavingsAccountId ON transactions(targetSavingsAccountId)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_transactions_budgetCycleId_transactionDateEpochDay_createdAtEpochMs ON transactions(budgetCycleId, transactionDateEpochDay, createdAtEpochMs)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_transactions_budgetCycleId_type ON transactions(budgetCycleId, type)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_savings_transactions_savingsAccountId_dateEpochDay_createdAtEpochMs ON savings_transactions(savingsAccountId, dateEpochDay, createdAtEpochMs)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_savings_transactions_budgetCycleId_type ON savings_transactions(budgetCycleId, type)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_categories_type ON categories(type)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_categories_isCustom ON categories(isCustom)"
            )
        }
    }
}
