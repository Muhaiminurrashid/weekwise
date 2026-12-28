package com.weekwise.app.data.preferences

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.weekwise.app.domain.model.AppThemePalette
import com.weekwise.app.domain.model.CornerStyle
import com.weekwise.app.domain.model.FontStyle
import com.weekwise.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UserPreferencesDataStoreTest {

    private lateinit var dataStore: UserPreferencesDataStore

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        dataStore = UserPreferencesDataStore(context)
    }

    @Test
    fun `appearance customizer preferences persist and reset cleanly`() = runTest {
        dataStore.clearAll()

        dataStore.setThemeMode(ThemeMode.DARK)
        dataStore.setThemePalette(AppThemePalette.ROSE_QUARTZ)
        dataStore.setUseAmoledBlack(true)
        dataStore.setCornerStyle(CornerStyle.ROUNDED)
        dataStore.setFontStyle(FontStyle.SERIF)
        dataStore.setCustomBackground("bg_123.gif", enabled = true)
        dataStore.setCustomBackgroundDimAlpha(0.70f)

        val updated = dataStore.preferences.first()
        assertThat(updated.themeMode).isEqualTo(ThemeMode.DARK)
        assertThat(updated.themePalette).isEqualTo(AppThemePalette.ROSE_QUARTZ)
        assertThat(updated.useAmoledBlack).isTrue()
        assertThat(updated.cornerStyle).isEqualTo(CornerStyle.ROUNDED)
        assertThat(updated.fontStyle).isEqualTo(FontStyle.SERIF)
        assertThat(updated.customBackgroundFileName).isEqualTo("bg_123.gif")
        assertThat(updated.customBackgroundEnabled).isTrue()
        assertThat(updated.customBackgroundDimAlpha).isWithin(0.001f).of(0.70f)

        dataStore.setCustomBackgroundEnabled(false)
        assertThat(dataStore.preferences.first().customBackgroundEnabled).isFalse()

        dataStore.resetAppearanceDefaults()
        val reset = dataStore.preferences.first()
        assertThat(reset.themeMode).isEqualTo(ThemeMode.SYSTEM)
        assertThat(reset.themePalette).isEqualTo(AppThemePalette.OCEAN_BLUE)
        assertThat(reset.useAmoledBlack).isFalse()
        assertThat(reset.cornerStyle).isEqualTo(CornerStyle.BALANCED)
        assertThat(reset.fontStyle).isEqualTo(FontStyle.SANS)
        assertThat(reset.customBackgroundFileName).isNull()
        assertThat(reset.customBackgroundEnabled).isFalse()
        assertThat(reset.customBackgroundDimAlpha).isWithin(0.001f).of(0.55f)
    }

    @Test
    fun `first launch notification permission prompt state persists`() = runTest {
        dataStore.clearAll()

        val initial = dataStore.preferences.first()
        assertThat(initial.notificationPermissionAsked).isFalse()
        assertThat(initial.notificationsEnabled).isFalse()

        dataStore.recordNotificationPermissionPromptResult(granted = false)
        val denied = dataStore.preferences.first()
        assertThat(denied.notificationPermissionAsked).isTrue()
        assertThat(denied.notificationsEnabled).isFalse()

        dataStore.clearAll()
        dataStore.recordNotificationPermissionPromptResult(granted = true)
        val granted = dataStore.preferences.first()
        assertThat(granted.notificationPermissionAsked).isTrue()
        assertThat(granted.notificationsEnabled).isTrue()

        dataStore.clearAll()
        dataStore.setNotificationPermissionAsked()
        val askedOnly = dataStore.preferences.first()
        assertThat(askedOnly.notificationPermissionAsked).isTrue()
        assertThat(askedOnly.notificationsEnabled).isFalse()
    }
}
