package com.weekwise.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CycleStatus {
    ACTIVE, COMPLETED, ARCHIVED
}

@Entity(tableName = "budget_cycles")
data class BudgetCycleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val totalIncomeMinor: Long,
    val savingsAllocationMinor: Long,
    val initialSpendingBudgetMinor: Long,
    val carryForwardMinor: Long = 0L,
    val extraBudgetAllocationMinor: Long = 0L,
    val status: CycleStatus = CycleStatus.ACTIVE,
    val createdAtEpochMs: Long
)
