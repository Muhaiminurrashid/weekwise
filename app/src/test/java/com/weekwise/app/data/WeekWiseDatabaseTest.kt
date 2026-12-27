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

        budgetRepository = BudgetRepository(db, db.budgetCycleDao(), db.savingsDao(), db.transactionDao())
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

    @Test
    fun `updating cycle savings allocation updates spending budget and derived savings balance`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 100_000L,
            savingsAllocationMinor = 20_000L
        )
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(20_000L)

        // Increase savings to 35_000
        val incResult = budgetRepository.updateCycleSavingsAllocation(cycleId, 35_000L)
        assertThat(incResult.isSuccess).isTrue()
        val afterInc = budgetRepository.getCycleById(cycleId)!!
        assertThat(afterInc.savingsAllocationMinor).isEqualTo(35_000L)
        assertThat(afterInc.initialSpendingBudgetMinor).isEqualTo(65_000L)
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(35_000L)

        // Decrease savings to 10_000
        val decResult = budgetRepository.updateCycleSavingsAllocation(cycleId, 10_000L)
        assertThat(decResult.isSuccess).isTrue()
        val afterDec = budgetRepository.getCycleById(cycleId)!!
        assertThat(afterDec.savingsAllocationMinor).isEqualTo(10_000L)
        assertThat(afterDec.initialSpendingBudgetMinor).isEqualTo(90_000L)
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(10_000L)
    }

    @Test
    fun `reducing cycle savings after prior withdrawal never makes account balance negative`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 100_000L,
            savingsAllocationMinor = 20_000L
        )
        val primaryId = savingsRepository.getPrimaryAccountId()!!
        // User withdraws 15_000, leaving 5_000 in account
        savingsRepository.recordSavingsTransaction(
            accountId = primaryId,
            amountMinor = 15_000L,
            type = SavingsTransactionType.WITHDRAWAL,
            dateEpochDay = 101L,
            description = "Emergency"
        )
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(5_000L)

        // Reduce planned savings from 20_000 to 0 (reduction = 20_000, but available = 5_000)
        val result = budgetRepository.updateCycleSavingsAllocation(cycleId, 0L)
        assertThat(result.isSuccess).isTrue()
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(0L)
    }

    @Test
    fun `reducing savings created only via RecordIncomeUseCase reduces derived balance accurately`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 50_000L,
            savingsAllocationMinor = 0L
        )
        val incomeCatId = db.categoryDao().getAll().first().id
        recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 10_000L,
            categoryId = incomeCatId,
            sourceName = "Bonus",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SAVINGS
        )
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(10_000L)

        val result = budgetRepository.updateCycleSavingsAllocation(cycleId, 5_000L)
        assertThat(result.isSuccess).isTrue()
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(5_000L)
    }

    @Test
    fun `additional spending income survives savings edit without double counting or loss`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 100_000L,
            savingsAllocationMinor = 20_000L
        )
        val incomeCatId = db.categoryDao().getAll().first().id
        recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 10_000L,
            categoryId = incomeCatId,
            sourceName = "Side gig",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SPENDING
        )

        val result = budgetRepository.updateCycleSavingsAllocation(cycleId, 30_000L)
        assertThat(result.isSuccess).isTrue()
        val updated = budgetRepository.getCycleById(cycleId)!!
        val totalAvailableSpending =
            updated.initialSpendingBudgetMinor + updated.carryForwardMinor + updated.extraBudgetAllocationMinor
        // Total income 110_000 - savings 30_000 = 80_000
        assertThat(totalAvailableSpending).isEqualTo(80_000L)
    }

    @Test
    fun `savings edit on cycle funded into non-primary account adjusts that account`() = runTest {
        seedDefaults()
        val primaryId = savingsRepository.getPrimaryAccountId()!!
        val secondaryId = savingsRepository.createGoal("Laptop", 100_000L)
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 50_000L,
            savingsAllocationMinor = 0L
        )
        val incomeCatId = db.categoryDao().getAll().first().id
        recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 20_000L,
            categoryId = incomeCatId,
            sourceName = "Freelance",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SAVINGS,
            targetSavingsAccountId = secondaryId
        )

        val result = budgetRepository.updateCycleSavingsAllocation(cycleId, 12_000L)
        assertThat(result.isSuccess).isTrue()
        assertThat(db.savingsDao().getAccountBalance(primaryId)).isEqualTo(0L)
        assertThat(db.savingsDao().getAccountBalance(secondaryId)).isEqualTo(12_000L)
    }

    @Test
    fun `editing completed cycle returns failure and leaves cycle and savings unchanged`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 100_000L,
            savingsAllocationMinor = 20_000L
        )
        db.budgetCycleDao().updateStatus(cycleId, CycleStatus.COMPLETED)

        val result = budgetRepository.updateCycleSavingsAllocation(cycleId, 40_000L)
        assertThat(result.isFailure).isTrue()
        val cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.savingsAllocationMinor).isEqualTo(20_000L)
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(20_000L)
    }

    @Test
    fun `negative or above-income savings edit fails without mutating cycle or savings`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 100_000L,
            savingsAllocationMinor = 20_000L
        )

        val negResult = budgetRepository.updateCycleSavingsAllocation(cycleId, -1_000L)
        assertThat(negResult.isFailure).isTrue()

        val overResult = budgetRepository.updateCycleSavingsAllocation(cycleId, 150_000L)
        assertThat(overResult.isFailure).isTrue()

        val cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.savingsAllocationMinor).isEqualTo(20_000L)
        assertThat(cycle.initialSpendingBudgetMinor).isEqualTo(80_000L)
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(20_000L)
    }

    @Test
    fun `missing savings account returns failure with no cycle mutation`() = runTest {
        // Do not seed savings accounts
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 100_000L,
            savingsAllocationMinor = 0L
        )

        val result = budgetRepository.updateCycleSavingsAllocation(cycleId, 20_000L)
        assertThat(result.isFailure).isTrue()
        val cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.savingsAllocationMinor).isEqualTo(0L)
        assertThat(cycle.initialSpendingBudgetMinor).isEqualTo(100_000L)
    }

    @Test
    fun `updateCycleDetails updates dates, income, savings, carry forward, and syncs savings`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(
            startDateEpochDay = 100L,
            durationDays = 7,
            totalIncomeMinor = 150_000L,
            savingsAllocationMinor = 30_000L
        )

        val result = budgetRepository.updateCycleDetails(
            cycleId = cycleId,
            startDateEpochDay = 97L,
            endDateEpochDay = 105L,
            totalIncomeMinor = 200_000L,
            savingsAllocationMinor = 50_000L,
            carryForwardMinor = 10_000L,
            status = CycleStatus.ACTIVE
        )
        assertThat(result.isSuccess).isTrue()

        val updated = budgetRepository.getCycleById(cycleId)!!
        assertThat(updated.startDateEpochDay).isEqualTo(97L)
        assertThat(updated.endDateEpochDay).isEqualTo(105L)
        assertThat(updated.totalIncomeMinor).isEqualTo(200_000L)
        assertThat(updated.savingsAllocationMinor).isEqualTo(50_000L)
        assertThat(updated.initialSpendingBudgetMinor).isEqualTo(150_000L)
        assertThat(updated.carryForwardMinor).isEqualTo(10_000L)
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(50_000L)
    }

    @Test
    fun `backdated expense outside cycle range is allowed and deleteCycle removes cycle data`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val foodCatId = db.categoryDao().getAll().first().id

        val res = recordExpenseUseCase.saveExpense(
            cycleId = cycleId,
            amountMinor = 15_000L,
            categoryId = foodCatId,
            title = "Backdated Coffee",
            description = "",
            dateEpochDay = 95L,
            paymentMethod = "Cash",
            notes = ""
        )
        assertThat(res.isSuccess).isTrue()
        assertThat(transactionRepository.sumExpensesForCycle(cycleId)).isEqualTo(15_000L)

        budgetRepository.deleteCycle(cycleId)
        assertThat(budgetRepository.getCycleById(cycleId)).isNull()
        assertThat(transactionRepository.getByCycle(cycleId)).isEmpty()
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(0L)
    }

    @Test
    fun `edit and delete income transaction updates cycle totals accurately`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val incomeCatId = db.categoryDao().getAll().last().id

        val txId = recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 40_000L,
            categoryId = incomeCatId,
            sourceName = "Freelance",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SPENDING
        ).getOrThrow()

        var cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.totalIncomeMinor).isEqualTo(140_000L)
        assertThat(cycle.extraBudgetAllocationMinor).isEqualTo(40_000L)

        // Edit income to 60_000
        recordIncomeUseCase(
            existingTransactionId = txId,
            cycleId = cycleId,
            amountMinor = 60_000L,
            categoryId = incomeCatId,
            sourceName = "Freelance",
            description = "Updated",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SPENDING
        ).getOrThrow()

        cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.totalIncomeMinor).isEqualTo(160_000L)
        assertThat(cycle.extraBudgetAllocationMinor).isEqualTo(60_000L)

        // Delete income
        recordIncomeUseCase.deleteIncome(txId)
        cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.totalIncomeMinor).isEqualTo(100_000L)
        assertThat(cycle.extraBudgetAllocationMinor).isEqualTo(0L)
    }
}
