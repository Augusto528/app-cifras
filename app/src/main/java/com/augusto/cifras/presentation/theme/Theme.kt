package com.augusto.cifras.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val Orange = Color(0xFFE8590C)
private val OrangeLight = Color(0xFFFF8A4C)

private val LightColors = lightColorScheme(
    primary = Orange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCB),
    onPrimaryContainer = Color(0xFF360F00),
    secondary = Color(0xFF77574A),
    background = Color(0xFFFFFBFF),
    surface = Color(0xFFFFFBFF),
)

private val DarkColors = darkColorScheme(
    primary = OrangeLight,
    onPrimary = Color(0xFF581E00),
    primaryContainer = Color(0xFF7C2E00),
    onPrimaryContainer = Color(0xFFFFDBCB),
    secondary = Color(0xFFE7BEAD),
    background = Color(0xFF141212),
    surface = Color(0xFF141212),
)

/** Cores específicas da cifra, separadas do esquema Material. */
@Immutable
data class SheetColors(val chord: Color, val sectionLabel: Color, val tab: Color)

private val LightSheetColors = SheetColors(chord = Orange, sectionLabel = Color(0xFF5F5E5E), tab = Color(0xFF3B3B3B))
private val DarkSheetColors = SheetColors(chord = OrangeLight, sectionLabel = Color(0xFFBDBABA), tab = Color(0xFFDDDDDD))

val LocalSheetColors = staticCompositionLocalOf { LightSheetColors }

@Composable
fun CifrasTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalSheetColors provides if (darkTheme) DarkSheetColors else LightSheetColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            content = content,
        )
    }
}
