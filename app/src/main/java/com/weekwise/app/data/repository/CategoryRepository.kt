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
    ): Result<Long> {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Category name cannot be empty."))
        }
        val duplicate = categoryDao.getAll().any {
            it.type == type && it.name.equals(trimmed, ignoreCase = true)
        }
        if (duplicate) {
            return Result.failure(IllegalStateException("A ${type.name.lowercase()} category named \"$trimmed\" already exists."))
        }
        val id = categoryDao.insert(
            CategoryEntity(
                name = trimmed,
                iconKey = iconKey,
                colorHex = colorHex,
                type = type,
                isCustom = true
            )
        )
        return Result.success(id)
    }

    suspend fun updateCategory(category: CategoryEntity): Result<Unit> {
        val trimmed = category.name.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Category name cannot be empty."))
        }
        val existing = categoryDao.getById(category.id)
            ?: return Result.failure(IllegalStateException("Category not found."))
        if (!existing.isCustom) {
            return Result.failure(IllegalStateException("Built-in categories cannot be modified."))
        }
        if (existing.type != category.type && categoryDao.countTransactionsForCategory(category.id) > 0) {
            return Result.failure(IllegalStateException("Cannot change category type while transactions are using it."))
        }
        val duplicate = categoryDao.getAll().any {
            it.id != category.id && it.type == category.type && it.name.equals(trimmed, ignoreCase = true)
        }
        if (duplicate) {
            return Result.failure(IllegalStateException("A ${category.type.name.lowercase()} category named \"$trimmed\" already exists."))
        }
        categoryDao.update(category.copy(name = trimmed))
        return Result.success(Unit)
    }

    suspend fun deleteCategoryIfUnused(category: CategoryEntity): Boolean {
        val count = categoryDao.countTransactionsForCategory(category.id)
        if (count > 0 || !category.isCustom) return false
        categoryDao.delete(category)
        return true
    }

    suspend fun addIncomeSource(name: String): Result<Long> {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Income source name cannot be empty."))
        }
        if (incomeSourceDao.getByNameIgnoreCase(trimmed) != null) {
            return Result.failure(IllegalStateException("Income source \"$trimmed\" already exists."))
        }
        val id = incomeSourceDao.insert(
            IncomeSourceEntity(
                name = trimmed,
                iconKey = "payments",
                isDefault = false
            )
        )
        return Result.success(id)
    }

    suspend fun deleteIncomeSource(source: IncomeSourceEntity): Result<Unit> {
        if (source.isDefault) {
            return Result.failure(IllegalStateException("Default income sources cannot be deleted."))
        }
        incomeSourceDao.delete(source)
        return Result.success(Unit)
    }
}
