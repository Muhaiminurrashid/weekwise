package com.weekwise.app.data.database

import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.IncomeSourceEntity
import com.weekwise.app.data.entity.SavingsAccountEntity
import com.weekwise.app.data.entity.TransactionType

object DatabaseSeeder {
    val defaultExpenseCategories = listOf(
        CategoryEntity(name = "Food", iconKey = "restaurant", colorHex = "#EA580C", type = TransactionType.EXPENSE),
        CategoryEntity(name = "Transportation", iconKey = "directions_bus", colorHex = "#2563EB", type = TransactionType.EXPENSE),
        CategoryEntity(name = "Education", iconKey = "school", colorHex = "#7C3AED", type = TransactionType.EXPENSE),
        CategoryEntity(name = "Shopping", iconKey = "shopping_bag", colorHex = "#DB2777", type = TransactionType.EXPENSE),
        CategoryEntity(name = "Entertainment", iconKey = "movie", colorHex = "#9333EA", type = TransactionType.EXPENSE),
        CategoryEntity(name = "Bills", iconKey = "receipt_long", colorHex = "#DC2626", type = TransactionType.EXPENSE),
        CategoryEntity(name = "Health", iconKey = "medical_services", colorHex = "#16A34A", type = TransactionType.EXPENSE),
        CategoryEntity(name = "Personal Care", iconKey = "spa", colorHex = "#0D9488", type = TransactionType.EXPENSE),
        CategoryEntity(name = "Others", iconKey = "category", colorHex = "#64748B", type = TransactionType.EXPENSE)
    )

    val defaultIncomeCategories = listOf(
        CategoryEntity(name = "Weekly Allowance", iconKey = "account_balance_wallet", colorHex = "#16A34A", type = TransactionType.INCOME),
        CategoryEntity(name = "Freelance", iconKey = "laptop_mac", colorHex = "#2563EB", type = TransactionType.INCOME),
        CategoryEntity(name = "Part-time Job", iconKey = "work", colorHex = "#0F766E", type = TransactionType.INCOME),
        CategoryEntity(name = "Gifts", iconKey = "card_giftcard", colorHex = "#D97706", type = TransactionType.INCOME),
        CategoryEntity(name = "Other Income", iconKey = "payments", colorHex = "#4F46E5", type = TransactionType.INCOME)
    )

    val defaultIncomeSources = listOf(
        IncomeSourceEntity(name = "Weekly Allowance", iconKey = "account_balance_wallet", isDefault = true),
        IncomeSourceEntity(name = "Freelance", iconKey = "laptop_mac", isDefault = true),
        IncomeSourceEntity(name = "Part-time Job", iconKey = "work", isDefault = true),
        IncomeSourceEntity(name = "Gifts", iconKey = "card_giftcard", isDefault = true),
        IncomeSourceEntity(name = "Other Income", iconKey = "payments", isDefault = true)
    )

    fun defaultSavingsAccount(nowEpochMs: Long) = SavingsAccountEntity(
        name = "Emergency Fund",
        targetAmountMinor = 1_000_000L, // ৳10,000 default starter target
        iconKey = "shield",
        createdAtEpochMs = nowEpochMs
    )
}
