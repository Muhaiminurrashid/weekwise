package com.weekwise.app.presentation.theme

import androidx.compose.ui.graphics.Color
import com.weekwise.app.domain.model.AppThemePalette

data class PalettePreviewColors(
    val primary: Color,
    val secondary: Color,
    val heroEnd: Color
)

fun AppThemePalette.previewColors(): PalettePreviewColors = when (this) {
    AppThemePalette.OCEAN_BLUE -> PalettePreviewColors(
        primary = Color(0xFF2563EB),
        secondary = Color(0xFF0F766E),
        heroEnd = Color(0xFF1E3A8A)
    )
    AppThemePalette.EMERALD_MINT -> PalettePreviewColors(
        primary = Color(0xFF047857),
        secondary = Color(0xFF0F766E),
        heroEnd = Color(0xFF065F46)
    )
    AppThemePalette.ROSE_QUARTZ -> PalettePreviewColors(
        primary = Color(0xFFBE185D),
        secondary = Color(0xFF9333EA),
        heroEnd = Color(0xFF831843)
    )
    AppThemePalette.LAVENDER_MIST -> PalettePreviewColors(
        primary = Color(0xFF7C3AED),
        secondary = Color(0xFF4F46E5),
        heroEnd = Color(0xFF4C1D95)
    )
    AppThemePalette.PEACH_BLOSSOM -> PalettePreviewColors(
        primary = Color(0xFFBD3728),
        secondary = Color(0xFFBE185D),
        heroEnd = Color(0xFF9A3412)
    )
    AppThemePalette.SAGE_BOTANICAL -> PalettePreviewColors(
        primary = Color(0xFF3F6212),
        secondary = Color(0xFF0F766E),
        heroEnd = Color(0xFF365314)
    )
    AppThemePalette.MIDNIGHT_SLATE -> PalettePreviewColors(
        primary = Color(0xFF0369A1),
        secondary = Color(0xFF4F46E5),
        heroEnd = Color(0xFF0F172A)
    )
    AppThemePalette.EXECUTIVE_GOLD -> PalettePreviewColors(
        primary = Color(0xFFB45309),
        secondary = Color(0xFF334155),
        heroEnd = Color(0xFF78350F)
    )
    AppThemePalette.WARM_CHARCOAL -> PalettePreviewColors(
        primary = Color(0xFFC2410C),
        secondary = Color(0xFF57534E),
        heroEnd = Color(0xFF7C2D12)
    )
    AppThemePalette.CRIMSON_CARBON -> PalettePreviewColors(
        primary = Color(0xFFDC2626),
        secondary = Color(0xFF374151),
        heroEnd = Color(0xFF991B1B)
    )
}
