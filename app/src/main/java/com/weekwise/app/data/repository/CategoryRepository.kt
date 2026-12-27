package com.weekwise.app.data.repository

import com.weekwise.app.data.dao.CategoryDao
import com.weekwise.app.data.dao.IncomeSourceDao
import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.IncomeSourceEntity
import com.weekwise.app.data.entity.TransactionType
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    private val incomeSourceDao: IncomeSourceDao
) {
    fun observeAllCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    fun observeCategoriesByType(type: TransactionType): Flow<List<CategoryEntity>> =
        categoryDao.observeByType(type)

    fun observeIncomeSources(): Flow<List<IncomeSourceEntity>> = incomeSourceDao.observeAll()

    suspend fun addCustomCategory(
        name: String,
        iconKey: String,
        colorHex: String,
        type: TransactionType
    ): Long {
        return categoryDao.insert(
            CategoryEntity(
                name = name.trim(),
                iconKey = iconKey,
                colorHex = colorHex,
                type = type,
                isCustom = true
            )
        )
    }

    suspend fun updateCategory(category: CategoryEntity) = categoryDao.update(category)

    suspend fun deleteCategoryIfUnused(category: CategoryEntity): Boolean {
        val count = categoryDao.countTransactionsForCategory(category.id)
        if (count > 0 || !category.isCustom) return false
        categoryDao.delete(category)
        return true
    }

    suspend fun addIncomeSource(name: String): Long {
        return incomeSourceDao.insert(
            IncomeSourceEntity(
                name = name.trim(),
                iconKey = "payments",
                isDefault = false
            )
        )
    }

    suspend fun deleteIncomeSource(source: IncomeSourceEntity) {
        incomeSourceDao.delete(source)
    }
}
