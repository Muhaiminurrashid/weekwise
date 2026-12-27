package com.weekwise.app.domain.calculation

import com.google.common.truth.Truth.assertThat
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.TransactionEntity
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.entity.TransactionWithCategory
import com.weekwise.app.domain.model.BudgetHealth
import org.junit.Test

class FinancialCalculatorTest {

    private val foodCategory = CategoryEntity(
        id = 1L,
        name = "Food",
        iconKey = "restaurant",
        colorHex = "#EA580C",
        type = TransactionType.EXPENSE
    )

    private fun cycle(
        startDay: Long = 100L,
        endDay: Long = 106L,
        incomeMinor: Long = 150_000L,
        savingsMinor: Long = 40_000L,
        carryForwardMinor: Long = 0L,
        extraBudgetMinor: Long = 0L
    ): BudgetCycleEntity {
        val initialSpending = FinancialCalculator.calculateInitialSpendingBudget(incomeMinor, savingsMinor)
        return BudgetCycleEntity(
            id = 1L,
            startDateEpochDay = startDay,
            endDateEpochDay = endDay,
            totalIncomeMinor = incomeMinor,
            savingsAllocationMinor = savingsMinor,
            initialSpendingBudgetMinor = initialSpending,
            carryForwardMinor = carryForwardMinor,
            extraBudgetAllocationMinor = extraBudgetMinor,
            createdAtEpochMs = 1L
        )
    }

    private fun expense(
        id: Long,
        amountMinor: Long,
        day: Long
    ) = TransactionWithCategory(
        transaction = TransactionEntity(
            id = id,
            budgetCycleId = 1L,
            amountMinor = amountMinor,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            title = "Expense $id",
            transactionDateEpochDay = day,
            createdAtEpochMs = id,
            updatedAtEpochMs = id
        ),
        category = foodCategory
    )

    @Test
    fun `weekly income 1500 with 400 savings yields 1100 spending and 157_14 daily budget`() {
        val c = cycle(incomeMinor = 150_000L, savingsMinor = 40_000L)
        val metrics = FinancialCalculator.calculateCycleMetrics(c, emptyList(), todayEpochDay = 100L)

        assertThat(metrics.initialSpendingBudgetMinor).isEqualTo(110_000L)
        assertThat(metrics.remainingSpendingBudgetMinor).isEqualTo(110_000L)
        assertThat(metrics.remainingDays).isEqualTo(7)
        assertThat(metrics.recommendedDailyBudgetMinor).isEqualTo(15_714L) // 110000 / 7 = 15714 minor = ৳157.14
        assertThat(CurrencyFormatter.format(metrics.recommendedDailyBudgetMinor, "BDT"))
            .isEqualTo("৳157.14")
    }

    @Test
    fun `adding expense recalculates remaining and recommended daily budget`() {
        val c = cycle() // ৳1,100 spending, days 100..106
        // 3 days elapsed (100, 101, 102), today = 103 -> 4 remaining days (103, 104, 105, 106)
        val txs = listOf(
            expense(1L, 10_000L, 100L),
            expense(2L, 12_000L, 101L),
            expense(3L, 8_000L, 102L)
        )
        val metrics = FinancialCalculator.calculateCycleMetrics(c, txs, todayEpochDay = 103L)

        assertThat(metrics.totalExpensesMinor).isEqualTo(30_000L)
        assertThat(metrics.remainingSpendingBudgetMinor).isEqualTo(80_000L)
        assertThat(metrics.remainingDays).isEqualTo(4)
        assertThat(metrics.recommendedDailyBudgetMinor).isEqualTo(20_000L)
    }

    @Test
    fun `editing and deleting expenses updates metrics immediately`() {
        val c = cycle()
        val initial = listOf(expense(1L, 30_000L, 100L))
        val edited = listOf(expense(1L, 20_000L, 100L))

        val mInitial = FinancialCalculator.calculateCycleMetrics(c, initial, todayEpochDay = 100L)
        val mEdited = FinancialCalculator.calculateCycleMetrics(c, edited, todayEpochDay = 100L)
        val mDeleted = FinancialCalculator.calculateCycleMetrics(c, emptyList(), todayEpochDay = 100L)

        assertThat(mInitial.remainingSpendingBudgetMinor).isEqualTo(80_000L)
        assertThat(mEdited.remainingSpendingBudgetMinor).isEqualTo(90_000L)
        assertThat(mDeleted.remainingSpendingBudgetMinor).isEqualTo(110_000L)
    }

    @Test
    fun `carry forward and extra budget allocations increase available spending`() {
        val c = cycle(carryForwardMinor = 15_000L, extraBudgetMinor = 25_000L)
        val metrics = FinancialCalculator.calculateCycleMetrics(c, emptyList(), todayEpochDay = 100L)

        assertThat(metrics.totalAvailableSpendingBudgetMinor).isEqualTo(150_000L)
        assertThat(metrics.remainingSpendingBudgetMinor).isEqualTo(150_000L)
    }

    @Test
    fun `overspending produces negative remaining balance and OVERSPENDING health`() {
        val c = cycle(incomeMinor = 150_000L, savingsMinor = 40_000L)
        val txs = listOf(expense(1L, 125_000L, 100L))
        val metrics = FinancialCalculator.calculateCycleMetrics(c, txs, todayEpochDay = 100L)

        assertThat(metrics.remainingSpendingBudgetMinor).isEqualTo(-15_000L)
        assertThat(metrics.recommendedDailyBudgetMinor).isEqualTo(0L)
        assertThat(metrics.budgetHealth).isEqualTo(BudgetHealth.OVERSPENDING)
    }

    @Test
    fun `zero remaining days when cycle has ended returns 0 daily budget`() {
        val c = cycle(startDay = 100L, endDay = 106L)
        val metrics = FinancialCalculator.calculateCycleMetrics(c, emptyList(), todayEpochDay = 107L)

        assertThat(metrics.isCycleEnded).isTrue()
        assertThat(metrics.remainingDays).isEqualTo(0)
        assertThat(metrics.recommendedDailyBudgetMinor).isEqualTo(0L)
    }

    @Test
    fun `zero income and zero spending budget edge case does not crash`() {
        val c = cycle(incomeMinor = 0L, savingsMinor = 0L)
        val metrics = FinancialCalculator.calculateCycleMetrics(c, emptyList(), todayEpochDay = 100L)

        assertThat(metrics.initialSpendingBudgetMinor).isEqualTo(0L)
        assertThat(metrics.recommendedDailyBudgetMinor).isEqualTo(0L)
        assertThat(metrics.savingsRatePercentage).isEqualTo(0.0)
        assertThat(metrics.spentPercentage).isEqualTo(0.0)
    }

    @Test
    fun `historical transaction update reflects in daily series and category breakdown`() {
        val c = cycle(startDay = 100L, endDay = 106L)
        val txs = listOf(
            expense(1L, 10_000L, 100L),
            expense(2L, 15_000L, 100L),
            expense(3L, 5_000L, 102L)
        )
        val series = FinancialCalculator.buildDailySpendingSeries(c, txs)
        val breakdown = FinancialCalculator.buildCategoryBreakdown(txs)

        assertThat(series).hasSize(7)
        assertThat(series[0].amountMinor).isEqualTo(25_000L)
        assertThat(series[1].amountMinor).isEqualTo(0L)
        assertThat(series[2].amountMinor).isEqualTo(5_000L)
        assertThat(breakdown).hasSize(1)
        assertThat(breakdown[0].totalAmountMinor).isEqualTo(30_000L)
        assertThat(breakdown[0].transactionCount).isEqualTo(3)
    }
}
