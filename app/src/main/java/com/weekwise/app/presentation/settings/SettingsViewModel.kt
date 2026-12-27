package com.weekwise.app.presentation.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.IncomeSourceEntity
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.notifications.ReminderScheduler
import com.weekwise.app.data.preferences.CustomBackgroundStorage
import com.weekwise.app.data.preferences.UserPreferences
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BackupRepository
import com.weekwise.app.data.repository.CategoryRepository
import com.weekwise.app.domain.model.AppThemePalette
import com.weekwise.app.domain.model.CornerStyle
import com.weekwise.app.domain.model.FontStyle
import com.weekwise.app.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesDataStore: UserPreferencesDataStore,
    private val customBackgroundStorage: CustomBackgroundStorage,
    private val categoryRepository: CategoryRepository,
    private val backupRepository: BackupRepository,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesDataStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val categories: StateFlow<List<CategoryEntity>> = categoryRepository.observeAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val incomeSources: StateFlow<List<IncomeSourceEntity>> = categoryRepository.observeIncomeSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _statusMessages = Channel<String>(Channel.BUFFERED)
    val statusMessages = _statusMessages.receiveAsFlow()

    private var backgroundJob: Job? = null

    fun updateProfile(name: String, currencyCode: String) {
        viewModelScope.launch {
            preferencesDataStore.updateProfile(name, currencyCode)
            _statusMessages.trySend("Profile updated")
        }
    }

    fun updateBudgetDefaults(
        incomeText: String,
        savingsText: String,
        startDay: DayOfWeek,
        durationDays: Int
    ) {
        val incomeMinor = CurrencyFormatter.parseToMinorUnits(incomeText)
        if (incomeMinor == null || incomeMinor <= 0L) {
            _statusMessages.trySend("Enter a valid default weekly income greater than zero.")
            return
        }
        val savingsMinor = if (savingsText.isBlank()) 0L else CurrencyFormatter.parseToMinorUnits(savingsText)
        if (savingsMinor == null || savingsMinor < 0L || savingsMinor > incomeMinor) {
            _statusMessages.trySend("Default savings must be between 0 and default income.")
            return
        }
        viewModelScope.launch {
            preferencesDataStore.updateBudgetDefaults(
                incomeMinor,
                savingsMinor,
                startDay,
                durationDays.coerceIn(1, 365)
            )
            _statusMessages.trySend("Default weekly settings saved")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesDataStore.setThemeMode(mode)
        }
    }

    fun setThemePalette(palette: AppThemePalette) {
        viewModelScope.launch {
            preferencesDataStore.setThemePalette(palette)
        }
    }

    fun setUseAmoledBlack(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setUseAmoledBlack(enabled)
        }
    }

    fun setCornerStyle(style: CornerStyle) {
        viewModelScope.launch {
            preferencesDataStore.setCornerStyle(style)
        }
    }

    fun setFontStyle(style: FontStyle) {
        viewModelScope.launch {
            preferencesDataStore.setFontStyle(style)
        }
    }

    fun setCustomBackground(uri: Uri) {
        backgroundJob?.cancel()
        backgroundJob = viewModelScope.launch {
            customBackgroundStorage.replaceFromUri(uri) { fileName ->
                preferencesDataStore.setCustomBackground(fileName, enabled = true)
            }
                .onSuccess {
                    _statusMessages.trySend("Custom background updated")
                }
                .onFailure { err ->
                    _statusMessages.trySend(err.message ?: "Could not load selected image")
                }
        }
    }

    fun setCustomBackgroundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setCustomBackgroundEnabled(enabled)
        }
    }

    fun setCustomBackgroundDimAlpha(alpha: Float) {
        viewModelScope.launch {
            preferencesDataStore.setCustomBackgroundDimAlpha(alpha)
        }
    }

    fun clearCustomBackground() {
        backgroundJob?.cancel()
        backgroundJob = viewModelScope.launch {
            preferencesDataStore.setCustomBackground(null, enabled = false)
            customBackgroundStorage.clearAll()
            _statusMessages.trySend("Custom background removed")
        }
    }

    fun resetAppearanceDefaults() {
        backgroundJob?.cancel()
        backgroundJob = viewModelScope.launch {
            preferencesDataStore.resetAppearanceDefaults()
            customBackgroundStorage.clearAll()
            _statusMessages.trySend("Appearance reset to default")
        }
    }

    fun updateNotifications(
        enabled: Boolean,
        daily: Boolean,
        warning: Boolean,
        weekly: Boolean
    ) {
        viewModelScope.launch {
            preferencesDataStore.updateNotificationPreferences(enabled, daily, warning, weekly)
            if (enabled) reminderScheduler.scheduleDailyReminder()
            else reminderScheduler.cancelReminders()
        }
    }

    fun addCustomCategory(
        name: String,
        iconKey: String,
        colorHex: String,
        type: TransactionType,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (name.isBlank()) {
            onError("Category name cannot be empty.")
            return
        }
        viewModelScope.launch {
            categoryRepository.addCustomCategory(name, iconKey, colorHex, type)
                .onSuccess { onSuccess() }
                .onFailure { err -> onError(err.message ?: "Could not add category.") }
        }
    }

    fun updateCustomCategory(
        category: CategoryEntity,
        name: String,
        iconKey: String,
        colorHex: String,
        type: TransactionType,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (name.isBlank()) {
            onError("Category name cannot be empty.")
            return
        }
        viewModelScope.launch {
            categoryRepository.updateCategory(
                category.copy(
                    name = name.trim(),
                    iconKey = iconKey,
                    colorHex = colorHex,
                    type = type
                )
            ).onSuccess { onSuccess() }
                .onFailure { err -> onError(err.message ?: "Could not update category.") }
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            val deleted = categoryRepository.deleteCategoryIfUnused(category)
            if (!deleted) {
                _statusMessages.trySend("Cannot delete category that is in use or built-in.")
            }
        }
    }

    fun addIncomeSource(
        name: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (name.isBlank()) {
            onError("Income source name cannot be empty.")
            return
        }
        viewModelScope.launch {
            categoryRepository.addIncomeSource(name)
                .onSuccess { onSuccess() }
                .onFailure { err -> onError(err.message ?: "Could not add income source.") }
        }
    }

    fun deleteIncomeSource(source: IncomeSourceEntity) {
        viewModelScope.launch {
            categoryRepository.deleteIncomeSource(source)
                .onFailure { err -> _statusMessages.trySend(err.message ?: "Could not delete income source.") }
        }
    }

    fun exportBackupToUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = backupRepository.exportJson()
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Could not open destination file.")
                }
            }.onSuccess {
                _statusMessages.trySend("Backup saved")
            }.onFailure { err ->
                _statusMessages.trySend("Export failed: ${err.message}")
            }
        }
    }

    fun exportCsvToUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val csv = backupRepository.exportTransactionsCsv()
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Could not open destination file.")
                }
            }.onSuccess {
                _statusMessages.trySend("CSV exported")
            }.onFailure { err ->
                _statusMessages.trySend("CSV export failed: ${err.message}")
            }
        }
    }

    fun restoreBackupFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val readResult = runCatching {
                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Could not read selected file.")
                }
            }
            readResult.onSuccess { json ->
                restoreBackup(json)
            }.onFailure { err ->
                _statusMessages.trySend("Restore failed: ${err.message}")
            }
        }
    }

    fun exportBackup(onJsonReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = backupRepository.exportJson()
            onJsonReady(json)
        }
    }

    fun restoreBackup(json: String) {
        viewModelScope.launch {
            val result = backupRepository.restoreFromJson(json)
            _statusMessages.trySend(
                if (result.isSuccess) {
                    "Backup restored successfully"
                } else {
                    "Restore failed: ${result.exceptionOrNull()?.message}"
                }
            )
        }
    }

    fun resetAllData(onResetDone: () -> Unit) {
        viewModelScope.launch {
            backupRepository.resetAllData()
            customBackgroundStorage.clearAll()
            reminderScheduler.cancelReminders()
            onResetDone()
        }
    }
}
