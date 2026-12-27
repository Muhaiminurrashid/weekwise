package com.weekwise.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.IncomeSourceEntity
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.notifications.ReminderScheduler
import com.weekwise.app.data.preferences.UserPreferences
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.data.repository.BackupRepository
import com.weekwise.app.data.repository.CategoryRepository
import com.weekwise.app.domain.model.AppThemePalette
import com.weekwise.app.domain.model.CornerStyle
import com.weekwise.app.domain.model.FontStyle
import com.weekwise.app.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesDataStore: UserPreferencesDataStore,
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

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun updateProfile(name: String, currencyCode: String) {
        viewModelScope.launch {
            preferencesDataStore.updateProfile(name, currencyCode)
            _statusMessage.value = "Profile updated"
        }
    }

    fun updateBudgetDefaults(
        incomeText: String,
        savingsText: String,
        startDay: DayOfWeek,
        durationDays: Int
    ) {
        val incomeMinor = CurrencyFormatter.parseToMinorUnits(incomeText) ?: return
        val savingsMinor = CurrencyFormatter.parseToMinorUnits(savingsText) ?: 0L
        viewModelScope.launch {
            preferencesDataStore.updateBudgetDefaults(
                incomeMinor,
                savingsMinor,
                startDay,
                durationDays.coerceIn(1, 365)
            )
            _statusMessage.value = "Default weekly settings saved"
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

    fun resetAppearanceDefaults() {
        viewModelScope.launch {
            preferencesDataStore.resetAppearanceDefaults()
            _statusMessage.value = "Appearance reset to default"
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
                _statusMessage.value = "Cannot delete category that is in use or built-in."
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
                .onFailure { err -> _statusMessage.value = err.message ?: "Could not delete income source." }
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
            _statusMessage.value = if (result.isSuccess) {
                "Backup restored successfully"
            } else {
                "Restore failed: ${result.exceptionOrNull()?.message}"
            }
        }
    }

    fun resetAllData(onResetDone: () -> Unit) {
        viewModelScope.launch {
            backupRepository.resetAllData()
            reminderScheduler.cancelReminders()
            onResetDone()
        }
    }
}
