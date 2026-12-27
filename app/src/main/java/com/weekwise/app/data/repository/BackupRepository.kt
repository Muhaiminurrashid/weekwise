package com.weekwise.app.data.repository

import androidx.room.withTransaction
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.dao.BudgetCycleDao
import com.weekwise.app.data.dao.CategoryDao
import com.weekwise.app.data.dao.IncomeSourceDao
import com.weekwise.app.data.dao.SavingsDao
import com.weekwise.app.data.dao.TransactionDao
import com.weekwise.app.data.database.DatabaseSeeder
import com.weekwise.app.data.database.WeekWiseDatabase
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.data.entity.IncomeAllocation
import com.weekwise.app.data.entity.IncomeSourceEntity
import com.weekwise.app.data.entity.SavingsAccountEntity
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.data.entity.TransactionEntity
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    private val database: WeekWiseDatabase,
    private val budgetCycleDao: BudgetCycleDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val savingsDao: SavingsDao,
    private val incomeSourceDao: IncomeSourceDao,
    private val preferencesDataStore: UserPreferencesDataStore
) {
    suspend fun exportJson(): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAtEpochMs", DateUtils.nowEpochMs())

        val categoriesArr = JSONArray()
        categoryDao.getAll().forEach { c ->
            categoriesArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("iconKey", c.iconKey)
                    put("colorHex", c.colorHex)
                    put("type", c.type.name)
                    put("isCustom", c.isCustom)
                }
            )
        }
        root.put("categories", categoriesArr)

        val cyclesArr = JSONArray()
        budgetCycleDao.getAllCycles().forEach { cy ->
            cyclesArr.put(
                JSONObject().apply {
                    put("id", cy.id)
                    put("startDateEpochDay", cy.startDateEpochDay)
                    put("endDateEpochDay", cy.endDateEpochDay)
                    put("totalIncomeMinor", cy.totalIncomeMinor)
                    put("savingsAllocationMinor", cy.savingsAllocationMinor)
                    put("initialSpendingBudgetMinor", cy.initialSpendingBudgetMinor)
                    put("carryForwardMinor", cy.carryForwardMinor)
                    put("extraBudgetAllocationMinor", cy.extraBudgetAllocationMinor)
                    put("status", cy.status.name)
                    put("createdAtEpochMs", cy.createdAtEpochMs)
                }
            )
        }
        root.put("budgetCycles", cyclesArr)

        val txArr = JSONArray()
        transactionDao.getAllRaw().forEach { tx ->
            txArr.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("budgetCycleId", tx.budgetCycleId)
                    put("amountMinor", tx.amountMinor)
                    put("type", tx.type.name)
                    put("categoryId", tx.categoryId)
                    put("title", tx.title)
                    put("description", tx.description)
                    put("transactionDateEpochDay", tx.transactionDateEpochDay)
                    put("paymentMethod", tx.paymentMethod)
                    put("notes", tx.notes)
                    put("incomeAllocation", tx.incomeAllocation?.name ?: JSONObject.NULL)
                    put("incomeSavingsMinor", tx.incomeSavingsMinor)
                    put("targetSavingsAccountId", tx.targetSavingsAccountId ?: JSONObject.NULL)
                    put("createdAtEpochMs", tx.createdAtEpochMs)
                    put("updatedAtEpochMs", tx.updatedAtEpochMs)
                }
            )
        }
        root.put("transactions", txArr)

        val savingsArr = JSONArray()
        savingsDao.getAllAccounts().forEach { sa ->
            savingsArr.put(
                JSONObject().apply {
                    put("id", sa.id)
                    put("name", sa.name)
                    put("targetAmountMinor", sa.targetAmountMinor)
                    put("iconKey", sa.iconKey)
                    put("createdAtEpochMs", sa.createdAtEpochMs)
                }
            )
        }
        root.put("savingsAccounts", savingsArr)

        val savingsTxArr = JSONArray()
        savingsDao.getAllTransactions().forEach { st ->
            savingsTxArr.put(
                JSONObject().apply {
                    put("id", st.id)
                    put("savingsAccountId", st.savingsAccountId)
                    put("amountMinor", st.amountMinor)
                    put("type", st.type.name)
                    put("dateEpochDay", st.dateEpochDay)
                    put("description", st.description)
                    put("budgetCycleId", st.budgetCycleId ?: JSONObject.NULL)
                    put("sourceTransactionId", st.sourceTransactionId ?: JSONObject.NULL)
                    put("createdAtEpochMs", st.createdAtEpochMs)
                }
            )
        }
        root.put("savingsTransactions", savingsTxArr)

        val incomeSourcesArr = JSONArray()
        incomeSourceDao.getAll().forEach { src ->
            incomeSourcesArr.put(
                JSONObject().apply {
                    put("id", src.id)
                    put("name", src.name)
                    put("iconKey", src.iconKey)
                    put("isDefault", src.isDefault)
                }
            )
        }
        root.put("incomeSources", incomeSourcesArr)

        return root.toString(2)
    }

    suspend fun restoreFromJson(jsonString: String): Result<Unit> = runCatching {
        val root = JSONObject(jsonString)
        database.withTransaction {
            transactionDao.deleteAll()
            savingsDao.deleteAllTransactions()
            savingsDao.deleteAllAccounts()
            budgetCycleDao.deleteAll()
            categoryDao.deleteCustomCategories()
            incomeSourceDao.deleteAll()

            val categoriesArr = root.optJSONArray("categories")
            if (categoriesArr != null) {
                for (i in 0 until categoriesArr.length()) {
                    val obj = categoriesArr.getJSONObject(i)
                    categoryDao.insert(
                        CategoryEntity(
                            id = obj.getLong("id"),
                            name = obj.getString("name"),
                            iconKey = obj.getString("iconKey"),
                            colorHex = obj.getString("colorHex"),
                            type = TransactionType.valueOf(obj.getString("type")),
                            isCustom = obj.optBoolean("isCustom", false)
                        )
                    )
                }
            }

            val cyclesArr = root.getJSONArray("budgetCycles")
            for (i in 0 until cyclesArr.length()) {
                val obj = cyclesArr.getJSONObject(i)
                budgetCycleDao.insert(
                    BudgetCycleEntity(
                        id = obj.getLong("id"),
                        startDateEpochDay = obj.getLong("startDateEpochDay"),
                        endDateEpochDay = obj.getLong("endDateEpochDay"),
                        totalIncomeMinor = obj.getLong("totalIncomeMinor"),
                        savingsAllocationMinor = obj.getLong("savingsAllocationMinor"),
                        initialSpendingBudgetMinor = obj.getLong("initialSpendingBudgetMinor"),
                        carryForwardMinor = obj.optLong("carryForwardMinor", 0L),
                        extraBudgetAllocationMinor = obj.optLong("extraBudgetAllocationMinor", 0L),
                        status = CycleStatus.valueOf(obj.getString("status")),
                        createdAtEpochMs = obj.getLong("createdAtEpochMs")
                    )
                )
            }

            val txArr = root.getJSONArray("transactions")
            for (i in 0 until txArr.length()) {
                val obj = txArr.getJSONObject(i)
                transactionDao.insert(
                    TransactionEntity(
                        id = obj.getLong("id"),
                        budgetCycleId = obj.getLong("budgetCycleId"),
                        amountMinor = obj.getLong("amountMinor"),
                        type = TransactionType.valueOf(obj.getString("type")),
                        categoryId = obj.getLong("categoryId"),
                        title = obj.getString("title"),
                        description = obj.optString("description", ""),
                        transactionDateEpochDay = obj.getLong("transactionDateEpochDay"),
                        paymentMethod = obj.optString("paymentMethod", ""),
                        notes = obj.optString("notes", ""),
                        incomeAllocation = if (obj.isNull("incomeAllocation")) null
                        else IncomeAllocation.valueOf(obj.getString("incomeAllocation")),
                        incomeSavingsMinor = obj.optLong("incomeSavingsMinor", 0L),
                        targetSavingsAccountId = if (obj.isNull("targetSavingsAccountId")) null
                        else obj.getLong("targetSavingsAccountId"),
                        createdAtEpochMs = obj.getLong("createdAtEpochMs"),
                        updatedAtEpochMs = obj.getLong("updatedAtEpochMs")
                    )
                )
            }

            val saArr = root.getJSONArray("savingsAccounts")
            for (i in 0 until saArr.length()) {
                val obj = saArr.getJSONObject(i)
                savingsDao.insertAccount(
                    SavingsAccountEntity(
                        id = obj.getLong("id"),
                        name = obj.getString("name"),
                        targetAmountMinor = obj.getLong("targetAmountMinor"),
                        iconKey = obj.optString("iconKey", "savings"),
                        createdAtEpochMs = obj.getLong("createdAtEpochMs")
                    )
                )
            }

            val stArr = root.getJSONArray("savingsTransactions")
            for (i in 0 until stArr.length()) {
                val obj = stArr.getJSONObject(i)
                savingsDao.insertTransaction(
                    SavingsTransactionEntity(
                        id = obj.getLong("id"),
                        savingsAccountId = obj.getLong("savingsAccountId"),
                        amountMinor = obj.getLong("amountMinor"),
                        type = SavingsTransactionType.valueOf(obj.getString("type")),
                        dateEpochDay = obj.getLong("dateEpochDay"),
                        description = obj.optString("description", ""),
                        budgetCycleId = if (obj.isNull("budgetCycleId")) null else obj.getLong("budgetCycleId"),
                        sourceTransactionId = if (obj.isNull("sourceTransactionId")) null else obj.getLong("sourceTransactionId"),
                        createdAtEpochMs = obj.getLong("createdAtEpochMs")
                    )
                )
            }

            val incomeSourcesArr = root.optJSONArray("incomeSources")
            if (incomeSourcesArr != null) {
                for (i in 0 until incomeSourcesArr.length()) {
                    val obj = incomeSourcesArr.getJSONObject(i)
                    incomeSourceDao.insert(
                        IncomeSourceEntity(
                            id = obj.getLong("id"),
                            name = obj.getString("name"),
                            iconKey = obj.optString("iconKey", "payments"),
                            isDefault = obj.optBoolean("isDefault", false)
                        )
                    )
                }
            } else {
                incomeSourceDao.insertAll(DatabaseSeeder.defaultIncomeSources)
            }

            normalizeLegacyIncomeSavingsLinks()
        }
    }

    private suspend fun normalizeLegacyIncomeSavingsLinks() {
        val allTxs = transactionDao.getAllRaw()
        val allSavingsTxs = savingsDao.getAllTransactions()
        val linkedTxIds = allSavingsTxs.mapNotNull { it.sourceTransactionId }.toSet()
        val usedDepositIds = allSavingsTxs.filter { it.sourceTransactionId != null }.map { it.id }.toMutableSet()

        val legacyIncomes = allTxs.filter {
            it.type == TransactionType.INCOME &&
                (it.incomeAllocation == IncomeAllocation.SAVINGS || it.incomeAllocation == IncomeAllocation.SPLIT) &&
                it.id !in linkedTxIds
        }
        val unlinkedDeposits = allSavingsTxs.filter {
            it.type == SavingsTransactionType.DEPOSIT &&
                it.sourceTransactionId == null &&
                it.budgetCycleId != null
        }

        for (inc in legacyIncomes) {
            val expectedDesc = "From income: ${inc.title.ifBlank { "Additional Income" }}"
            val match = unlinkedDeposits
                .filter { dep ->
                    dep.id !in usedDepositIds &&
                        dep.budgetCycleId == inc.budgetCycleId &&
                        dep.dateEpochDay == inc.transactionDateEpochDay &&
                        dep.description == expectedDesc &&
                        if (inc.incomeAllocation == IncomeAllocation.SAVINGS) dep.amountMinor == inc.amountMinor
                        else dep.amountMinor in 1L..inc.amountMinor
                }
                .minByOrNull { kotlin.math.abs(it.createdAtEpochMs - inc.createdAtEpochMs) }

            if (match != null) {
                usedDepositIds.add(match.id)
                savingsDao.updateTransaction(match.copy(sourceTransactionId = inc.id))
                transactionDao.update(
                    inc.copy(
                        incomeSavingsMinor = match.amountMinor,
                        targetSavingsAccountId = match.savingsAccountId
                    )
                )
            } else if (inc.incomeAllocation == IncomeAllocation.SAVINGS && inc.incomeSavingsMinor == 0L) {
                transactionDao.update(inc.copy(incomeSavingsMinor = inc.amountMinor))
            }
        }
    }

    suspend fun resetAllData() {
        database.withTransaction {
            transactionDao.deleteAll()
            savingsDao.deleteAllTransactions()
            savingsDao.deleteAllAccounts()
            budgetCycleDao.deleteAll()
            categoryDao.deleteCustomCategories()
            incomeSourceDao.deleteAll()
            categoryDao.insertAll(
                DatabaseSeeder.defaultExpenseCategories + DatabaseSeeder.defaultIncomeCategories
            )
            incomeSourceDao.insertAll(DatabaseSeeder.defaultIncomeSources)
            savingsDao.insertAccount(DatabaseSeeder.defaultSavingsAccount(DateUtils.nowEpochMs()))
        }
        preferencesDataStore.clearAll()
    }
}
