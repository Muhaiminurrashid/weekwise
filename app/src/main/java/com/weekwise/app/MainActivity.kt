package com.weekwise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.data.preferences.UserPreferencesDataStore
import com.weekwise.app.presentation.navigation.WeekWiseNavHost
import com.weekwise.app.presentation.theme.ThemeMode
import com.weekwise.app.presentation.theme.WeekWiseTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesDataStore: UserPreferencesDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by preferencesDataStore.preferences
                .map { it.themeMode }
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)

            WeekWiseTheme(themeMode = themeMode) {
                WeekWiseNavHost()
            }
        }
    }
}
