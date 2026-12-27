package com.weekwise.app.presentation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.weekwise.app.domain.model.AppThemePalette
import com.weekwise.app.domain.model.CornerStyle
import com.weekwise.app.domain.model.FontStyle
import com.weekwise.app.domain.model.ThemeCategory
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class ThemePalettesTest {

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun `every palette resolves distinct light and dark schemes and surface containers`() {
        val lightHighContainers = mutableSetOf<Color>()
        AppThemePalette.entries.forEach { palette ->
            val (lightColors, lightExtra) = resolveThemePalette(
                palette = palette,
                isDark = false,
                useAmoledBlack = false
            )
            val (darkColors, darkExtra) = resolveThemePalette(
                palette = palette,
                isDark = true,
                useAmoledBlack = false
            )

            assertThat(lightColors.background).isNotEqualTo(darkColors.background)
            assertThat(lightColors.surface).isNotEqualTo(darkColors.surface)
            assertThat(lightColors.surfaceContainerHigh).isNotEqualTo(darkColors.surfaceContainerHigh)
            assertThat(lightColors.inverseSurface).isNotEqualTo(darkColors.inverseSurface)
            assertThat(lightExtra.heroStart).isNotEqualTo(lightExtra.heroEnd)
            assertThat(darkExtra.heroStart).isNotEqualTo(darkExtra.heroEnd)
            lightHighContainers.add(lightColors.surfaceContainerHigh)
        }
        assertThat(lightHighContainers.size).isAtLeast(5)
    }

    @Test
    fun `amoled black overrides all dark surface roles to near-black while keeping primary`() {
        AppThemePalette.entries.forEach { palette ->
            val (normalDark, _) = resolveThemePalette(
                palette = palette,
                isDark = true,
                useAmoledBlack = false
            )
            val (amoledDark, amoledExtra) = resolveThemePalette(
                palette = palette,
                isDark = true,
                useAmoledBlack = true
            )

            assertThat(amoledDark.background).isEqualTo(Color.Black)
            assertThat(amoledDark.surface).isEqualTo(Color(0xFF09090B))
            assertThat(amoledDark.surfaceContainerLowest).isEqualTo(Color.Black)
            assertThat(amoledDark.surfaceContainerLow).isEqualTo(Color(0xFF09090B))
            assertThat(amoledDark.surfaceContainer).isEqualTo(Color(0xFF101014))
            assertThat(amoledDark.surfaceContainerHigh).isEqualTo(Color(0xFF16161B))
            assertThat(amoledDark.surfaceContainerHighest).isEqualTo(Color(0xFF1E1E24))
            assertThat(amoledDark.primary).isEqualTo(normalDark.primary)
            assertThat(amoledExtra.cardBorder).isEqualTo(Color(0xFF27272A))
        }
    }

    @Test
    fun `all palettes meet WCAG AA 4_5 contrast across key foreground and background pairs`() {
        val configs = listOf(
            false to false,
            true to false,
            true to true
        )
        AppThemePalette.entries.forEach { palette ->
            configs.forEach { (isDark, amoled) ->
                val (colors, extra) = resolveThemePalette(palette, isDark, amoled)
                val label = "$palette (dark=$isDark, amoled=$amoled)"

                assertWithMessage("$label: onPrimary on primary")
                    .that(contrastRatio(colors.onPrimary, colors.primary)).isAtLeast(4.5)
                assertWithMessage("$label: onSecondary on secondary")
                    .that(contrastRatio(colors.onSecondary, colors.secondary)).isAtLeast(4.5)
                assertWithMessage("$label: onPrimaryContainer on primaryContainer")
                    .that(contrastRatio(colors.onPrimaryContainer, colors.primaryContainer)).isAtLeast(4.5)
                assertWithMessage("$label: onSecondaryContainer on secondaryContainer")
                    .that(contrastRatio(colors.onSecondaryContainer, colors.secondaryContainer)).isAtLeast(4.5)
                assertWithMessage("$label: onBackground on background")
                    .that(contrastRatio(colors.onBackground, colors.background)).isAtLeast(4.5)
                assertWithMessage("$label: onSurface on surface")
                    .that(contrastRatio(colors.onSurface, colors.surface)).isAtLeast(4.5)
                assertWithMessage("$label: onSurfaceVariant on surface")
                    .that(contrastRatio(colors.onSurfaceVariant, colors.surface)).isAtLeast(4.5)
                assertWithMessage("$label: primary on background")
                    .that(contrastRatio(colors.primary, colors.background)).isAtLeast(4.5)
                assertWithMessage("$label: primary on surface")
                    .that(contrastRatio(colors.primary, colors.surface)).isAtLeast(4.5)
                assertWithMessage("$label: inverseOnSurface on inverseSurface")
                    .that(contrastRatio(colors.inverseOnSurface, colors.inverseSurface)).isAtLeast(4.5)
                assertWithMessage("$label: white on heroStart")
                    .that(contrastRatio(Color.White, extra.heroStart)).isAtLeast(4.5)
                assertWithMessage("$label: white on heroEnd")
                    .that(contrastRatio(Color.White, extra.heroEnd)).isAtLeast(4.5)
            }
        }
    }

    @Test
    fun `every theme category contains multiple palettes`() {
        ThemeCategory.entries.forEach { category ->
            val count = AppThemePalette.entries.count { it.category == category }
            assertThat(count).isAtLeast(2)
        }
    }

    @Test
    fun `typographyFor preserves tabular numerals and applies requested font family`() {
        FontStyle.entries.forEach { style ->
            val typo = typographyFor(style)
            val expectedFamily = when (style) {
                FontStyle.SANS -> FontFamily.SansSerif
                FontStyle.SERIF -> FontFamily.Serif
                FontStyle.MONO -> FontFamily.Monospace
            }

            assertThat(typo.displaySmall.fontFamily).isEqualTo(expectedFamily)
            assertThat(typo.displaySmall.fontFeatureSettings).isEqualTo("tnum")
            assertThat(typo.bodyMedium.fontFamily).isEqualTo(expectedFamily)
        }
    }

    @Test
    fun `shapesFor creates distinct shapes per corner style`() {
        val mediumShapes = CornerStyle.entries.map { shapesFor(it).medium }.toSet()
        assertThat(mediumShapes).hasSize(CornerStyle.entries.size)
    }
}
