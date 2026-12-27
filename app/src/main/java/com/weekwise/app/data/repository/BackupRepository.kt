package com.weekwise.app.data.repository

import androidx.room.withTransaction
import com.weekwise.app.core.util.CurrencyFormatter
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
import com.weekwise.app.data.notifications.ReminderScheduler
import com.weekwise.app.data.preferences.CustomBackgroundStorage
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.domain.model.AppThemePalette
import com.weekwise.app.domain.model.CornerStyle
import com.weekwise.app.domain.model.FontStyle
import com.weekwise.app.domain.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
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
    private val preferencesDataStore: UserPreferencesDataStore,
    private val customBackgroundStorage: CustomBackgroundStorage,
    private val reminderScheduler: ReminderScheduler
) {
    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val snapshot = database.withTransaction {
            ExportSnapshot(
                categories = categoryDao.getAll(),
                cycles = budgetCycleDao.getAllCycles(),
                transactions = transactionDao.getAllRaw(),
                savingsAccounts = savingsDao.getAllAccounts(),
                savingsTransactions = savingsDao.getAllTransactions(),
                incomeSources = incomeSourceDao.getAll()
            )
        }
        val prefs = preferencesDataStore.preferences.first()

        val root = JSONObject()
        root.put("version", 3)
        root.put("exportedAtEpochMs", DateUtils.nowEpochMs())

        root.put(
            "preferences",
            JSONObject().apply {
                put("userName", prefs.userName)
                put("currencyCode", prefs.currencyCode)
                put("themeMode", prefs.themeMode.name)
                put("themePalette", prefs.themePalette.name)
                put("useAmoledBlack", prefs.useAmoledBlack)
                put("cornerStyle", prefs.cornerStyle.name)
                put("fontStyle", prefs.fontStyle.name)
                put("cycleStartDay", prefs.cycleStartDay.name)
                put("defaultCycleDurationDays", prefs.defaultCycleDurationDays)
                put("defaultWeeklyIncomeMinor", prefs.defaultWeeklyIncomeMinor)
                put("defaultSavingsMinor", prefs.defaultSavingsMinor)
            }
        )

        val categoriesArr = JSONArray()
        snapshot.categories.forEach { c ->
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
        snapshot.cycles.forEach { cy ->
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
        snapshot.transactions.forEach { tx ->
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
        snapshot.savingsAccounts.forEach { sa ->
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
        snapshot.savingsTransactions.forEach { st ->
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
        snapshot.incomeSources.forEach { src ->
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

        root.toString(2)
    }

    suspend fun exportTransactionsCsv(): String = withContext(Dispatchers.IO) {
        val snapshot = database.withTransaction {
            val categoriesById = categoryDao.getAll().associateBy { it.id }
            val txs = transactionDao.getAllRaw()
            txs to categoriesById
        }
        val (txs, categoriesById) = snapshot
        buildString {
            appendLine("Date,Type,Category,Title,Amount,PaymentMethod,Allocation,Notes")
            txs.forEach { tx ->
                val date = DateUtils.formatShortDate(tx.transactionDateEpochDay)
                val catName = categoriesById[tx.categoryId]?.name ?: "Uncategorized"
                val amount = CurrencyFormatter.minorToEditableString(tx.amountMinor).ifEmpty { "0" }
                append(csvCell(date)).append(',')
                append(csvCell(tx.type.name)).append(',')
                append(csvCell(catName)).append(',')
                append(csvCell(tx.title)).append(',')
                append(csvCell(amount)).append(',')
                append(csvCell(tx.paymentMethod)).append(',')
                append(csvCell(tx.incomeAllocation?.name ?: "")).append(',')
                appendLine(csvCell(tx.notes))
            }
        }
    }

    private fun csvCell(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    suspend fun restoreFromJson(jsonString: String): Result<Unit> = runCatching {
        val parsed = withContext(Dispatchers.Default) {
            val root = JSONObject(jsonString)

            val categories = mutableListOf<CategoryEntity>()
            val categoriesArr = root.optJSONArray("categories")
            if (categoriesArr != null) {
                for (i in 0 until categoriesArr.length()) {
                    val obj = categoriesArr.getJSONObject(i)
                    categories.add(
                        CategoryEntity(
                            id = obj.getLong("id"),
                            name = obj.getString("name"),
                            iconKey = obj.getString("iconKey"),
                            colorHex = obj.getString("colorHex"),
                            type = parseEnum<TransactionType>(obj.getString("type"), "category.type"),
                            isCustom = obj.optBoolean("isCustom", false)
                        )
                    )
                }
            }

            val cycles = mutableListOf<BudgetCycleEntity>()
            val cyclesArr = root.getJSONArray("budgetCycles")
            for (i in 0 until cyclesArr.length()) {
                val obj = cyclesArr.getJSONObject(i)
                val startDay = obj.getLong("startDateEpochDay")
                val endDay = obj.getLong("endDateEpochDay")
                require(endDay >= startDay) { "Invalid cycle dates in backup" }
                val totalIncome = obj.getLong("totalIncomeMinor")
                val savingsAlloc = obj.getLong("savingsAllocationMinor")
                require(totalIncome >= 0L && savingsAlloc >= 0L) { "Negative cycle amounts in backup" }
                cycles.add(
                    BudgetCycleEntity(
                        id = obj.getLong("id"),
                        startDateEpochDay = startDay,
                        endDateEpochDay = endDay,
                        totalIncomeMinor = totalIncome,
                        savingsAllocationMinor = savingsAlloc,
                        initialSpendingBudgetMinor = obj.getLong("initialSpendingBudgetMinor"),
                        carryForwardMinor = obj.optLong("carryForwardMinor", 0L),
                        extraBudgetAllocationMinor = obj.optLong("extraBudgetAllocationMinor", 0L),
                        status = parseEnum<CycleStatus>(obj.getString("status"), "cycle.status"),
                        createdAtEpochMs = obj.getLong("createdAtEpochMs")
                    )
                )
            }

            val transactions = mutableListOf<TransactionEntity>()
            val txArr = root.getJSONArray("transactions")
            for (i in 0 until txArr.length()) {
                val obj = txArr.getJSONObject(i)
                val amount = obj.getLong("amountMinor")
                require(amount >= 0L) { "Negative transaction amount in backup" }
                transactions.add(
                    TransactionEntity(
                        id = obj.getLong("id"),
                        budgetCycleId = obj.getLong("budgetCycleId"),
                        amountMinor = amount,
                        type = parseEnum<TransactionType>(obj.getString("type"), "transaction.type"),
                        categoryId = obj.getLong("categoryId"),
                        title = obj.getString("title"),
                        description = obj.optString("description", ""),
                        transactionDateEpochDay = obj.getLong("transactionDateEpochDay"),
                        paymentMethod = obj.optString("paymentMethod", ""),
                        notes = obj.optString("notes", ""),
                        incomeAllocation = if (obj.isNull("incomeAllocation")) null
                        else parseEnum<IncomeAllocation>(obj.getString("incomeAllocation"), "transaction.incomeAllocation"),
                        incomeSavingsMinor = obj.optLong("incomeSavingsMinor", 0L),
                        targetSavingsAccountId = if (obj.isNull("targetSavingsAccountId")) null
                        else obj.getLong("targetSavingsAccountId"),
                        createdAtEpochMs = obj.getLong("createdAtEpochMs"),
                        updatedAtEpochMs = obj.getLong("updatedAtEpochMs")
                    )
                )
            }

            val savingsAccounts = mutableListOf<SavingsAccountEntity>()
            val saArr = root.getJSONArray("savingsAccounts")
            for (i in 0 until saArr.length()) {
                val obj = saArr.getJSONObject(i)
                savingsAccounts.add(
                    SavingsAccountEntity(
                        id = obj.getLong("id"),
                        name = obj.getString("name"),
                        targetAmountMinor = obj.getLong("targetAmountMinor").coerceAtLeast(0L),
                        iconKey = obj.optString("iconKey", "savings"),
                        createdAtEpochMs = obj.getLong("createdAtEpochMs")
                    )
                )
            }

            val savingsTransactions = mutableListOf<SavingsTransactionEntity>()
            val stArr = root.getJSONArray("savingsTransactions")
            for (i in 0 until stArr.length()) {
                val obj = stArr.getJSONObject(i)
                val amount = obj.getLong("amountMinor")
                require(amount >= 0L) { "Negative savings transaction amount in backup" }
                savingsTransactions.add(
                    SavingsTransactionEntity(
                        id = obj.getLong("id"),
                        savingsAccountId = obj.getLong("savingsAccountId"),
                        amountMinor = amount,
                        type = parseEnum<SavingsTransactionType>(obj.getString("type"), "savingsTransaction.type"),
                        dateEpochDay = obj.getLong("dateEpochDay"),
                        description = obj.optString("description", ""),
                        budgetCycleId = if (obj.isNull("budgetCycleId")) null else obj.getLong("budgetCycleId"),
                        sourceTransactionId = if (obj.isNull("sourceTransactionId")) null else obj.getLong("sourceTransactionId"),
                        createdAtEpochMs = obj.getLong("createdAtEpochMs")
                    )
                )
            }

            val incomeSources = mutableListOf<IncomeSourceEntity>()
            val incomeSourcesArr = root.optJSONArray("incomeSources")
            if (incomeSourcesArr != null) {
                for (i in 0 until incomeSourcesArr.length()) {
                    val obj = incomeSourcesArr.getJSONObject(i)
                    incomeSources.add(
                        IncomeSourceEntity(
                            id = obj.getLong("id"),
                            name = obj.getString("name"),
                            iconKey = obj.optString("iconKey", "payments"),
                            isDefault = obj.optBoolean("isDefault", false)
                        )
                    )
                }
            }

            ParsedBackup(
                categories = categories,
                cycles = cycles,
                transactions = transactions,
                savingsAccounts = savingsAccounts,
                savingsTransactions = savingsTransactions,
                incomeSources = incomeSources,
                preferencesObj = root.optJSONObject("preferences")
            )
        }

        withContext(Dispatchers.IO) {
            database.withTransaction {
                transactionDao.deleteAll()
                savingsDao.deleteAllTransactions()
                savingsDao.deleteAllAccounts()
                budgetCycleDao.deleteAll()
                categoryDao.deleteAll()
                incomeSourceDao.deleteAll()

                if (parsed.categories.isNotEmpty()) {
                    categoryDao.insertAllReplace(parsed.categories)
                } else {
                    categoryDao.insertAll(
                        DatabaseSeeder.defaultExpenseCategories + DatabaseSeeder.defaultIncomeCategories
                    )
                }
                if (parsed.cycles.isNotEmpty()) {
                    budgetCycleDao.insertAll(parsed.cycles)
                    val activeCycles = parsed.cycles.filter { it.status == CycleStatus.ACTIVE }
                    if (activeCycles.size > 1) {
                        val latestActive = activeCycles.maxBy { it.startDateEpochDay }
                        budgetCycleDao.completeOtherActiveCycles(latestActive.id)
                    }
                }
                if (parsed.transactions.isNotEmpty()) {
                    transactionDao.insertAll(parsed.transactions)
                }
                if (parsed.savingsAccounts.isNotEmpty()) {
                    savingsDao.insertAccounts(parsed.savingsAccounts)
                }
                if (parsed.savingsTransactions.isNotEmpty()) {
                    savingsDao.insertTransactions(parsed.savingsTransactions)
                }
                if (parsed.incomeSources.isNotEmpty()) {
                    incomeSourceDao.insertAllReplace(parsed.incomeSources)
                } else {
                    incomeSourceDao.insertAll(DatabaseSeeder.defaultIncomeSources)
                }

                normalizeLegacyIncomeSavingsLinks()
            }

            parsed.preferencesObj?.let { p ->
                preferencesDataStore.restoreFromBackup(
                    userName = p.optString("userName", ""),
                    currencyCode = p.optString("currencyCode", "BDT"),
                    themeMode = safeEnum(p.optString("themeMode"), ThemeMode.SYSTEM),
                    themePalette = safeEnum(p.optString("themePalette"), AppThemePalette.OCEAN_BLUE),
                    useAmoledBlack = p.optBoolean("useAmoledBlack", false),
                    cornerStyle = safeEnum(p.optString("cornerStyle"), CornerStyle.BALANCED),
                    fontStyle = safeEnum(p.optString("fontStyle"), FontStyle.SANS),
                    cycleStartDay = safeEnum(p.optString("cycleStartDay"), DayOfWeek.SATURDAY),
                    defaultCycleDurationDays = p.optInt("defaultCycleDurationDays", 7),
                    defaultWeeklyIncomeMinor = p.optLong("defaultWeeklyIncomeMinor", 150_000L),
                    defaultSavingsMinor = p.optLong("defaultSavingsMinor", 40_000L)
                )
            } ?: preferencesDataStore.setOnboardingCompleted(true)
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

    suspend fun resetAllData() = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.deleteAll()
            savingsDao.deleteAllTransactions()
            savingsDao.deleteAllAccounts()
            budgetCycleDao.deleteAll()
            categoryDao.deleteAll()
            incomeSourceDao.deleteAll()
            categoryDao.insertAll(
                DatabaseSeeder.defaultExpenseCategories + DatabaseSeeder.defaultIncomeCategories
            )
            incomeSourceDao.insertAll(DatabaseSeeder.defaultIncomeSources)
            savingsDao.insertAccount(DatabaseSeeder.defaultSavingsAccount(DateUtils.nowEpochMs()))
        }
        customBackgroundStorage.clearAll()
        reminderScheduler.cancelReminders()
        preferencesDataStore.clearAll()
    }

    private inline fun <reified T : Enum<T>> parseEnum(value: String, field: String): T =
        enumValues<T>().firstOrNull { it.name == value }
            ?: throw IllegalArgumentException("Unsupported value '$value' for $field")

    private inline fun <reified T : Enum<T>> safeEnum(value: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == value } ?: default

    private data class ExportSnapshot(
        val categories: List<CategoryEntity>,
        val cycles: List<BudgetCycleEntity>,
        val transactions: List<TransactionEntity>,
        val savingsAccounts: List<SavingsAccountEntity>,
        val savingsTransactions: List<SavingsTransactionEntity>,
        val incomeSources: List<IncomeSourceEntity>
    )

    private data class ParsedBackup(
        val categories: List<CategoryEntity>,
        val cycles: List<BudgetCycleEntity>,
        val transactions: List<TransactionEntity>,
        val savingsAccounts: List<SavingsAccountEntity>,
        val savingsTransactions: List<SavingsTransactionEntity>,
        val incomeSources: List<IncomeSourceEntity>,
        val preferencesObj: JSONObject?
    )
}
