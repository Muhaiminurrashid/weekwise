package com.weekwise.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.weekwise.app.domain.model.AppThemePalette
import com.weekwise.app.domain.model.CornerStyle
import com.weekwise.app.domain.model.FontStyle
import com.weekwise.app.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "weekwise_prefs")

data class UserPreferences(
    val userName: String = "",
    val currencyCode: String = "BDT",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: AppThemePalette = AppThemePalette.OCEAN_BLUE,
    val useAmoledBlack: Boolean = false,
    val cornerStyle: CornerStyle = CornerStyle.BALANCED,
    val fontStyle: FontStyle = FontStyle.SANS,
    val customBackgroundFileName: String? = null,
    val customBackgroundEnabled: Boolean = false,
    val customBackgroundDimAlpha: Float = 0.55f,
    val cycleStartDay: DayOfWeek = DayOfWeek.SATURDAY,
    val defaultCycleDurationDays: Int = 7,
    val defaultWeeklyIncomeMinor: Long = 150_000L,
    val defaultSavingsMinor: Long = 40_000L,
    val onboardingCompleted: Boolean = false,
    val notificationPermissionAsked: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val dailyReminderEnabled: Boolean = true,
    val spendingWarningEnabled: Boolean = true,
    val weeklyReportEnabled: Boolean = true
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val USE_AMOLED_BLACK = booleanPreferencesKey("use_amoled_black")
        val CORNER_STYLE = stringPreferencesKey("corner_style")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val CUSTOM_BACKGROUND_FILE_NAME = stringPreferencesKey("custom_background_file_name")
        val CUSTOM_BACKGROUND_ENABLED = booleanPreferencesKey("custom_background_enabled")
        val CUSTOM_BACKGROUND_DIM_ALPHA = floatPreferencesKey("custom_background_dim_alpha")
        val CYCLE_START_DAY = stringPreferencesKey("cycle_start_day")
        val CYCLE_DURATION_DAYS = intPreferencesKey("cycle_duration_days")
        val DEFAULT_WEEKLY_INCOME = longPreferencesKey("default_weekly_income_minor")
        val DEFAULT_SAVINGS = longPreferencesKey("default_savings_minor")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val NOTIFICATION_PERMISSION_ASKED = booleanPreferencesKey("notification_permission_asked")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val SPENDING_WARNING_ENABLED = booleanPreferencesKey("spending_warning_enabled")
        val WEEKLY_REPORT_ENABLED = booleanPreferencesKey("weekly_report_enabled")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            userName = prefs[Keys.USER_NAME] ?: "",
            currencyCode = prefs[Keys.CURRENCY_CODE] ?: "BDT",
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.SYSTEM)
            } ?: ThemeMode.SYSTEM,
            themePalette = prefs[Keys.THEME_PALETTE]?.let {
                runCatching { AppThemePalette.valueOf(it) }.getOrDefault(AppThemePalette.OCEAN_BLUE)
            } ?: AppThemePalette.OCEAN_BLUE,
            useAmoledBlack = prefs[Keys.USE_AMOLED_BLACK] ?: false,
            cornerStyle = prefs[Keys.CORNER_STYLE]?.let {
                runCatching { CornerStyle.valueOf(it) }.getOrDefault(CornerStyle.BALANCED)
            } ?: CornerStyle.BALANCED,
            fontStyle = prefs[Keys.FONT_STYLE]?.let {
                runCatching { FontStyle.valueOf(it) }.getOrDefault(FontStyle.SANS)
            } ?: FontStyle.SANS,
            customBackgroundFileName = prefs[Keys.CUSTOM_BACKGROUND_FILE_NAME],
            customBackgroundEnabled = prefs[Keys.CUSTOM_BACKGROUND_ENABLED] ?: false,
            customBackgroundDimAlpha = (prefs[Keys.CUSTOM_BACKGROUND_DIM_ALPHA] ?: 0.55f).coerceIn(0.15f, 0.90f),
            cycleStartDay = prefs[Keys.CYCLE_START_DAY]?.let {
                runCatching { DayOfWeek.valueOf(it) }.getOrDefault(DayOfWeek.SATURDAY)
            } ?: DayOfWeek.SATURDAY,
            defaultCycleDurationDays = prefs[Keys.CYCLE_DURATION_DAYS] ?: 7,
            defaultWeeklyIncomeMinor = prefs[Keys.DEFAULT_WEEKLY_INCOME] ?: 150_000L,
            defaultSavingsMinor = prefs[Keys.DEFAULT_SAVINGS] ?: 40_000L,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            notificationPermissionAsked = prefs[Keys.NOTIFICATION_PERMISSION_ASKED] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: true,
            spendingWarningEnabled = prefs[Keys.SPENDING_WARNING_ENABLED] ?: true,
            weeklyReportEnabled = prefs[Keys.WEEKLY_REPORT_ENABLED] ?: true
        )
    }

    suspend fun updateProfile(name: String, currencyCode: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim()
            prefs[Keys.CURRENCY_CODE] = currencyCode
        }
    }

    suspend fun updateBudgetDefaults(
        weeklyIncomeMinor: Long,
        savingsMinor: Long,
        cycleStartDay: DayOfWeek,
        durationDays: Int
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_WEEKLY_INCOME] = weeklyIncomeMinor
            prefs[Keys.DEFAULT_SAVINGS] = savingsMinor
            prefs[Keys.CYCLE_START_DAY] = cycleStartDay.name
            prefs[Keys.CYCLE_DURATION_DAYS] = durationDays.coerceIn(1, 31)
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setThemePalette(palette: AppThemePalette) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PALETTE] = palette.name
        }
    }

    suspend fun setUseAmoledBlack(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_AMOLED_BLACK] = enabled
        }
    }

    suspend fun setCornerStyle(cornerStyle: CornerStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CORNER_STYLE] = cornerStyle.name
        }
    }

    suspend fun setFontStyle(fontStyle: FontStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FONT_STYLE] = fontStyle.name
        }
    }

    suspend fun setCustomBackground(fileName: String?, enabled: Boolean = fileName != null) {
        context.dataStore.edit { prefs ->
            if (fileName == null) {
                prefs.remove(Keys.CUSTOM_BACKGROUND_FILE_NAME)
                prefs[Keys.CUSTOM_BACKGROUND_ENABLED] = false
            } else {
                prefs[Keys.CUSTOM_BACKGROUND_FILE_NAME] = fileName
                prefs[Keys.CUSTOM_BACKGROUND_ENABLED] = enabled
            }
        }
    }

    suspend fun setCustomBackgroundEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_BACKGROUND_ENABLED] = enabled
        }
    }

    suspend fun setCustomBackgroundDimAlpha(alpha: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_BACKGROUND_DIM_ALPHA] = alpha.coerceIn(0.15f, 0.90f)
        }
    }

    suspend fun resetAppearanceDefaults() {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = ThemeMode.SYSTEM.name
            prefs[Keys.THEME_PALETTE] = AppThemePalette.OCEAN_BLUE.name
            prefs[Keys.USE_AMOLED_BLACK] = false
            prefs[Keys.CORNER_STYLE] = CornerStyle.BALANCED.name
            prefs[Keys.FONT_STYLE] = FontStyle.SANS.name
            prefs.remove(Keys.CUSTOM_BACKGROUND_FILE_NAME)
            prefs[Keys.CUSTOM_BACKGROUND_ENABLED] = false
            prefs[Keys.CUSTOM_BACKGROUND_DIM_ALPHA] = 0.55f
        }
    }

    suspend fun updateNotificationPreferences(
        enabled: Boolean,
        dailyReminder: Boolean,
        spendingWarning: Boolean,
        weeklyReport: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
            prefs[Keys.DAILY_REMINDER_ENABLED] = dailyReminder
            prefs[Keys.SPENDING_WARNING_ENABLED] = spendingWarning
            prefs[Keys.WEEKLY_REPORT_ENABLED] = weeklyReport
        }
    }

    suspend fun setNotificationPermissionAsked() {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_PERMISSION_ASKED] = true
        }
    }

    suspend fun recordNotificationPermissionPromptResult(granted: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_PERMISSION_ASKED] = true
            if (granted) {
                prefs[Keys.NOTIFICATIONS_ENABLED] = true
            }
        }
    }

    suspend fun restoreFromBackup(
        userName: String,
        currencyCode: String,
        themeMode: ThemeMode,
        themePalette: AppThemePalette,
        useAmoledBlack: Boolean,
        cornerStyle: CornerStyle,
        fontStyle: FontStyle,
        cycleStartDay: DayOfWeek,
        defaultCycleDurationDays: Int,
        defaultWeeklyIncomeMinor: Long,
        defaultSavingsMinor: Long
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = userName.trim()
            prefs[Keys.CURRENCY_CODE] = currencyCode
            prefs[Keys.THEME_MODE] = themeMode.name
            prefs[Keys.THEME_PALETTE] = themePalette.name
            prefs[Keys.USE_AMOLED_BLACK] = useAmoledBlack
            prefs[Keys.CORNER_STYLE] = cornerStyle.name
            prefs[Keys.FONT_STYLE] = fontStyle.name
            prefs[Keys.CYCLE_START_DAY] = cycleStartDay.name
            prefs[Keys.CYCLE_DURATION_DAYS] = defaultCycleDurationDays.coerceIn(1, 31)
            prefs[Keys.DEFAULT_WEEKLY_INCOME] = defaultWeeklyIncomeMinor.coerceAtLeast(0L)
            prefs[Keys.DEFAULT_SAVINGS] = defaultSavingsMinor.coerceAtLeast(0L)
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
