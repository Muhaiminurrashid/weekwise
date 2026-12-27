package com.weekwise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.data.preferences.CustomBackgroundStorage
import com.weekwise.app.data.preferences.UserPreferences
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.presentation.components.CustomBackgroundLayer
import com.weekwise.app.presentation.navigation.WeekWiseNavHost
import com.weekwise.app.presentation.theme.WeekWiseTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesDataStore: UserPreferencesDataStore

    @Inject
    lateinit var customBackgroundStorage: CustomBackgroundStorage

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs: UserPreferences? by preferencesDataStore.preferences
                .collectAsStateWithLifecycle(initialValue = null)

            val loadedPrefs = prefs ?: return@setContent
            val backgroundFile = remember(loadedPrefs.customBackgroundEnabled, loadedPrefs.customBackgroundFileName) {
                if (loadedPrefs.customBackgroundEnabled) {
                    customBackgroundStorage.resolveFile(loadedPrefs.customBackgroundFileName)
                } else {
                    null
                }
            }

            WeekWiseTheme(
                themeMode = loadedPrefs.themeMode,
                themePalette = loadedPrefs.themePalette,
                useAmoledBlack = loadedPrefs.useAmoledBlack,
                cornerStyle = loadedPrefs.cornerStyle,
                fontStyle = loadedPrefs.fontStyle,
                hasCustomBackground = backgroundFile != null
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (backgroundFile != null) {
                        CustomBackgroundLayer(
                            backgroundFile = backgroundFile,
                            dimAlpha = loadedPrefs.customBackgroundDimAlpha
                        )
                    }
                    WeekWiseNavHost()
                }
            }
        }
    }
}
