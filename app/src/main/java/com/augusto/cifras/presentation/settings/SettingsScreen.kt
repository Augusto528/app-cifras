package com.augusto.cifras.presentation.settings

import com.augusto.cifras.settings.AppMode
import com.augusto.cifras.presentation.components.isNarrow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material3.Surface
import com.augusto.cifras.presentation.components.CardShape
import com.augusto.cifras.presentation.theme.accentShade
import com.augusto.cifras.presentation.components.ColorOption
import com.augusto.cifras.presentation.components.ColorChooser
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.appContainer
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.importer.text.ChordSheetTextParser
import com.augusto.cifras.presentation.chords.InstrumentSelector
import com.augusto.cifras.presentation.components.ChordSheet
import com.augusto.cifras.presentation.theme.color
import com.augusto.cifras.presentation.update.UpdateSection
import com.augusto.cifras.settings.AppSettings
import com.augusto.cifras.settings.ChordStyle
import com.augusto.cifras.settings.PaletteColor
import com.augusto.cifras.settings.ThemeMode
import com.augusto.cifras.settings.SheetFont
import com.augusto.cifras.presentation.theme.fontFamily
import kotlinx.coroutines.launch

private val PREVIEW: SongContent = ChordSheetTextParser.parse(
    "[Refrão]\nG          D/F#      Em7\nEssa é a prévia da cifra\nC9                D4   D\nCom acordes sobre a letra"
).content

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val repo = LocalContext.current.appContainer.settingsRepository
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // Valores dos controles deslizantes enquanto arrasta: a prévia acompanha ao vivo e o valor
    // é salvo ao soltar.
    var pending by remember(settings.sheetFontSize) { mutableFloatStateOf(settings.sheetFontSize) }
    var pendingSpeed by remember(settings.defaultScrollSpeed) { mutableFloatStateOf(settings.defaultScrollSpeed) }

    var area by rememberSaveable { mutableStateOf(SettingsArea.APARENCIA) }
    val areas = SettingsArea.entries.filter { settings.mode == AppMode.PRESENTER || !it.stageOnly }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configurações", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            val content: @Composable () -> Unit = {
                Column(
                    Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    SettingGroup(area.label)
                    when (area) {
                        SettingsArea.APARENCIA -> {
                                Option("Modo do app neste aparelho") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AppMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = settings.mode == mode,
                                                onClick = { scope.launch { repo.setMode(mode) } },
                                                label = { Text(mode.label) },
                                            )
                                        }
                                    }
                                    Text(
                                        settings.mode.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Option("Tema") {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ThemeMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = settings.themeMode == mode,
                                                onClick = { scope.launch { repo.setThemeMode(mode) } },
                                                label = {
                                                    Text(when (mode) {
                                                        ThemeMode.SYSTEM -> "Igual ao sistema"
                                                        ThemeMode.LIGHT -> "Claro"
                                                        ThemeMode.DARK -> "Escuro"
                                                    })
                                                },
                                            )
                                        }
                                    }
                                }
                                Option("Cores") {
                                    // Uma linha por área; a paleta só abre na que foi tocada.
                                    var openColor by rememberSaveable { mutableStateOf<String?>(null) }
                                    val row: @Composable (String, Long, suspend (Long) -> Unit) -> Unit = { label, color, save ->
                                        ColorRow(
                                            label = label,
                                            color = color,
                                            dark = dark,
                                            open = openColor == label,
                                            onToggle = { openColor = label.takeIf { it != openColor } },
                                            onSelect = { c -> scope.launch { save(c) } },
                                        )
                                    }
                                    row("Cifras", settings.accentColor) { repo.setAccentColor(it) }
                                    row("Partituras", settings.scoreAccentColor) { repo.setScoreAccentColor(it) }
                                    row("Repertórios", settings.setlistAccentColor) { repo.setSetlistAccentColor(it) }
                                    row("Tocadas no calendário", settings.eventColor) { repo.setEventColor(it) }
                                    row("Ensaios no calendário", settings.rehearsalColor) { repo.setRehearsalColor(it) }
                                    row("Sistema (configurações, acordes e o resto)", settings.systemAccentColor) { repo.setSystemAccentColor(it) }
                                }
                                // A prévia ao lado só existe na tela larga.
                                if (!isNarrow()) Option("Prévia na biblioteca") {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Switch(
                                            checked = settings.librarySplit,
                                            onCheckedChange = { v -> scope.launch { repo.setLibrarySplit(v) } },
                                        )
                                        Text(
                                            if (settings.librarySplit) "Tocar mostra a prévia ao lado; \"Abrir\" abre a música" else "Só a lista; tocar abre a música",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                        }
                        SettingsArea.CIFRA -> {
                            Text("Prévia", style = MaterialTheme.typography.titleSmall)
                            PreviewBox(pending)
                                Option("Tamanho da fonte da cifra: ${pending.toInt()}") {
                                    Slider(
                                        value = pending,
                                        onValueChange = { pending = it },
                                        onValueChangeFinished = { scope.launch { repo.setSheetFontSize(pending) } },
                                        valueRange = AppSettings.MIN_FONT_SIZE..AppSettings.MAX_FONT_SIZE,
                                        steps = ((AppSettings.MAX_FONT_SIZE - AppSettings.MIN_FONT_SIZE) / 2f).toInt() - 1,
                                    )
                                }
                                Option("Fonte da cifra") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Monoespaçadas", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        FontChips(SheetFont.entries.filter { it.monospace && (it.offered || it == settings.sheetFont) }, settings.sheetFont) { f -> scope.launch { repo.setSheetFont(f) } }
                                        Text("Proporcionais", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        FontChips(SheetFont.entries.filter { !it.monospace && (it.offered || it == settings.sheetFont) }, settings.sheetFont) { f -> scope.launch { repo.setSheetFont(f) } }
                                    }
                                }
                                Option("Colunas da cifra") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..AppSettings.MAX_COLUMNS).forEach { n ->
                                FilterChip(
                                    selected = settings.sheetColumns == n,
                                    onClick = { scope.launch { repo.setSheetColumns(n) } },
                                    label = { Text(if (n == 1) "1 coluna" else "$n colunas") },
                                )
                            }
                        }
                        Text(
                            "Também dá para trocar na barra de baixo da cifra e no modo palco. Várias colunas funcionam melhor com o tablet deitado.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Option("Cor dos acordes") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = settings.chordColor == null,
                                            onClick = { scope.launch { repo.setChordColor(null) } },
                                            label = { Text("Mesma cor das cifras") },
                                        )
                                        ColorPalette(selected = settings.chordColor, dark = dark) { c ->
                                            scope.launch { repo.setChordColor(c) }
                                        }
                                    }
                                }
                                Option("Estilo dos acordes") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = settings.chordStyle == ChordStyle.COLOR,
                                            onClick = { scope.launch { repo.setChordStyle(ChordStyle.COLOR) } },
                                            label = { Text("Só colorido") },
                                        )
                                        FilterChip(
                                            selected = settings.chordStyle == ChordStyle.HIGHLIGHT,
                                            onClick = { scope.launch { repo.setChordStyle(ChordStyle.HIGHLIGHT) } },
                                            label = { Text("Com fundo marcado") },
                                        )
                                    }
                                }
                                Option("Sustenidos ou bemóis na transposição") {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AccidentalPreference.entries.forEach { pref ->
                                            FilterChip(
                                                selected = settings.accidentalPreference == pref,
                                                onClick = { scope.launch { repo.setAccidentalPreference(pref) } },
                                                label = {
                                                    Text(when (pref) {
                                                        AccidentalPreference.AUTO -> "Automático pelo tom"
                                                        AccidentalPreference.SHARPS -> "Sempre sustenido (♯)"
                                                        AccidentalPreference.FLATS -> "Sempre bemol (♭)"
                                                    })
                                                },
                                            )
                                        }
                                    }
                                }
                                Option("Graus no lugar dos acordes") {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Switch(
                                            checked = settings.showDegrees,
                                            onCheckedChange = { v -> scope.launch { repo.setShowDegrees(v) } },
                                        )
                                        Text(
                                            if (settings.showDegrees) "Mostra I, IV, V, VIm... pelo tom da música" else "Mostra os acordes (C, F, G, Am...)",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                        }
                        SettingsArea.ROLAGEM -> {
                                Option("Velocidade padrão da rolagem: ${pendingSpeed.toInt()}") {
                                    Slider(
                                        value = pendingSpeed,
                                        onValueChange = { pendingSpeed = it },
                                        onValueChangeFinished = { scope.launch { repo.setDefaultScrollSpeed(pendingSpeed) } },
                                        valueRange = AppSettings.MIN_SCROLL_SPEED..AppSettings.MAX_SCROLL_SPEED,
                                        steps = (AppSettings.MAX_SCROLL_SPEED - AppSettings.MIN_SCROLL_SPEED).toInt() - 1,
                                    )
                                    Text(
                                        "Cada música guarda a própria velocidade quando você a ajusta na cifra.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Option("Fundo do palco") {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Switch(
                                            checked = settings.stageBlack,
                                            onCheckedChange = { v -> scope.launch { repo.setStageBlack(v) } },
                                        )
                                        Text(
                                            if (settings.stageBlack) "Sempre preto" else "Igual ao tema do app",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                                Option("Contagem antes da rolagem") {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Switch(
                                            checked = settings.countIn,
                                            onCheckedChange = { v -> scope.launch { repo.setCountIn(v) } },
                                        )
                                        Text(
                                            if (settings.countIn) "Conta 1, 2, 3, 4 no andamento da música, no começo dela" else "A rolagem começa na hora",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                                Option("Pedal e laterais da tela") {
                                    Text(
                                        "No modo palco, tocar na lateral esquerda ou direita vira a página. Os botões do pedal se configuram na área Pedal.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Option("Metrônomo") {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Switch(
                                            checked = settings.metronomeSound,
                                            onCheckedChange = { v -> scope.launch { repo.setMetronomeSound(v) } },
                                        )
                                        Text(
                                            if (settings.metronomeSound) "Com clique" else "Só o pulso visual",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                        }
                        SettingsArea.ACORDES -> {
                                Option("Instrumento dos diagramas") {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        InstrumentSelector(settings.chordInstrument, { scope.launch { repo.setChordInstrument(it) } })
                                        Text(
                                            "Vale para a faixa de acordes da cifra e para o modo palco.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Option("Faixa de acordes no topo da cifra") {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Switch(
                                            checked = settings.showChordStrip,
                                            onCheckedChange = { v -> scope.launch { repo.setShowChordStrip(v) } },
                                        )
                                        Text(
                                            if (settings.showChordStrip) "Aberta" else "Recolhida (o botão \"Acordes\" continua lá)",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                        }
                        SettingsArea.PEDAL -> PedalSection(settings.pedal, repo)
                        SettingsArea.SINCRONIZACAO -> SyncSection()
                        SettingsArea.BACKUP -> BackupSection()
                        SettingsArea.LIXEIRA -> TrashSection()
                        SettingsArea.ESPACO -> StorageSection()
                        SettingsArea.ATUALIZACAO -> UpdateSection()
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.width(240.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        areas.forEach { a ->
                            NavigationDrawerItem(
                                label = { Text(a.label) },
                                icon = { Icon(a.icon, contentDescription = null) },
                                selected = a == area,
                                onClick = { area = a },
                            )
                        }
                    }
                    VerticalDivider()
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) { content() }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    PrimaryScrollableTabRow(selectedTabIndex = areas.indexOf(area)) {
                        areas.forEach { a ->
                            Tab(selected = a == area, onClick = { area = a }, text = { Text(a.label) })
                        }
                    }
                    content()
                }
            }
        }
    }
}

/** Áreas das Configurações, na barra lateral. */
private enum class SettingsArea(val label: String, val icon: ImageVector, val stageOnly: Boolean = false) {
    APARENCIA("Aparência", Icons.Filled.Palette),
    CIFRA("Cifra e fonte", Icons.Filled.TextFields),
    ROLAGEM("Rolagem e palco", Icons.Filled.SwapVert, stageOnly = true),
    ACORDES("Acordes", Icons.Filled.MusicNote),
    PEDAL("Pedal", Icons.Filled.Keyboard, stageOnly = true),
    SINCRONIZACAO("Sincronização", Icons.Filled.CloudSync),
    BACKUP("Backup e restauração", Icons.Filled.Backup),
    LIXEIRA("Lixeira", Icons.Filled.Delete),
    ESPACO("Espaço usado", Icons.Filled.Storage),
    ATUALIZACAO("Atualização", Icons.Filled.SystemUpdate),
}

@Composable
private fun PreviewBox(fontSize: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(16.dp)
    ) {
        ChordSheet(PREVIEW, fontSize = fontSize, wrap = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FontChips(fonts: List<SheetFont>, selected: SheetFont, onSelect: (SheetFont) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        fonts.forEach { f ->
            FilterChip(
                selected = f == selected,
                onClick = { onSelect(f) },
                label = {
                    Text(
                        f.label + if (f == SheetFont.ROBOTO_MONO) " (padrão)" else "",
                        fontFamily = f.fontFamily(),
                    )
                },
            )
        }
    }
}

@Composable
private fun SettingGroup(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Option(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

/** Uma área do app e a cor dela; tocar abre ou fecha a paleta. */
@Composable
private fun ColorRow(label: String, color: Long, dark: Boolean, open: Boolean, onToggle: () -> Unit, onSelect: (Long) -> Unit) {
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = if (open) "Fechar as cores" else "Mudar a cor", onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(Modifier.size(32.dp).background(accentShade(color, dark), CircleShape))
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
            }
            if (open) Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                ColorPalette(selected = color, dark = dark, onSelect = onSelect)
            }
        }
    }
}

/** Cores padrão, recentes e roda de cores (ver [ColorChooser]). */
@Composable
private fun ColorPalette(selected: Long?, dark: Boolean, onSelect: (Long) -> Unit) {
    ColorChooser(
        selected = selected,
        presets = PaletteColor.entries.map { ColorOption(it.argb, it.label) },
        onSelect = onSelect,
        swatchSize = 44,
        shade = { accentShade(it, dark) },
    )
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
