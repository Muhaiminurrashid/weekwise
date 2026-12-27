package com.weekwise.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "savings_accounts")
data class SavingsAccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val targetAmountMinor: Long,
    val iconKey: String = "savings",
    val createdAtEpochMs: Long
)

enum class SavingsTransactionType {
    ALLOCATION, DEPOSIT, WITHDRAWAL, ROLLOVER
}

@Entity(
    tableName = "savings_transactions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["savingsAccountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = BudgetCycleEntity::class,
            parentColumns = ["id"],
            childColumns = ["budgetCycleId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["savingsAccountId"]),
        Index(value = ["budgetCycleId"]),
        Index(value = ["dateEpochDay"]),
        Index(value = ["sourceTransactionId"]),
        Index(value = ["savingsAccountId", "dateEpochDay", "createdAtEpochMs"]),
        Index(value = ["budgetCycleId", "type"])
    ]
)
data class SavingsTransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val savingsAccountId: Long,
    val amountMinor: Long,
    val type: SavingsTransactionType,
    val dateEpochDay: Long,
    val description: String = "",
    val budgetCycleId: Long? = null,
    val sourceTransactionId: Long? = null,
    val createdAtEpochMs: Long
)

data class SavingsAccountSummary(
    val id: Long,
    val name: String,
    val targetAmountMinor: Long,
    val iconKey: String,
    val createdAtEpochMs: Long,
    val currentBalanceMinor: Long
)
