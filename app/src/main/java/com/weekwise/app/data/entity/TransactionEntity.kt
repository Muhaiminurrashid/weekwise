package com.weekwise.app.data.entity

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class TransactionType {
    EXPENSE, INCOME
}

enum class IncomeAllocation {
    SPENDING, SAVINGS, SPLIT
}

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = BudgetCycleEntity::class,
            parentColumns = ["id"],
            childColumns = ["budgetCycleId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["budgetCycleId"]),
        Index(value = ["categoryId"]),
        Index(value = ["transactionDateEpochDay"]),
        Index(value = ["targetSavingsAccountId"]),
        Index(value = ["budgetCycleId", "transactionDateEpochDay", "createdAtEpochMs"]),
        Index(value = ["budgetCycleId", "type"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val budgetCycleId: Long,
    val amountMinor: Long,
    val type: TransactionType,
    val categoryId: Long,
    val title: String,
    val description: String = "",
    val transactionDateEpochDay: Long,
    val paymentMethod: String = "",
    val notes: String = "",
    val incomeAllocation: IncomeAllocation? = null,
    val incomeSavingsMinor: Long = 0L,
    val targetSavingsAccountId: Long? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Immutable
data class TransactionWithCategory(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity
)
