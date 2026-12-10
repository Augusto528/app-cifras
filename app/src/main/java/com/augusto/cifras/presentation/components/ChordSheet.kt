package com.augusto.cifras.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.CommentLine
import com.augusto.cifras.domain.model.Section
import com.augusto.cifras.domain.model.SectionType
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.model.TabLine
import com.augusto.cifras.importer.text.ChordSheetFormatter
import com.augusto.cifras.presentation.theme.LocalSheetColors
import com.augusto.cifras.presentation.theme.SheetColors
import com.augusto.cifras.settings.ChordStyle

/**
 * Desenha a cifra com fonte monoespaçada: cada acorde fica exatamente sobre a sílaba onde cai.
 * Não quebra linhas, para não desalinhar acordes; quem chama decide se há rolagem horizontal.
 */
@Composable
fun ChordSheet(
    content: SongContent,
    fontSize: Float,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSheetColors.current
    val base = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = fontSize.sp,
        lineHeight = 1.25.em,
        color = MaterialTheme.colorScheme.onBackground,
    )
    val chordStyle = base.copy(color = colors.chord, fontWeight = FontWeight.Bold)
    val labelStyle = base.copy(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = (fontSize * 0.85f).sp,
        color = colors.sectionLabel,
    )

    Column(modifier) {
        content.sections.forEachIndexed { index, section ->
            if (index > 0) Spacer(Modifier.height((fontSize * 1.1f).dpFromSp()))
            SectionBlock(section, base, chordStyle, labelStyle, colors)
        }
    }
}

@Composable
private fun SectionBlock(
    section: Section,
    base: TextStyle,
    chordStyle: TextStyle,
    labelStyle: TextStyle,
    colors: SheetColors,
) {
    section.label?.let {
        Text(
            text = if (section.type == SectionType.CHORUS) it.uppercase() else it,
            style = labelStyle,
            modifier = Modifier.padding(bottom = 2.sp.dpFromSp()),
        )
    }
    for (line in section.lines) {
        when (line) {
            is TabLine -> Text(line.text, style = base.copy(color = colors.tab), softWrap = false)
            is CommentLine -> Text(line.text, style = base.copy(fontStyle = FontStyle.Italic), softWrap = false)
            is ChordLyricLine -> {
                val rows = ChordSheetFormatter.formatLine(line)
                if (line.hasChords) {
                    Text(chordRow(rows[0], colors), style = chordStyle, softWrap = false)
                    rows.getOrNull(1)?.let { Text(it, style = base, softWrap = false) }
                } else {
                    // Linha vazia ocupa a altura de uma linha para manter o espaçamento.
                    Text(rows[0].ifEmpty { " " }, style = base, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun Float.dpFromSp() = with(androidx.compose.ui.platform.LocalDensity.current) { this@dpFromSp.sp.toDp() }

@Composable
private fun androidx.compose.ui.unit.TextUnit.dpFromSp() =
    with(androidx.compose.ui.platform.LocalDensity.current) { this@dpFromSp.toDp() }

/** Linha de acordes; no estilo "marcado", cada acorde ganha um fundo colorido. */
private fun chordRow(text: String, colors: SheetColors): AnnotatedString {
    if (colors.chordStyle != ChordStyle.HIGHLIGHT) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        Regex("\\S+").findAll(text).forEach { m ->
            addStyle(SpanStyle(background = colors.chordHighlight), m.range.first, m.range.last + 1)
        }
    }
}
