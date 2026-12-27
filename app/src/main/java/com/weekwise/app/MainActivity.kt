package com.weekwise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.data.preferences.CustomBackgroundStorage
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.domain.model.AppThemePalette
import com.weekwise.app.domain.model.CornerStyle
import com.weekwise.app.domain.model.FontStyle
import com.weekwise.app.domain.model.ThemeMode
import com.weekwise.app.presentation.components.CustomBackgroundLayer
import com.weekwise.app.presentation.navigation.WeekWiseNavHost
import com.weekwise.app.presentation.theme.WeekWiseTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@Immutable
private data class AppearancePrefs(
    val themeMode: ThemeMode,
    val themePalette: AppThemePalette,
    val useAmoledBlack: Boolean,
    val cornerStyle: CornerStyle,
    val fontStyle: FontStyle,
    val customBackgroundEnabled: Boolean,
    val customBackgroundFileName: String?,
    val customBackgroundDimAlpha: Float
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesDataStore: UserPreferencesDataStore

    @Inject
    lateinit var customBackgroundStorage: CustomBackgroundStorage

    @Volatile
    private var isPrefsLoaded: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { !isPrefsLoaded }
        enableEdgeToEdge()

        setContent {
            val appearanceFlow = remember {
                preferencesDataStore.preferences
                    .map { prefs ->
                        AppearancePrefs(
                            themeMode = prefs.themeMode,
                            themePalette = prefs.themePalette,
                            useAmoledBlack = prefs.useAmoledBlack,
                            cornerStyle = prefs.cornerStyle,
                            fontStyle = prefs.fontStyle,
                            customBackgroundEnabled = prefs.customBackgroundEnabled,
                            customBackgroundFileName = prefs.customBackgroundFileName,
                            customBackgroundDimAlpha = prefs.customBackgroundDimAlpha
                        )
                    }
                    .distinctUntilChanged()
            }
            val appearance: AppearancePrefs? by appearanceFlow.collectAsStateWithLifecycle(initialValue = null)

            val loaded = appearance
            if (loaded == null) {
                return@setContent
            }
            isPrefsLoaded = true

            val backgroundFile by produceState<File?>(
                initialValue = null,
                key1 = loaded.customBackgroundEnabled,
                key2 = loaded.customBackgroundFileName
            ) {
                value = if (loaded.customBackgroundEnabled) {
                    withContext(Dispatchers.IO) {
                        customBackgroundStorage.resolveFile(loaded.customBackgroundFileName)
                    }
                } else {
                    null
                }
            }

            WeekWiseTheme(
                themeMode = loaded.themeMode,
                themePalette = loaded.themePalette,
                useAmoledBlack = loaded.useAmoledBlack,
                cornerStyle = loaded.cornerStyle,
                fontStyle = loaded.fontStyle,
                hasCustomBackground = backgroundFile != null
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (backgroundFile != null) {
                        CustomBackgroundLayer(
                            backgroundFile = backgroundFile!!,
                            dimAlpha = loaded.customBackgroundDimAlpha
                        )
                    }
                    WeekWiseNavHost()
                }
            }
        }
    }
}
