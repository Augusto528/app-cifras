package com.augusto.cifras.presentation.theme

import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.augusto.cifras.settings.AppMode
import com.augusto.cifras.settings.AppSettings
import com.augusto.cifras.settings.ChordStyle
import com.augusto.cifras.settings.PaletteColor
import com.augusto.cifras.settings.ThemeMode

/** Cores e estilo específicos da cifra, separados do esquema Material. */
@Immutable
data class SheetColors(
    val chord: Color,
    val chordHighlight: Color,
    val chordStyle: ChordStyle,
    val sectionLabel: Color,
    val tab: Color,
)

val LocalSheetColors = staticCompositionLocalOf {
    SheetColors(Color(0xFFE8590C), Color(0x33E8590C), ChordStyle.COLOR, Color.Gray, Color.DarkGray)
}

fun PaletteColor.color(dark: Boolean): Color = accentShade(argb, dark)

/** A cor escolhida, um pouco mais clara no tema escuro para continuar legível. */
fun accentShade(argb: Long, dark: Boolean): Color {
    val base = Color(argb)
    return if (dark) lerp(base, Color.White, 0.35f) else base
}

/** Preto ou branco, o que se lê melhor sobre [background] (a cor pode ser qualquer uma da roda). */
fun textOn(background: Color): Color = if (background.luminance() > 0.4f) Color.Black else Color.White

/** Se o app está no tema escuro (para quem precisa refazer as cores, como a seção de partituras). */
val LocalDarkTheme = staticCompositionLocalOf { false }

/** Modo do app neste aparelho; no editor, as telas escondem as funções de palco. */
val LocalAppMode = staticCompositionLocalOf { AppMode.PRESENTER }

/**
 * Troca a cor de destaque só de um pedaço da tela, como a aba e o leitor de partituras, que
 * têm cor própria. Nulo ou igual à atual mantém o tema como está.
 */
@Composable
fun AccentTheme(accent: Long?, content: @Composable () -> Unit) {
    val dark = LocalDarkTheme.current
    val current = MaterialTheme.colorScheme
    val scheme = if (accent == null) current else remember(dark, accent) { buildScheme(accent, dark) }
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

@Composable
fun CifrasTheme(
    settings: AppSettings = AppSettings(),
    content: @Composable () -> Unit,
) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    // Cifras, partituras e repertórios trocam a cor nas próprias telas (AccentTheme); o resto usa a do sistema.
    val colorScheme = remember(dark, settings.systemAccentColor) { buildScheme(settings.systemAccentColor, dark) }
    val sheetColors = remember(dark, settings.effectiveChordColor, settings.chordStyle) { sheetColors(settings, dark) }
    CompositionLocalProvider(LocalSheetColors provides sheetColors, LocalSheetFont provides settings.sheetFont, LocalDarkTheme provides dark, LocalAppMode provides settings.mode) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}

private fun sheetColors(settings: AppSettings, dark: Boolean): SheetColors {
    val chord = accentShade(settings.effectiveChordColor, dark)
    return SheetColors(
        chord = chord,
        chordHighlight = chord.copy(alpha = if (dark) 0.28f else 0.16f),
        chordStyle = settings.chordStyle,
        sectionLabel = if (dark) Color(0xFFBDBABA) else Color(0xFF5F5E5E),
        tab = if (dark) Color(0xFFDDDDDD) else Color(0xFF3B3B3B),
    )
}

/** Palco: com [AppSettings.stageBlack], fundo preto mesmo com o app no tema claro. */
@Composable
fun StageTheme(settings: AppSettings, content: @Composable () -> Unit) {
    if (!settings.stageBlack) return content()
    val scheme = remember(settings.accentColor) { buildScheme(settings.accentColor, dark = true).copy(background = Color.Black, surface = Color.Black) }
    val colors = remember(settings.effectiveChordColor, settings.chordStyle) { sheetColors(settings, dark = true) }
    CompositionLocalProvider(LocalSheetColors provides colors, LocalDarkTheme provides true) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
    }
}

private fun buildScheme(accentArgb: Long, dark: Boolean) = if (dark) {
    val accent = AccentArgb(accentArgb)
    val primary = accentShade(accentArgb, dark = true)
    darkColorScheme(
        primary = primary,
        onPrimary = lerp(Color(accent.argb), Color.Black, 0.6f),
        primaryContainer = lerp(Color(accent.argb), Color.Black, 0.35f),
        onPrimaryContainer = lerp(Color(accent.argb), Color.White, 0.8f),
        secondaryContainer = lerp(Color(accent.argb), Color(0xFF2A2828), 0.75f),
        secondary = lerp(primary, Color.White, 0.3f),
        tertiary = lerp(primary, Color.White, 0.55f),
        background = Color(0xFF141212),
        surface = Color(0xFF141212),
        // Superfícies neutras em todo o app (sem o roxo padrão do Material), levemente puxadas
        // para a cor de destaque. Painéis, barras e janelas usam esta mesma escala.
        surfaceDim = Color(0xFF141212),
        surfaceBright = tint(0xFF3A3636, accent),
        surfaceContainerLowest = Color(0xFF0E0C0C),
        surfaceContainerLow = tint(0xFF1B1919, accent),
        surfaceContainer = tint(0xFF201D1D, accent),
        surfaceContainerHigh = tint(0xFF2A2727, accent),
        surfaceContainerHighest = tint(0xFF353131, accent),
        surfaceVariant = tint(0xFF2F2B2B, accent),
        onSurfaceVariant = Color(0xFFCFC8C8),
        outline = Color(0xFF8E8787),
        outlineVariant = Color(0xFF4A4545),
    )
} else {
    val accent = AccentArgb(accentArgb)
    val primary = Color(accent.argb)
    lightColorScheme(
        primary = primary,
        onPrimary = textOn(primary),
        primaryContainer = lerp(primary, Color.White, 0.8f),
        onPrimaryContainer = lerp(primary, Color.Black, 0.7f),
        secondaryContainer = lerp(primary, Color.White, 0.88f),
        secondary = lerp(primary, Color.Black, 0.25f),
        tertiary = lerp(primary, Color.Black, 0.5f),
        background = Color(0xFFFFFBFF),
        surface = Color(0xFFFFFBFF),
        surfaceDim = tint(0xFFE0DADA, accent),
        surfaceBright = Color(0xFFFFFBFF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = tint(0xFFF8F3F3, accent),
        surfaceContainer = tint(0xFFF3EEEE, accent),
        surfaceContainerHigh = tint(0xFFEDE8E8, accent),
        surfaceContainerHighest = tint(0xFFE7E2E2, accent),
        surfaceVariant = tint(0xFFEAE4E4, accent),
        onSurfaceVariant = Color(0xFF4F4949),
        outline = Color(0xFF7F7878),
        outlineVariant = Color(0xFFD2CBCB),
    )
}

/** Cinza neutro com um toque da cor de destaque. */
private class AccentArgb(val argb: Long)

private fun tint(neutral: Long, accent: AccentArgb): Color = lerp(Color(neutral), Color(accent.argb), 0.04f)
