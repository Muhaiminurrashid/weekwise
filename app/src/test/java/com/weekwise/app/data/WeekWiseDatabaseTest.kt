package com.weekwise.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.weekwise.app.data.database.DatabaseSeeder
import com.weekwise.app.data.database.WeekWiseDatabase
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.data.entity.IncomeAllocation
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.notifications.ReminderScheduler
import com.weekwise.app.data.preferences.CustomBackgroundStorage
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BackupRepository
import com.weekwise.app.data.repository.BudgetRepository
import com.weekwise.app.data.repository.CategoryRepository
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
    private lateinit var categoryRepository: CategoryRepository
    private lateinit var backupRepository: BackupRepository
    private lateinit var recordExpenseUseCase: RecordExpenseUseCase
    private lateinit var recordIncomeUseCase: RecordIncomeUseCase
    private lateinit var cycleRolloverUseCase: CycleRolloverUseCase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(
            context,
            WeekWiseDatabase::class.java
        ).allowMainThreadQueries().build()

        budgetRepository = BudgetRepository(db, db.budgetCycleDao(), db.savingsDao(), db.transactionDao())
        transactionRepository = TransactionRepository(db.transactionDao())
        savingsRepository = SavingsRepository(db, db.savingsDao(), db.transactionDao())
        categoryRepository = CategoryRepository(db.categoryDao(), db.incomeSourceDao())
        val prefsDataStore = UserPreferencesDataStore(context)
        backupRepository = BackupRepository(
            db,
            db.budgetCycleDao(),
            db.transactionDao(),
            db.categoryDao(),
            db.savingsDao(),
            db.incomeSourceDao(),
            prefsDataStore,
            CustomBackgroundStorage(context),
            ReminderScheduler(context)
        )
        recordExpenseUseCase = RecordExpenseUseCase(db, db.budgetCycleDao(), db.transactionDao(), db.categoryDao())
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
        db.incomeSourceDao().insertAll(DatabaseSeeder.defaultIncomeSources)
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

        // Reduce planned savings from 20_000 to 0 (reduction = 20_000, but available = 5_000) -> fails atomically
        val result = budgetRepository.updateCycleSavingsAllocation(cycleId, 0L)
        assertThat(result.isFailure).isTrue()
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(5_000L)
        assertThat(budgetRepository.getCycleById(cycleId)!!.savingsAllocationMinor).isEqualTo(20_000L)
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

        // Active cycle cannot be deleted directly
        assertThat(budgetRepository.deleteCycle(cycleId).isFailure).isTrue()

        // Complete via rollover, then delete completed cycle
        cycleRolloverUseCase(
            previousCycleId = cycleId,
            rolloverOption = RolloverOption.KEEP_SEPARATE,
            targetSavingsAccountId = null,
            newStartDateEpochDay = 107L,
            durationDays = 7,
            newIncomeMinor = 100_000L,
            newSavingsAllocationMinor = 0L
        )
        assertThat(budgetRepository.deleteCycle(cycleId).isSuccess).isTrue()
        assertThat(budgetRepository.getCycleById(cycleId)).isNull()
        assertThat(transactionRepository.getByCycle(cycleId)).isEmpty()
        // Savings history and balance are preserved (unlinked from deleted cycle)
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(20_000L)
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
        recordIncomeUseCase.deleteIncome(txId).getOrThrow()
        cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.totalIncomeMinor).isEqualTo(100_000L)
        assertThat(cycle.extraBudgetAllocationMinor).isEqualTo(0L)
    }

    @Test
    fun `edit and delete SAVINGS and SPLIT income keeps cycle and savings ledger in sync`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val incomeCatId = db.categoryDao().getAll().last().id
        val primaryAccId = savingsRepository.getPrimaryAccountId()!!
        val secondAccId = savingsRepository.createGoal("Travel", 50_000L)

        // 1. Record SPLIT income (50_000 total: 15_000 to Travel savings, 35_000 to spending)
        val txId = recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 50_000L,
            categoryId = incomeCatId,
            sourceName = "Bonus",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SPLIT,
            savingsPortionMinor = 15_000L,
            targetSavingsAccountId = secondAccId
        ).getOrThrow()

        var cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.totalIncomeMinor).isEqualTo(150_000L)
        assertThat(cycle.extraBudgetAllocationMinor).isEqualTo(35_000L)
        assertThat(cycle.savingsAllocationMinor).isEqualTo(35_000L)
        assertThat(db.savingsDao().getAccountBalance(secondAccId)).isEqualTo(15_000L)
        assertThat(db.transactionDao().getById(txId)!!.incomeSavingsMinor).isEqualTo(15_000L)

        // 2. Edit SPLIT income to SAVINGS (60_000 total, moved to primary account)
        recordIncomeUseCase(
            existingTransactionId = txId,
            cycleId = cycleId,
            amountMinor = 60_000L,
            categoryId = incomeCatId,
            sourceName = "Bonus",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SAVINGS,
            targetSavingsAccountId = primaryAccId
        ).getOrThrow()

        cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.totalIncomeMinor).isEqualTo(160_000L)
        assertThat(cycle.extraBudgetAllocationMinor).isEqualTo(0L)
        assertThat(cycle.savingsAllocationMinor).isEqualTo(80_000L)
        assertThat(db.savingsDao().getAccountBalance(secondAccId)).isEqualTo(0L)
        assertThat(db.savingsDao().getAccountBalance(primaryAccId)).isEqualTo(80_000L)

        // 3. Delete SAVINGS income -> reverses cycle and savings ledger
        recordIncomeUseCase.deleteIncome(txId).getOrThrow()
        cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.totalIncomeMinor).isEqualTo(100_000L)
        assertThat(cycle.extraBudgetAllocationMinor).isEqualTo(0L)
        assertThat(cycle.savingsAllocationMinor).isEqualTo(20_000L)
        assertThat(db.savingsDao().getAccountBalance(primaryAccId)).isEqualTo(20_000L)
        assertThat(db.savingsDao().getBySourceTransactionId(txId)).isNull()
    }

    @Test
    fun `moving SPLIT income between cycles updates both cycles and savings ledger`() = runTest {
        seedDefaults()
        val cycle1 = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val cycle2 = cycleRolloverUseCase(
            previousCycleId = cycle1,
            rolloverOption = RolloverOption.KEEP_SEPARATE,
            targetSavingsAccountId = null,
            newStartDateEpochDay = 107L,
            durationDays = 7,
            newIncomeMinor = 100_000L,
            newSavingsAllocationMinor = 10_000L
        )
        val incomeCatId = db.categoryDao().getAll().last().id
        val accId = savingsRepository.getPrimaryAccountId()!!

        val txId = recordIncomeUseCase(
            cycleId = cycle1,
            amountMinor = 40_000L,
            categoryId = incomeCatId,
            sourceName = "Freelance",
            description = "",
            dateEpochDay = 102L,
            allocation = IncomeAllocation.SPLIT,
            savingsPortionMinor = 10_000L,
            targetSavingsAccountId = accId
        ).getOrThrow()

        // Move to cycle2 with updated split
        recordIncomeUseCase(
            existingTransactionId = txId,
            cycleId = cycle2,
            amountMinor = 40_000L,
            categoryId = incomeCatId,
            sourceName = "Freelance",
            description = "",
            dateEpochDay = 108L,
            allocation = IncomeAllocation.SPLIT,
            savingsPortionMinor = 25_000L,
            targetSavingsAccountId = accId
        ).getOrThrow()

        val c1 = budgetRepository.getCycleById(cycle1)!!
        val c2 = budgetRepository.getCycleById(cycle2)!!
        assertThat(c1.totalIncomeMinor).isEqualTo(100_000L)
        assertThat(c1.extraBudgetAllocationMinor).isEqualTo(0L)
        assertThat(c1.savingsAllocationMinor).isEqualTo(20_000L)

        assertThat(c2.totalIncomeMinor).isEqualTo(140_000L)
        assertThat(c2.extraBudgetAllocationMinor).isEqualTo(15_000L)
        assertThat(c2.savingsAllocationMinor).isEqualTo(35_000L)
        assertThat(db.savingsDao().getBySourceTransactionId(txId)!!.budgetCycleId).isEqualTo(cycle2)
        assertThat(db.savingsDao().getAccountBalance(accId)).isEqualTo(55_000L)
    }

    @Test
    fun `deleting a cycle after withdrawal and ADD_TO_SAVINGS rollover preserves savings balance`() = runTest {
        seedDefaults()
        val cycle1 = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val accId = savingsRepository.getPrimaryAccountId()!!

        // Roll over cycle1 leftover (80_000) to savings
        cycleRolloverUseCase(
            previousCycleId = cycle1,
            rolloverOption = RolloverOption.ADD_TO_SAVINGS,
            targetSavingsAccountId = accId,
            newStartDateEpochDay = 107L,
            durationDays = 7,
            newIncomeMinor = 100_000L,
            newSavingsAllocationMinor = 10_000L
        )
        // Balance = 20_000 + 80_000 + 10_000 = 110_000
        savingsRepository.recordSavingsTransaction(
            accountId = accId,
            amountMinor = 50_000L,
            type = SavingsTransactionType.WITHDRAWAL,
            dateEpochDay = 108L,
            description = "Emergency"
        ).getOrThrow()

        budgetRepository.deleteCycle(cycle1)
        assertThat(budgetRepository.getCycleById(cycle1)).isNull()
        assertThat(db.savingsDao().getAccountBalance(accId)).isEqualTo(60_000L)
    }

    @Test
    fun `savings delete guards block system entries, last goal, and negative balances`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val accId = savingsRepository.getPrimaryAccountId()!!

        // Cannot delete last goal
        assertThat(savingsRepository.deleteGoal(accId).isFailure).isTrue()

        // Create second goal and link an allocation to active cycle -> still blocked
        val acc2 = savingsRepository.createGoal("Goal 2", 50_000L)
        assertThat(savingsRepository.deleteGoal(acc2).isSuccess).isTrue()

        // Cannot delete ALLOCATION entry directly
        val allocTx = db.savingsDao().getPositiveTransactionsForCycle(cycleId).first()
        assertThat(savingsRepository.deleteTransaction(allocTx.id).isFailure).isTrue()

        // Manual deposit + withdrawal -> deleting deposit would go negative, so blocked
        val depId = savingsRepository.recordSavingsTransaction(
            accountId = accId,
            amountMinor = 30_000L,
            type = SavingsTransactionType.DEPOSIT,
            dateEpochDay = 102L,
            description = "Manual"
        ).getOrThrow()
        savingsRepository.recordSavingsTransaction(
            accountId = accId,
            amountMinor = 45_000L,
            type = SavingsTransactionType.WITHDRAWAL,
            dateEpochDay = 103L,
            description = "Withdraw"
        ).getOrThrow()
        // Balance = 20_000 + 30_000 - 45_000 = 5_000; deleting 30_000 deposit would leave -25_000
        assertThat(savingsRepository.deleteTransaction(depId).isFailure).isTrue()
        assertThat(db.savingsDao().getAccountBalance(accId)).isEqualTo(5_000L)
    }

    @Test
    fun `activating another cycle or completing only active cycle via edit is blocked`() = runTest {
        seedDefaults()
        val cycle1 = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val cycle2 = cycleRolloverUseCase(
            previousCycleId = cycle1,
            rolloverOption = RolloverOption.KEEP_SEPARATE,
            targetSavingsAccountId = null,
            newStartDateEpochDay = 107L,
            durationDays = 7,
            newIncomeMinor = 100_000L,
            newSavingsAllocationMinor = 10_000L
        )

        // Trying to set cycle1 ACTIVE while cycle2 is ACTIVE fails
        assertThat(budgetRepository.setCycleActive(cycle1).isFailure).isTrue()
        val c1 = budgetRepository.getCycleById(cycle1)!!
        assertThat(
            budgetRepository.updateCycleDetails(
                cycleId = cycle1,
                startDateEpochDay = c1.startDateEpochDay,
                endDateEpochDay = c1.endDateEpochDay,
                totalIncomeMinor = c1.totalIncomeMinor,
                savingsAllocationMinor = c1.savingsAllocationMinor,
                carryForwardMinor = c1.carryForwardMinor,
                status = CycleStatus.ACTIVE
            ).isFailure
        ).isTrue()

        // Trying to complete the only active cycle (cycle2) fails
        val c2 = budgetRepository.getCycleById(cycle2)!!
        assertThat(
            budgetRepository.updateCycleDetails(
                cycleId = cycle2,
                startDateEpochDay = c2.startDateEpochDay,
                endDateEpochDay = c2.endDateEpochDay,
                totalIncomeMinor = c2.totalIncomeMinor,
                savingsAllocationMinor = c2.savingsAllocationMinor,
                carryForwardMinor = c2.carryForwardMinor,
                status = CycleStatus.COMPLETED
            ).isFailure
        ).isTrue()
        assertThat(budgetRepository.getActiveCycle()!!.id).isEqualTo(cycle2)
    }

    @Test
    fun `updateCycleDetails fails atomically when no savings account or insufficient balance`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val accId = savingsRepository.getPrimaryAccountId()!!

        // Withdraw 15_000 leaving 5_000 in savings
        savingsRepository.recordSavingsTransaction(
            accountId = accId,
            amountMinor = 15_000L,
            type = SavingsTransactionType.WITHDRAWAL,
            dateEpochDay = 101L,
            description = "Withdraw"
        ).getOrThrow()

        // Reducing cycle savings from 20_000 to 0 needs 20_000, only 5_000 available -> fails and leaves cycle untouched
        val cycle = budgetRepository.getCycleById(cycleId)!!
        val res = budgetRepository.updateCycleDetails(
            cycleId = cycleId,
            startDateEpochDay = cycle.startDateEpochDay,
            endDateEpochDay = cycle.endDateEpochDay,
            totalIncomeMinor = cycle.totalIncomeMinor,
            savingsAllocationMinor = 0L,
            carryForwardMinor = cycle.carryForwardMinor,
            status = cycle.status
        )
        assertThat(res.isFailure).isTrue()
        assertThat(budgetRepository.getCycleById(cycleId)!!.savingsAllocationMinor).isEqualTo(20_000L)

        // When no savings account exists, increasing savings from 0 fails
        db.savingsDao().deleteAllTransactions()
        db.savingsDao().deleteAllAccounts()
        val cycleNoAcc = budgetRepository.createInitialCycle(107L, 7, 100_000L, 0L)
        val cNoAcc = budgetRepository.getCycleById(cycleNoAcc)!!
        val noAccRes = budgetRepository.updateCycleDetails(
            cycleId = cycleNoAcc,
            startDateEpochDay = cNoAcc.startDateEpochDay,
            endDateEpochDay = cNoAcc.endDateEpochDay,
            totalIncomeMinor = cNoAcc.totalIncomeMinor,
            savingsAllocationMinor = 10_000L,
            carryForwardMinor = 0L,
            status = cNoAcc.status
        )
        assertThat(noAccRes.isFailure).isTrue()
        assertThat(budgetRepository.getCycleById(cycleNoAcc)!!.savingsAllocationMinor).isEqualTo(0L)
    }

    @Test
    fun `editing in-use custom category type is blocked`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val catId = categoryRepository.addCustomCategory("Pet Care", "pets", "#2563EB", TransactionType.EXPENSE).getOrThrow()
        val cat = db.categoryDao().getById(catId)!!

        recordExpenseUseCase.saveExpense(
            cycleId = cycleId,
            amountMinor = 5_000L,
            categoryId = catId,
            title = "Cat Food",
            description = "",
            dateEpochDay = 101L,
            paymentMethod = "Cash",
            notes = ""
        ).getOrThrow()

        val updateRes = categoryRepository.updateCategory(cat.copy(type = TransactionType.INCOME))
        assertThat(updateRes.isFailure).isTrue()
        assertThat(db.categoryDao().getById(catId)!!.type).isEqualTo(TransactionType.EXPENSE)
    }

    @Test
    fun `backup restore and reset preserve and clear custom income sources and guard defaults`() = runTest {
        seedDefaults()
        val defaultSrc = db.incomeSourceDao().getAll().first { it.isDefault }
        assertThat(categoryRepository.deleteIncomeSource(defaultSrc).isFailure).isTrue()

        categoryRepository.addIncomeSource("Scholarship").getOrThrow()
        assertThat(categoryRepository.addIncomeSource("scholarship").isFailure).isTrue()

        val json = backupRepository.exportJson()

        // Wipe and restore
        backupRepository.resetAllData()
        assertThat(db.incomeSourceDao().getAll().none { it.name == "Scholarship" }).isTrue()
        assertThat(db.incomeSourceDao().getAll().count { it.isDefault }).isEqualTo(DatabaseSeeder.defaultIncomeSources.size)

        backupRepository.restoreFromJson(json).getOrThrow()
        assertThat(db.incomeSourceDao().getAll().any { it.name == "Scholarship" }).isTrue()
    }

    @Test
    fun `MIGRATION_1_2 links legacy SAVINGS and SPLIT income to existing savings deposits`() = runTest {
        val dbName = "migration-test-1-2.db"
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.deleteDatabase(dbName)

        // Create a v1 database manually and insert pre-existing SAVINGS & SPLIT income + deposits
        val v1Helper = object : android.database.sqlite.SQLiteOpenHelper(context, dbName, null, 1) {
            override fun onCreate(sqLiteDb: android.database.sqlite.SQLiteDatabase) {
                sqLiteDb.execSQL(
                    """
                    CREATE TABLE budget_cycles (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        startDateEpochDay INTEGER NOT NULL,
                        endDateEpochDay INTEGER NOT NULL,
                        totalIncomeMinor INTEGER NOT NULL,
                        savingsAllocationMinor INTEGER NOT NULL,
                        initialSpendingBudgetMinor INTEGER NOT NULL,
                        carryForwardMinor INTEGER NOT NULL,
                        extraBudgetAllocationMinor INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        createdAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                sqLiteDb.execSQL(
                    """
                    CREATE TABLE categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        iconKey TEXT NOT NULL,
                        colorHex TEXT NOT NULL,
                        type TEXT NOT NULL,
                        isCustom INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                sqLiteDb.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `transactions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `budgetCycleId` INTEGER NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `transactionDateEpochDay` INTEGER NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `incomeAllocation` TEXT,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        FOREIGN KEY(`budgetCycleId`) REFERENCES `budget_cycles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_budgetCycleId` ON `transactions` (`budgetCycleId`)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transactionDateEpochDay` ON `transactions` (`transactionDateEpochDay`)")
                sqLiteDb.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_accounts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `targetAmountMinor` INTEGER NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                sqLiteDb.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_transactions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `savingsAccountId` INTEGER NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `description` TEXT NOT NULL,
                        `budgetCycleId` INTEGER,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        FOREIGN KEY(`savingsAccountId`) REFERENCES `savings_accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`budgetCycleId`) REFERENCES `budget_cycles`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_transactions_savingsAccountId` ON `savings_transactions` (`savingsAccountId`)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_transactions_budgetCycleId` ON `savings_transactions` (`budgetCycleId`)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_transactions_dateEpochDay` ON `savings_transactions` (`dateEpochDay`)")
                sqLiteDb.execSQL(
                    """
                    CREATE TABLE income_sources (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        iconKey TEXT NOT NULL,
                        isDefault INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                sqLiteDb.execSQL("INSERT INTO budget_cycles VALUES (1, 100, 106, 190000, 65000, 80000, 0, 25000, 'ACTIVE', 1)")
                sqLiteDb.execSQL("INSERT INTO categories VALUES (1, 'Salary', 'work', '#16A34A', 'INCOME', 0)")
                sqLiteDb.execSQL("INSERT INTO savings_accounts VALUES (1, 'Main', 100000, 'savings', 1)")
                // Legacy SAVINGS income (30_000) and SPLIT income (40_000 total, 15_000 savings)
                sqLiteDb.execSQL("INSERT INTO transactions VALUES (10, 1, 30000, 'INCOME', 1, 'Gift', '', 101, '', '', 'SAVINGS', 10, 10)")
                sqLiteDb.execSQL("INSERT INTO transactions VALUES (11, 1, 40000, 'INCOME', 1, 'Freelance', '', 102, '', '', 'SPLIT', 20, 20)")
                sqLiteDb.execSQL("INSERT INTO savings_transactions VALUES (100, 1, 20000, 'ALLOCATION', 100, 'Weekly savings allocation', 1, 1)")
                sqLiteDb.execSQL("INSERT INTO savings_transactions VALUES (101, 1, 30000, 'DEPOSIT', 101, 'From income: Gift', 1, 10)")
                sqLiteDb.execSQL("INSERT INTO savings_transactions VALUES (102, 1, 15000, 'DEPOSIT', 102, 'From income: Freelance', 1, 20)")
            }
            override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, oldV: Int, newV: Int) {}
        }
        v1Helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, WeekWiseDatabase::class.java, dbName)
            .addMigrations(
                com.weekwise.app.di.DatabaseModule.MIGRATION_1_2,
                com.weekwise.app.di.DatabaseModule.MIGRATION_2_3
            )
            .allowMainThreadQueries()
            .build()

        val tx10 = migratedDb.transactionDao().getById(10L)!!
        val tx11 = migratedDb.transactionDao().getById(11L)!!
        assertThat(tx10.incomeSavingsMinor).isEqualTo(30_000L)
        assertThat(tx10.targetSavingsAccountId).isEqualTo(1L)
        assertThat(tx11.incomeSavingsMinor).isEqualTo(15_000L)
        assertThat(tx11.targetSavingsAccountId).isEqualTo(1L)
        assertThat(migratedDb.savingsDao().getBySourceTransactionId(10L)!!.id).isEqualTo(101L)
        assertThat(migratedDb.savingsDao().getBySourceTransactionId(11L)!!.id).isEqualTo(102L)
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `restoring v1 backup links SAVINGS and SPLIT income so edit and delete stay in sync`() = runTest {
        seedDefaults()
        val v1Json = """
            {
              "version": 1,
              "categories": [
                {"id": 1, "name": "Salary", "iconKey": "work", "colorHex": "#16A34A", "type": "INCOME", "isCustom": false}
              ],
              "budgetCycles": [
                {"id": 1, "startDateEpochDay": 100, "endDateEpochDay": 106, "totalIncomeMinor": 170000, "savingsAllocationMinor": 55000, "initialSpendingBudgetMinor": 80000, "carryForwardMinor": 0, "extraBudgetAllocationMinor": 35000, "status": "ACTIVE", "createdAtEpochMs": 1}
              ],
              "transactions": [
                {"id": 10, "budgetCycleId": 1, "amountMinor": 20000, "type": "INCOME", "categoryId": 1, "title": "Gift", "description": "", "transactionDateEpochDay": 101, "paymentMethod": "", "notes": "", "incomeAllocation": "SAVINGS", "createdAtEpochMs": 10, "updatedAtEpochMs": 10},
                {"id": 11, "budgetCycleId": 1, "amountMinor": 50000, "type": "INCOME", "categoryId": 1, "title": "Bonus", "description": "", "transactionDateEpochDay": 102, "paymentMethod": "", "notes": "", "incomeAllocation": "SPLIT", "createdAtEpochMs": 20, "updatedAtEpochMs": 20}
              ],
              "savingsAccounts": [
                {"id": 1, "name": "Main", "targetAmountMinor": 100000, "iconKey": "savings", "createdAtEpochMs": 1}
              ],
              "savingsTransactions": [
                {"id": 100, "savingsAccountId": 1, "amountMinor": 20000, "type": "ALLOCATION", "dateEpochDay": 100, "description": "Weekly savings allocation", "budgetCycleId": 1, "createdAtEpochMs": 1},
                {"id": 101, "savingsAccountId": 1, "amountMinor": 20000, "type": "DEPOSIT", "dateEpochDay": 101, "description": "From income: Gift", "budgetCycleId": 1, "createdAtEpochMs": 10},
                {"id": 102, "savingsAccountId": 1, "amountMinor": 15000, "type": "DEPOSIT", "dateEpochDay": 102, "description": "From income: Bonus", "budgetCycleId": 1, "createdAtEpochMs": 20}
              ]
            }
        """.trimIndent()

        backupRepository.restoreFromJson(v1Json).getOrThrow()
        assertThat(db.transactionDao().getById(11L)!!.incomeSavingsMinor).isEqualTo(15_000L)
        assertThat(db.savingsDao().getBySourceTransactionId(10L)!!.id).isEqualTo(101L)

        // Delete legacy SAVINGS income -> removes linked deposit and cycle allocation
        recordIncomeUseCase.deleteIncome(10L).getOrThrow()
        assertThat(db.savingsDao().getAccountBalance(1L)).isEqualTo(35_000L)
        assertThat(budgetRepository.getCycleById(1L)!!.savingsAllocationMinor).isEqualTo(35_000L)
    }

    @Test
    fun `deleting cycle-generated WITHDRAWAL directly is blocked`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 30_000L)
        budgetRepository.updateCycleSavingsAllocation(cycleId, 10_000L).getOrThrow()

        val cycleWithdrawal = db.savingsDao().getAllTransactions()
            .first { it.budgetCycleId == cycleId && it.type == SavingsTransactionType.WITHDRAWAL }
        assertThat(savingsRepository.deleteTransaction(cycleWithdrawal.id).isFailure).isTrue()
        assertThat(savingsRepository.observeTotalSavingsBalance().first()).isEqualTo(10_000L)
    }

    @Test
    fun `deleteIncome rolls back linked savings deletion when cycle totals are inconsistent`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val incomeCatId = db.categoryDao().getAll().last().id
        val accId = savingsRepository.getPrimaryAccountId()!!

        val txId = recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 30_000L,
            categoryId = incomeCatId,
            sourceName = "Bonus",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SAVINGS,
            targetSavingsAccountId = accId
        ).getOrThrow()

        // Corrupt cycle totals directly to simulate inconsistency
        val cycle = budgetRepository.getCycleById(cycleId)!!
        db.budgetCycleDao().update(cycle.copy(savingsAllocationMinor = 0L))

        val res = recordIncomeUseCase.deleteIncome(txId)
        assertThat(res.isFailure).isTrue()
        // Linked savings deposit must still exist (transaction rolled back)
        assertThat(db.savingsDao().getBySourceTransactionId(txId)).isNotNull()
        assertThat(db.transactionDao().getById(txId)).isNotNull()
        assertThat(db.savingsDao().getAccountBalance(accId)).isEqualTo(50_000L)
    }

    @Test
    fun `editing cycle savings preserves extraBudgetAllocationMinor so extra income remains editable`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val incomeCatId = db.categoryDao().getAll().last().id

        val txId = recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 10_000L,
            categoryId = incomeCatId,
            sourceName = "Freelance",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SPENDING
        ).getOrThrow()

        // Edit cycle savings from 20k to 30k
        budgetRepository.updateCycleSavingsAllocation(cycleId, 30_000L).getOrThrow()
        var cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.extraBudgetAllocationMinor).isEqualTo(10_000L)
        assertThat(cycle.initialSpendingBudgetMinor).isEqualTo(70_000L)

        // Delete extra income -> succeeds cleanly!
        recordIncomeUseCase.deleteIncome(txId).getOrThrow()
        cycle = budgetRepository.getCycleById(cycleId)!!
        assertThat(cycle.totalIncomeMinor).isEqualTo(100_000L)
        assertThat(cycle.extraBudgetAllocationMinor).isEqualTo(0L)
        assertThat(cycle.initialSpendingBudgetMinor).isEqualTo(70_000L)
    }

    @Test
    fun `deleting active cycle and reactivating completed cycle after ADD_TO_SAVINGS are blocked`() = runTest {
        seedDefaults()
        val cycle1 = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        assertThat(budgetRepository.deleteCycle(cycle1).isFailure).isTrue()

        val cycle2 = cycleRolloverUseCase(
            previousCycleId = cycle1,
            rolloverOption = RolloverOption.ADD_TO_SAVINGS,
            targetSavingsAccountId = null,
            newStartDateEpochDay = 107L,
            durationDays = 7,
            newIncomeMinor = 100_000L,
            newSavingsAllocationMinor = 10_000L
        )
        assertThat(budgetRepository.setCycleActive(cycle1).isFailure).isTrue()
        val c1 = budgetRepository.getCycleById(cycle1)!!
        assertThat(
            budgetRepository.updateCycleDetails(
                cycleId = cycle1,
                startDateEpochDay = c1.startDateEpochDay,
                endDateEpochDay = c1.endDateEpochDay,
                totalIncomeMinor = c1.totalIncomeMinor,
                savingsAllocationMinor = c1.savingsAllocationMinor,
                carryForwardMinor = c1.carryForwardMinor,
                status = CycleStatus.ACTIVE
            ).isFailure
        ).isTrue()
        assertThat(budgetRepository.getActiveCycle()!!.id).isEqualTo(cycle2)
    }

    @Test
    fun `deleting a goal referenced by a completed-cycle income transaction is blocked`() = runTest {
        seedDefaults()
        val cycle1 = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val incomeCatId = db.categoryDao().getAll().last().id
        val secondGoalId = savingsRepository.createGoal("Travel", 50_000L)

        recordIncomeUseCase(
            cycleId = cycle1,
            amountMinor = 25_000L,
            categoryId = incomeCatId,
            sourceName = "Gift",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SAVINGS,
            targetSavingsAccountId = secondGoalId
        ).getOrThrow()

        cycleRolloverUseCase(
            previousCycleId = cycle1,
            rolloverOption = RolloverOption.KEEP_SEPARATE,
            targetSavingsAccountId = null,
            newStartDateEpochDay = 107L,
            durationDays = 7,
            newIncomeMinor = 100_000L,
            newSavingsAllocationMinor = 10_000L
        )

        assertThat(savingsRepository.deleteGoal(secondGoalId).isFailure).isTrue()
        assertThat(db.savingsDao().getAccountById(secondGoalId)).isNotNull()
    }

    @Test
    fun `resetAllData does not duplicate default categories across repeated resets`() = runTest {
        seedDefaults()
        val expectedCount = (DatabaseSeeder.defaultExpenseCategories + DatabaseSeeder.defaultIncomeCategories).size
        assertThat(db.categoryDao().getAll()).hasSize(expectedCount)

        backupRepository.resetAllData()
        assertThat(db.categoryDao().getAll()).hasSize(expectedCount)

        backupRepository.resetAllData()
        assertThat(db.categoryDao().getAll()).hasSize(expectedCount)
    }

    @Test
    fun `exportJson and restoreFromJson round-trip preserves data and preferences`() = runTest {
        seedDefaults()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefsDataStore = UserPreferencesDataStore(context)
        prefsDataStore.updateProfile("Tester", "USD")
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 150_000L, 40_000L)
        val catId = db.categoryDao().getAll().first().id
        recordExpenseUseCase.saveExpense(
            cycleId = cycleId,
            amountMinor = 12_500L,
            categoryId = catId,
            title = "Lunch",
            description = "",
            dateEpochDay = 101L,
            paymentMethod = "Card",
            notes = ""
        )

        val json = backupRepository.exportJson()
        backupRepository.resetAllData()
        assertThat(budgetRepository.getActiveCycle()).isNull()

        val restoreResult = backupRepository.restoreFromJson(json)
        assertThat(restoreResult.isSuccess).isTrue()
        assertThat(budgetRepository.getActiveCycle()?.totalIncomeMinor).isEqualTo(150_000L)
        assertThat(db.transactionDao().getAllRaw()).hasSize(1)
        val restoredPrefs = prefsDataStore.preferences.first()
        assertThat(restoredPrefs.currencyCode).isEqualTo("USD")
        assertThat(restoredPrefs.onboardingCompleted).isTrue()
    }

    @Test
    fun `restoreFromJson fails safely on invalid enum without wiping existing data`() = runTest {
        seedDefaults()
        budgetRepository.createInitialCycle(100L, 7, 120_000L, 20_000L)
        val badJson = """
            {
              "budgetCycles": [{
                "id": 1, "startDateEpochDay": 100, "endDateEpochDay": 106,
                "totalIncomeMinor": 1000, "savingsAllocationMinor": 100,
                "initialSpendingBudgetMinor": 900, "status": "BOGUS", "createdAtEpochMs": 1
              }],
              "transactions": [], "savingsAccounts": [], "savingsTransactions": []
            }
        """.trimIndent()

        val result = backupRepository.restoreFromJson(badJson)
        assertThat(result.isFailure).isTrue()
        assertThat(budgetRepository.getActiveCycle()?.totalIncomeMinor).isEqualTo(120_000L)
    }

    @Test
    fun `updateCycleSavingsAllocation rejects reducing spending budget below extra spending income`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val incomeCatId = db.categoryDao().getAll().last().id

        recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 30_000L,
            categoryId = incomeCatId,
            sourceName = "Bonus",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SPENDING
        ).getOrThrow()

        // Total income is 130_000, extra spending is 30_000. Setting savings to 110_000 leaves only 20_000 < 30_000.
        val result = budgetRepository.updateCycleSavingsAllocation(cycleId, 110_000L)
        assertThat(result.isFailure).isTrue()
    }

    @Test
    fun `recordExpenseUseCase rejects income category and rejects deleting income entry`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val incomeCatId = db.categoryDao().getAll().last { it.type == TransactionType.INCOME }.id

        val badExpense = recordExpenseUseCase.saveExpense(
            cycleId = cycleId,
            amountMinor = 5_000L,
            categoryId = incomeCatId,
            title = "Wrong cat",
            description = "",
            dateEpochDay = 101L,
            paymentMethod = "Cash",
            notes = ""
        )
        assertThat(badExpense.isFailure).isTrue()

        val incomeId = recordIncomeUseCase(
            cycleId = cycleId,
            amountMinor = 10_000L,
            categoryId = incomeCatId,
            sourceName = "Gift",
            description = "",
            dateEpochDay = 101L,
            allocation = IncomeAllocation.SPENDING
        ).getOrThrow()

        assertThat(recordExpenseUseCase.deleteExpense(incomeId).isFailure).isTrue()
        assertThat(db.transactionDao().getById(incomeId)).isNotNull()
    }

    @Test
    fun `MIGRATION_2_3 adds indices and validates schema cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "test_migration_2_3.db"
        context.deleteDatabase(dbName)

        val v2Helper = object : android.database.sqlite.SQLiteOpenHelper(context, dbName, null, 2) {
            override fun onCreate(sqLiteDb: android.database.sqlite.SQLiteDatabase) {
                sqLiteDb.execSQL("CREATE TABLE IF NOT EXISTS budget_cycles (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, startDateEpochDay INTEGER NOT NULL, endDateEpochDay INTEGER NOT NULL, totalIncomeMinor INTEGER NOT NULL, savingsAllocationMinor INTEGER NOT NULL, initialSpendingBudgetMinor INTEGER NOT NULL, carryForwardMinor INTEGER NOT NULL, extraBudgetAllocationMinor INTEGER NOT NULL, status TEXT NOT NULL, createdAtEpochMs INTEGER NOT NULL)")
                sqLiteDb.execSQL("CREATE TABLE IF NOT EXISTS categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, iconKey TEXT NOT NULL, colorHex TEXT NOT NULL, type TEXT NOT NULL, isCustom INTEGER NOT NULL)")
                sqLiteDb.execSQL("CREATE TABLE IF NOT EXISTS savings_accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, targetAmountMinor INTEGER NOT NULL, iconKey TEXT NOT NULL, createdAtEpochMs INTEGER NOT NULL)")
                sqLiteDb.execSQL("CREATE TABLE IF NOT EXISTS income_sources (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, iconKey TEXT NOT NULL, isDefault INTEGER NOT NULL)")
                sqLiteDb.execSQL("CREATE TABLE IF NOT EXISTS transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, budgetCycleId INTEGER NOT NULL, amountMinor INTEGER NOT NULL, type TEXT NOT NULL, categoryId INTEGER NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL, transactionDateEpochDay INTEGER NOT NULL, paymentMethod TEXT NOT NULL, notes TEXT NOT NULL, incomeAllocation TEXT, incomeSavingsMinor INTEGER NOT NULL DEFAULT 0, targetSavingsAccountId INTEGER DEFAULT NULL, createdAtEpochMs INTEGER NOT NULL, updatedAtEpochMs INTEGER NOT NULL, FOREIGN KEY(budgetCycleId) REFERENCES budget_cycles(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_budgetCycleId ON transactions(budgetCycleId)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_categoryId ON transactions(categoryId)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transactionDateEpochDay ON transactions(transactionDateEpochDay)")
                sqLiteDb.execSQL("CREATE TABLE IF NOT EXISTS savings_transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, savingsAccountId INTEGER NOT NULL, amountMinor INTEGER NOT NULL, type TEXT NOT NULL, dateEpochDay INTEGER NOT NULL, description TEXT NOT NULL, budgetCycleId INTEGER, sourceTransactionId INTEGER DEFAULT NULL, createdAtEpochMs INTEGER NOT NULL, FOREIGN KEY(savingsAccountId) REFERENCES savings_accounts(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(budgetCycleId) REFERENCES budget_cycles(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS index_savings_transactions_savingsAccountId ON savings_transactions(savingsAccountId)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS index_savings_transactions_budgetCycleId ON savings_transactions(budgetCycleId)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS index_savings_transactions_dateEpochDay ON savings_transactions(dateEpochDay)")
                sqLiteDb.execSQL("CREATE INDEX IF NOT EXISTS index_savings_transactions_sourceTransactionId ON savings_transactions(sourceTransactionId)")
            }
            override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, oldV: Int, newV: Int) {}
        }
        v2Helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, WeekWiseDatabase::class.java, dbName)
            .addMigrations(com.weekwise.app.di.DatabaseModule.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        assertThat(migratedDb.budgetCycleDao().getAllCycles()).isEmpty()
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `exportTransactionsCsv escapes commas and quotes cleanly`() = runTest {
        seedDefaults()
        val cycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)
        val catId = db.categoryDao().getAll().first().id
        recordExpenseUseCase.saveExpense(
            cycleId = cycleId,
            amountMinor = 12_550L,
            categoryId = catId,
            title = "Coffee, \"Special\"",
            description = "",
            dateEpochDay = 101L,
            paymentMethod = "Card",
            notes = "Line1"
        ).getOrThrow()

        val csv = backupRepository.exportTransactionsCsv()
        val lines = csv.trim().lines()
        assertThat(lines).hasSize(2)
        assertThat(lines[0]).isEqualTo("Date,Type,Category,Title,Amount,PaymentMethod,Allocation,Notes")
        assertThat(lines[1]).contains("\"Coffee, \"\"Special\"\"\"")
        assertThat(lines[1]).contains("125.5")
    }

    @Test
    fun `cycle rollover supports custom durations up to 365 days`() = runTest {
        seedDefaults()
        val firstCycleId = budgetRepository.createInitialCycle(100L, 7, 100_000L, 20_000L)

        val nextCycleId = cycleRolloverUseCase(
            previousCycleId = firstCycleId,
            rolloverOption = RolloverOption.KEEP_SEPARATE,
            targetSavingsAccountId = null,
            newStartDateEpochDay = 107L,
            durationDays = 60,
            newIncomeMinor = 250_000L,
            newSavingsAllocationMinor = 50_000L
        )

        val nextCycle = db.budgetCycleDao().getCycleById(nextCycleId)!!
        assertThat(nextCycle.startDateEpochDay).isEqualTo(107L)
        assertThat(nextCycle.endDateEpochDay).isEqualTo(166L)
    }
}
