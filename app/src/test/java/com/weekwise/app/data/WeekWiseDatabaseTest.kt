package com.weekwise.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.weekwise.app.data.database.DatabaseSeeder
import com.weekwise.app.data.database.WeekWiseDatabase
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.data.entity.IncomeAllocation
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.data.repository.SavingsRepository
import com.weekwise.app.data.repository.TransactionRepository
import com.weekwise.app.domain.model.RolloverOption
import com.weekwise.app.domain.usecase.CycleRolloverUseCase
import com.weekwise.app.domain.usecase.RecordExpenseUseCase
import com.weekwise.app.domain.usecase.RecordIncomeUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeekWiseDatabaseTest {

    private lateinit var db: WeekWiseDatabase
    private lateinit var budgetRepository: BudgetRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var savingsRepository: SavingsRepository
    private lateinit var recordExpenseUseCase: RecordExpenseUseCase
    private lateinit var recordIncomeUseCase: RecordIncomeUseCase
    private lateinit var cycleRolloverUseCase: CycleRolloverUseCase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            WeekWiseDatabase::class.java
        ).allowMainThreadQueries().build()

        budgetRepository = BudgetRepository(db, db.budgetCycleDao(), db.savingsDao())
        transactionRepository = TransactionRepository(db.transactionDao())
        savingsRepository = SavingsRepository(db, db.savingsDao())
        recordExpenseUseCase = RecordExpenseUseCase(db.budgetCycleDao(), db.transactionDao())
        recordIncomeUseCase = RecordIncomeUseCase(db, db.budgetCycleDao(), db.transactionDao(), db.savingsDao())
        cycleRolloverUseCase = CycleRolloverUseCase(db, db.budgetCycleDao(), db.transactionDao(), db.savingsDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    private suspend fun seedDefaults() {
        db.categoryDao().insertAll(
            DatabaseSeeder.defaultExpenseCategories + DatabaseSeeder.defaultIncomeCategories
        )
        db.savingsDao().insertAccount(DatabaseSeeder.defaultSavingsAccount(1L))
    }

    @Test
    fun `initial cycle allocates savings and tracks expenses`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 150_000L,
            savingsAllocationMinor = 40_000L
        )
        val foodCatId = db.categoryDao().getAll().first().id

        val res = recordExpenseUseCase.saveExpense(
            cycleId = cycleId,
            amountMinor = 25_000L,
            categoryId = foodCatId,
            title = "Groceries",
            description = "",
            dateEpochDay = 101L,
            paymentMethod = "Cash",
            notes = ""
        )
        assertThat(res.isSuccess).isTrue()
        assertThat(transactionRepository.sumExpensesForCycle(cycleId)).isEqualTo(25_000L)
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(40_000L)
    }

    @Test
    fun `additional income split updates both spending and savings without double counting`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 150_000L, 40_000L)
        val incomeCatId = db.categoryDao().getAll().last().id

        val res = recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 50_000L,
            categoryId = incomeCatId,
            sourceName = "Freelance",
            description = "Logo design",
            dateEpochDay = 102L,
            allocation = IncomeAllocation.SPLIT,
            savingsPortionMinor = 20_000L
        )
        assertThat(res.isSuccess).isTrue()

        val updatedCycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(updatedCycle.totalIncomeMinor).isEqualTo(200_000L)
        assertThat(updatedCycle.extraBudgetAllocationMinor).isEqualTo(30_000L)
        assertThat(updatedCycle.savingsAllocationMinor).isEqualTo(60_000L)
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(60_000L)
    }

    @Test
    fun `cycle rollover carry forward vs add to savings preserves exact balances`() = runTest {
        seedDefaults()
        val cycle1Id = budgetRepository.createInitialCycle(100L, 7, 150_000L, 40_000L)
        val foodCatId = db.categoryDao().getAll().first().id
        recordExpenseUseCase.saveExpense(
            cycleId = cycle1Id,
            amountMinor = 80_000L,
            categoryId = foodCatId,
            title = "Food",
            description = "",
            dateEpochDay = 101L,
            paymentMethod = "Cash",
            notes = ""
        )
        // Leftover from cycle 1 = 110_000 - 80_000 = 30_000

        // Rollover Option A: Carry Forward
        val cycle2Id = cycleRolloverUseCase(
            previousCycleId = cycle1Id,
            rolloverOption = RolloverOption.CARRY_FORWARD,
            targetSavingsAccountId = null,
            newStartDateEpochDay = 107L,
            durationDays = 7,
            newIncomeMinor = 150_000L,
            newSavingsAllocationMinor = 40_000L
        )

        val cycle1After = budgetRepository.getCycleById(cycle1Id)!!
        val cycle2 = budgetRepository.getCycleById(cycle2Id)!!
        assertThat(cycle1After.status).isEqualTo(CycleStatus.COMPLETED)
        assertThat(cycle2.carryForwardMinor).isEqualTo(30_000L)
        // Total savings: 40_000 (cycle1) + 40_000 (cycle2) = 80_000
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(80_000L)

        // Rollover Option B: Add leftover (110_000 + 30_000 = 140_000) to savings
        val cycle3Id = cycleRolloverUseCase(
            previousCycleId = cycle2Id,
            rolloverOption = RolloverOption.ADD_TO_SAVINGS,
            targetSavingsAccountId = null,
            newStartDateEpochDay = 114L,
            durationDays = 7,
            newIncomeMinor = 150_000L,
            newSavingsAllocationMinor = 40_000L
        )
        val cycle3 = budgetRepository.getCycleById(cycle3Id)!!
        assertThat(cycle3.carryForwardMinor).isEqualTo(0L)
        // Total savings: 80_000 + 140_000 (rollover) + 40_000 (cycle3) = 260_000
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(260_000L)
    }

    @Test
    fun `savings withdrawal fails if insufficient balance and succeeds when sufficient`() = runTest {
        seedDefaults()
        val accountId = savingsRepository.getPrimaryAccountId()!!
        savingsRepository.recordSavingsTransaction(
            accountId = accountId,
            amountMinor = 50_000L,
            type = SavingsTransactionType.DEPOSIT,
            dateEpochDay = 100L,
            description = "Deposit"
        )

        val failResult = savingsRepository.recordSavingsTransaction(
            accountId = accountId,
            amountMinor = 60_000L,
            type = SavingsTransactionType.WITHDRAWAL,
            dateEpochDay = 101L,
            description = "Overdraw"
        )
        assertThat(failResult.isFailure).isTrue()

        val okResult = savingsRepository.recordSavingsTransaction(
            accountId = accountId,
            amountMinor = 20_000L,
            type = SavingsTransactionType.WITHDRAWAL,
            dateEpochDay = 101L,
            description = "Withdraw"
        )
        assertThat(okResult.isSuccess).isTrue()
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(30_000L)
    }
}
