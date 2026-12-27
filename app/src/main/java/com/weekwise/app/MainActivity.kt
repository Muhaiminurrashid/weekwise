package com.weekwise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.data.preferences.UserPreferences
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.presentation.navigation.WeekWiseNavHost
import com.weekwise.app.presentation.theme.WeekWiseTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesDataStore: UserPreferencesDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs: UserPreferences? by preferencesDataStore.preferences
                .collectAsStateWithLifecycle(initialValue = null)

            val loadedPrefs = prefs ?: return@setContent

            WeekWiseTheme(
                themeMode = loadedPrefs.themeMode,
                themePalette = loadedPrefs.themePalette,
                useAmoledBlack = loadedPrefs.useAmoledBlack,
                cornerStyle = loadedPrefs.cornerStyle,
                fontStyle = loadedPrefs.fontStyle
            ) {
                WeekWiseNavHost()
            }
        }
    }
}
