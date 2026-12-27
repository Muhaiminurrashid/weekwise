package com.weekwise.app.presentation.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Immutable
data class WeekWiseExtraColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroEnd: Color
)

val LocalExtraColors = staticCompositionLocalOf {
    WeekWiseExtraColors(
        success = SemanticSuccess,
        onSuccess = Color.White,
        successContainer = SemanticSuccessContainerLight,
        warning = SemanticWarning,
        onWarning = Color.Black,
        warningContainer = SemanticWarningContainerLight,
        danger = SemanticDanger,
        onDanger = Color.White,
        dangerContainer = SemanticDangerContainerLight,
        cardBorder = LightOutline,
        heroStart = HeroGradientStartLight,
        heroEnd = HeroGradientEndLight
    )
}

private val LightColors = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = BrandSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF134E4A),
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    error = SemanticDanger,
    onError = Color.White,
    errorContainer = SemanticDangerContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColors = darkColorScheme(
    primary = BrandPrimaryDark,
    onPrimary = Color(0xFF0A192F),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = BrandSecondaryDark,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF1E1B4B),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    error = SemanticDangerDark,
    onError = Color(0xFF450A0A),
    errorContainer = SemanticDangerContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

private val LightExtraColors = WeekWiseExtraColors(
    success = SemanticSuccess,
    onSuccess = Color.White,
    successContainer = SemanticSuccessContainerLight,
    warning = SemanticWarning,
    onWarning = Color(0xFF451A03),
    warningContainer = SemanticWarningContainerLight,
    danger = SemanticDanger,
    onDanger = Color.White,
    dangerContainer = SemanticDangerContainerLight,
    cardBorder = LightOutline,
    heroStart = HeroGradientStartLight,
    heroEnd = HeroGradientEndLight
)

private val DarkExtraColors = WeekWiseExtraColors(
    success = SemanticSuccessDark,
    onSuccess = Color(0xFF052E16),
    successContainer = SemanticSuccessContainerDark,
    warning = SemanticWarningDark,
    onWarning = Color(0xFF451A03),
    warningContainer = SemanticWarningContainerDark,
    danger = SemanticDangerDark,
    onDanger = Color(0xFF450A0A),
    dangerContainer = SemanticDangerContainerDark,
    cardBorder = DarkOutline,
    heroStart = HeroGradientStartDark,
    heroEnd = HeroGradientEndDark
)

@Composable
fun WeekWiseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColors else LightColors
    val extraColors = if (isDark) DarkExtraColors else LightExtraColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalExtraColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WeekWiseTypography,
            shapes = WeekWiseShapes,
            content = content
        )
    }
}
