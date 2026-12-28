package com.augusto.cifras.presentation.components

import androidx.compose.runtime.remember
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import com.augusto.cifras.domain.model.SectionFolding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import com.augusto.cifras.domain.chords.SongChords
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import com.augusto.cifras.presentation.theme.LocalSheetFont
import com.augusto.cifras.presentation.theme.SheetColors
import com.augusto.cifras.presentation.theme.fontFamily
import com.augusto.cifras.settings.ChordStyle
import com.augusto.cifras.settings.SheetFont

/**
 * Desenha a cifra com o acorde exatamente sobre o trecho da letra onde ele cai.
 *
 * - Fontes monoespaçadas: acordes e letra em duas linhas alinhadas por coluna.
 * - Fontes proporcionais: cada segmento (acorde + trecho da letra) vira uma coluna; o acorde
 *   fica sobre o primeiro caractere do seu trecho, independente da largura das letras.
 *
 * Sem [wrap], não quebra linhas e quem chama decide se há rolagem horizontal. Com ele (celular), a
 * linha que não cabe continua embaixo, com os acordes junto da letra; só a tablatura rola para o lado.
 */
@Composable
fun ChordSheet(
    content: SongContent,
    fontSize: Float,
    modifier: Modifier = Modifier,
    font: SheetFont = LocalSheetFont.current,
    /** Toque num acorde da cifra; nulo desliga (modo palco e prévias). */
    onChordClick: ((String) -> Unit)? = null,
    /** Etiquetas que recolhem a parte ao tocar (só na tela da música e no palco). */
    folding: SheetFolding? = null,
    wrap: Boolean = false,
) {
    val colors = LocalSheetColors.current
    val family = font.fontFamily()
    val base = TextStyle(
        fontFamily = family,
        fontSize = fontSize.sp,
        lineHeight = 1.25.em,
        color = MaterialTheme.colorScheme.onBackground,
    )
    val styles = SheetStyles(
        base = base,
        chord = base.copy(color = colors.chord, fontWeight = FontWeight.Bold),
        label = base.copy(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.SemiBold,
            fontSize = (fontSize * 0.85f).sp,
            color = colors.sectionLabel,
        ),
        // Tablatura sempre monoespaçada, para as casas ficarem alinhadas.
        tab = base.copy(
            fontFamily = if (font.monospace) family else SheetFont.ROBOTO_MONO.fontFamily(),
            color = colors.tab,
        ),
        monospace = font.monospace,
        onChordClick = onChordClick,
        wrap = wrap,
    )
    val sectionGap = with(LocalDensity.current) { (fontSize * 1.1f).sp.toDp() }

    Column(modifier) {
        // Partes recolhidas seguidas viram uma fileira de etiquetas lado a lado.
        var i = 0
        var first = true
        val sections = content.sections
        while (i < sections.size) {
            if (!first) Spacer(Modifier.height(sectionGap))
            first = false
            if (isFolded(sections[i], folding)) {
                var end = i
                while (end + 1 < sections.size && isFolded(sections[end + 1], folding)) end++
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (k in i..end) SectionChip(sections[k], styles, folding)
                }
                i = end + 1
            } else {
                SectionBlock(sections[i], styles, colors, folding)
                i++
            }
        }
    }
}

/** Partes recolhidas ([collapsed], pelo número da seção) e o que fazer ao tocar ou segurar a etiqueta. */
class SheetFolding(
    val collapsed: Set<Int>,
    val onToggle: (Int) -> Unit,
    val onRename: (Int) -> Unit,
)

private data class SheetStyles(
    val base: TextStyle,
    val chord: TextStyle,
    val label: TextStyle,
    val tab: TextStyle,
    val monospace: Boolean,
    val onChordClick: ((String) -> Unit)?,
    val wrap: Boolean,
)

/** Cor da etiqueta de cada tipo de seção (legível no tema claro e no escuro). */
@Composable
private fun sectionTint(type: SectionType): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val (light, night) = when (type) {
        SectionType.CHORUS -> 0xFFC62828 to 0xFFFF8A80
        SectionType.VERSE -> 0xFF1565C0 to 0xFF82B1FF
        SectionType.PRE_CHORUS -> 0xFF6A1B9A to 0xFFEA80FC
        SectionType.BRIDGE -> 0xFFEF6C00 to 0xFFFFB74D
        SectionType.INTRO, SectionType.OUTRO -> 0xFF2E7D32 to 0xFF69F0AE
        SectionType.SOLO, SectionType.INTERLUDE -> 0xFF00838F to 0xFF84FFFF
        SectionType.NOTE, SectionType.OTHER -> return MaterialTheme.colorScheme.onSurfaceVariant
    }
    return Color(if (dark) night else light)
}

private fun isFoldable(section: Section, folding: SheetFolding?) =
    folding != null && section.key >= 0 && SectionFolding.canFold(section)

private fun isFolded(section: Section, folding: SheetFolding?) =
    isFoldable(section, folding) && section.key in folding!!.collapsed

/** Etiqueta da parte; com [folding], tocar recolhe ou mostra e segurar renomeia. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionChip(section: Section, styles: SheetStyles, folding: SheetFolding?, modifier: Modifier = Modifier) {
    val label = section.label ?: return
    val foldable = isFoldable(section, folding)
    val folded = isFolded(section, folding)
    // Etiqueta colorida por tipo de seção: refrão, verso, ponte... saltam aos olhos.
    val tint = sectionTint(section.type)
    val name = if (section.type == SectionType.CHORUS) label.uppercase() else label
    Text(
        text = when {
            !foldable -> name
            folded -> "▸ $name"
            else -> "▾ $name"
        },
        style = styles.label.copy(color = tint),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = if (folded) 0.28f else 0.14f))
            .then(
                if (foldable) Modifier.combinedClickable(
                    onClickLabel = if (folded) "Mostrar $label" else "Recolher $label",
                    onLongClickLabel = "Renomear etiqueta",
                    onClick = { folding!!.onToggle(section.key) },
                    onLongClick = { folding!!.onRename(section.key) },
                ) else Modifier
            )
            .padding(horizontal = 10.dp, vertical = 1.dp),
    )
}

@Composable
private fun SectionBlock(section: Section, styles: SheetStyles, colors: SheetColors, folding: SheetFolding?) {
    if (section.label != null) SectionChip(section, styles, folding, Modifier.padding(bottom = 4.dp))
    if (isFolded(section, folding)) return
    // As linhas de uma tablatura rolam juntas, para as cordas continuarem alinhadas.
    val tabScroll = if (styles.wrap) Modifier.horizontalScroll(rememberScrollState()) else Modifier
    for (line in section.lines) {
        when (line) {
            is TabLine -> Text(line.text, style = styles.tab, softWrap = false, modifier = tabScroll)
            is CommentLine -> Text(line.text, style = styles.base.copy(fontStyle = FontStyle.Italic), softWrap = styles.wrap)
            is ChordLyricLine -> when {
                !line.hasChords -> {
                    // Linha vazia ocupa a altura de uma linha para manter o espaçamento.
                    val text = line.segments.joinToString("") { it.lyric }.trimEnd()
                    Text(text.ifEmpty { " " }, style = styles.base, softWrap = styles.wrap)
                }
                styles.monospace -> MonospaceChordLine(line, styles, colors)
                else -> ProportionalChordLine(line, styles, colors)
            }
        }
    }
}

@Composable
private fun MonospaceChordLine(line: ChordLyricLine, styles: SheetStyles, colors: SheetColors) {
    val rows = ChordSheetFormatter.formatLine(line)
    if (styles.wrap) {
        val measurer = rememberTextMeasurer()
        val columnPx = remember(measurer, styles.chord) { measurer.measure("0".repeat(20), styles.chord, softWrap = false).size.width / 20f }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = (constraints.maxWidth / columnPx).toInt()
            Column { ChordSheetFormatter.wrap(rows, columns).forEach { MonospaceRows(it, styles, colors) } }
        }
    } else MonospaceRows(rows, styles, colors)
}

@Composable
private fun MonospaceRows(rows: List<String>, styles: SheetStyles, colors: SheetColors) {
    // Continuação sem acordes: só a letra, sem linha vazia em cima.
    if (rows[0].isNotEmpty()) Text(chordRow(rows[0], colors, styles.onChordClick), style = styles.chord, softWrap = false)
    rows.getOrNull(1)?.let { Text(it, style = styles.base, softWrap = false) }
}

@Composable
private fun ProportionalChordLine(line: ChordLyricLine, styles: SheetStyles, colors: SheetColors) {
    val hasLyrics = line.hasLyrics
    val gap: Dp = with(LocalDensity.current) { (styles.base.fontSize.value * 0.4f).sp.toDp() }
    val segments: @Composable () -> Unit = {
        for (segment in line.segments) {
            Column {
                val chord = segment.chord
                if (chord != null) {
                    val highlight = colors.chordStyle == ChordStyle.HIGHLIGHT
                    val click = styles.onChordClick
                    val symbol = SongChords.clean(chord)
                    Text(
                        chord,
                        style = styles.chord,
                        softWrap = false,
                        modifier = Modifier
                            .then(if (highlight) Modifier.background(colors.chordHighlight) else Modifier)
                            .then(if (click != null && symbol != null) Modifier.clickable { click(symbol) } else Modifier)
                            .padding(end = gap),
                    )
                } else {
                    Text("", style = styles.chord, softWrap = false)
                }
                if (hasLyrics) {
                    // Em linhas só de acordes, o espaçamento vem do próprio acorde.
                    Text(segment.lyric, style = styles.base, softWrap = styles.wrap)
                }
            }
        }
    }
    // shortcut: aqui a quebra é entre acordes e pode cair no meio de uma palavra; medir palavra a palavra se incomodar
    if (styles.wrap) FlowRow { segments() } else Row { segments() }
}

/**
 * Linha de acordes; no estilo "marcado", cada acorde ganha um fundo colorido. Com
 * [onChordClick], cada acorde reconhecido vira um link que abre o diagrama.
 */
private fun chordRow(text: String, colors: SheetColors, onChordClick: ((String) -> Unit)?): AnnotatedString {
    val highlight = colors.chordStyle == ChordStyle.HIGHLIGHT
    if (!highlight && onChordClick == null) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        Regex("\\S+").findAll(text).forEach { m ->
            val start = m.range.first
            val end = m.range.last + 1
            if (highlight) addStyle(SpanStyle(background = colors.chordHighlight), start, end)
            val symbol = if (onChordClick != null) SongChords.clean(m.value) else null
            if (symbol != null) {
                addLink(
                    LinkAnnotation.Clickable(
                        tag = symbol,
                        styles = TextLinkStyles(style = SpanStyle()),
                        linkInteractionListener = { onChordClick!!(symbol) },
                    ),
                    start,
                    end,
                )
            }
        }
    }
}
