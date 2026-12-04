package com.aistudio.familygames.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Font scale (§4.6, fix-round F3): the persisted Small/Medium/Large
 * setting (SettingsDefaults.fontScale: 0.9 / 1.0 / 1.15) multiplies every
 * UI text size. Two layers, both driven by the same value:
 * (1) [FamilyGamesTheme] scales the Material3 typography, so every Text
 * without an explicit fontSize scales; (2) [LocalFontScale] +
 * [scaledSp] scale every explicit `fontSize = N.sp` call site.
 * The shipped code had fontScale() with zero callers — the setting was a
 * silent no-op.
 */
val LocalFontScale = compositionLocalOf { 1.0f }

/** An explicit text size, multiplied by the current font scale. */
@Composable
fun scaledSp(base: Float): TextUnit = (base * LocalFontScale.current).sp

/**
 * Material3 theme, Arabic-first typography (system fonts — no bundled
 * fonts, SPEC §7.2). Player colours are the fixed set from SPEC §4.2.
 */
val PlayerRed = Color(0xFFD64545)
val PlayerBlue = Color(0xFF2E7DD1)
val PlayerGreen = Color(0xFF2E9E5B)
val PlayerYellow = Color(0xFFE0A800)

fun playerColor(index: Int): Color = when (index % 4) {
    0 -> PlayerRed
    1 -> PlayerBlue
    2 -> PlayerGreen
    else -> PlayerYellow
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E7DD1),
    secondary = Color(0xFF2E9E5B),
    tertiary = Color(0xFFD64545)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6AA9E8),
    secondary = Color(0xFF5CB87F),
    tertiary = Color(0xFFE07A7A)
)

@Composable
fun FamilyGamesTheme(
    darkTheme: Boolean = false,
    /** Font scale from settings (§4.6): 0.9 / 1.0 / 1.15. */
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = scaledTypography(fontScale),
        content = content
    )
}

/** The default Material3 typography with every size × [fontScale]. */
private fun scaledTypography(fontScale: Float): Typography {
    if (fontScale == 1.0f) return Typography()
    val base = Typography()
    fun scale(style: TextStyle): TextStyle = style.copy(
        fontSize = style.fontSize * fontScale,
        lineHeight = style.lineHeight * fontScale
    )
    return base.copy(
        displayLarge = scale(base.displayLarge),
        displayMedium = scale(base.displayMedium),
        displaySmall = scale(base.displaySmall),
        headlineLarge = scale(base.headlineLarge),
        headlineMedium = scale(base.headlineMedium),
        headlineSmall = scale(base.headlineSmall),
        titleLarge = scale(base.titleLarge),
        titleMedium = scale(base.titleMedium),
        titleSmall = scale(base.titleSmall),
        bodyLarge = scale(base.bodyLarge),
        bodyMedium = scale(base.bodyMedium),
        bodySmall = scale(base.bodySmall),
        labelLarge = scale(base.labelLarge),
        labelMedium = scale(base.labelMedium),
        labelSmall = scale(base.labelSmall)
    )
}
