package com.weekwise.app.presentation.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.weekwise.app.domain.model.AppThemePalette
import com.weekwise.app.domain.model.CornerStyle
import com.weekwise.app.domain.model.FontStyle
import com.weekwise.app.domain.model.ThemeMode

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

val LocalHasCustomBackground = staticCompositionLocalOf { false }

@Composable
fun screenContainerColor(): Color {
    return if (LocalHasCustomBackground.current) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.background
    }
}

@Composable
fun cardContainerColor(): Color {
    return if (LocalHasCustomBackground.current) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.surface
    }
}

@Composable
fun bentoMutedSurfaceColor(): Color {
    return if (LocalHasCustomBackground.current) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
}

@Composable
fun bentoTintedSurfaceColor(base: Color): Color {
    return if (LocalHasCustomBackground.current) {
        base.copy(alpha = 0.86f)
    } else {
        base
    }
}

@Composable
fun weekWiseCardColors(): CardColors {
    return CardDefaults.cardColors(
        containerColor = cardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
fun cardBorderColor(): Color {
    val base = LocalExtraColors.current.cardBorder
    return if (LocalHasCustomBackground.current) {
        base.copy(alpha = 0.55f)
    } else {
        base.copy(alpha = 0.72f)
    }
}

@Composable
fun hairlineDividerColor(): Color {
    return LocalExtraColors.current.cardBorder.copy(alpha = 0.6f)
}

@Composable
fun WeekWiseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themePalette: AppThemePalette = AppThemePalette.OCEAN_BLUE,
    useAmoledBlack: Boolean = false,
    cornerStyle: CornerStyle = CornerStyle.BALANCED,
    fontStyle: FontStyle = FontStyle.SANS,
    hasCustomBackground: Boolean = false,
    updateSystemBars: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val (colorScheme, extraColors) = remember(themePalette, isDark, useAmoledBlack) {
        resolveThemePalette(
            palette = themePalette,
            isDark = isDark,
            useAmoledBlack = useAmoledBlack
        )
    }
    val typography = remember(fontStyle) { typographyFor(fontStyle) }
    val shapes = remember(cornerStyle) { shapesFor(cornerStyle) }

    if (updateSystemBars) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            DisposableEffect(view, isDark) {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                }
                onDispose { }
            }
        }
    }

    CompositionLocalProvider(
        LocalExtraColors provides extraColors,
        LocalHasCustomBackground provides hasCustomBackground,
        LocalContentColor provides colorScheme.onBackground
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
