package com.augusto.cifras.presentation.calendar

import com.augusto.cifras.presentation.theme.textOn
import androidx.compose.material3.Button
import com.augusto.cifras.presentation.components.CardShape
import com.augusto.cifras.domain.model.SetlistGroups
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.FilterChip
import com.augusto.cifras.domain.model.LiturgicalDay
import com.augusto.cifras.domain.model.Liturgy
import com.augusto.cifras.domain.model.YearSummary
import com.augusto.cifras.settings.ReminderTime
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.augusto.cifras.appContainer
import com.augusto.cifras.data.dao.RehearsalDao
import com.augusto.cifras.data.entity.RehearsalEntity
import com.augusto.cifras.data.repository.Deletions
import com.augusto.cifras.domain.model.CalendarEvent
import com.augusto.cifras.domain.model.CalendarMonth
import com.augusto.cifras.domain.model.Setlist
import com.augusto.cifras.domain.repository.SetlistRepository
import com.augusto.cifras.presentation.components.ColorChooser
import com.augusto.cifras.presentation.components.ColorOption
import com.augusto.cifras.presentation.setlists.EventDateDialog
import com.augusto.cifras.presentation.setlists.eventDateText
import com.augusto.cifras.presentation.setlists.todayEpochDay
import com.augusto.cifras.settings.PaletteColor
import com.augusto.cifras.settings.SettingsRepository
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CalendarUiState(
    /** Tocadas e ensaios por dia (dias desde 1970-01-01). */
    val byDay: Map<Long, List<CalendarEvent>> = emptyMap(),
    val setlists: List<Setlist> = emptyList(),
    val eventColor: Long = PaletteColor.BLUE.argb,
    val rehearsalColor: Long = PaletteColor.GREEN.argb,
    val liturgy: Boolean = false,
    val reminder: ReminderTime = ReminderTime.OFF,
)

class CalendarViewModel(
    private val setlists: SetlistRepository,
    private val rehearsals: RehearsalDao,
    private val settings: SettingsRepository,
    private val deletions: Deletions,
) : ViewModel() {
    val uiState: StateFlow<CalendarUiState> = combine(
        setlists.observeSetlists(),
        rehearsals.observeAll(),
        settings.settings,
    ) { lists, reh, s ->
        val shows = lists.mapNotNull { l -> l.eventDate?.let { CalendarEvent(it, false, l.name, setlistId = l.id) } }
        val practices = reh.map { r ->
            CalendarEvent(
                r.day, true,
                title = r.setlistName ?: r.title.ifBlank { "Ensaio" },
                setlistId = r.setlistId,
                rehearsalId = r.id,
                note = if (r.setlistName != null) r.title else "",
            )
        }
        // No mesmo dia, a tocada vem antes dos ensaios.
        CalendarUiState((shows + practices).groupBy { it.day }, lists, s.eventColor, s.rehearsalColor, s.liturgy, s.reminder)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    fun save(rehearsal: RehearsalEntity) {
        viewModelScope.launch { rehearsals.upsert(rehearsal) }
    }

    fun setLiturgy(on: Boolean) {
        viewModelScope.launch { settings.setLiturgy(on) }
    }

    fun setReminder(time: ReminderTime) {
        viewModelScope.launch { settings.setReminder(time) }
    }

    suspend fun summary(year: Int): YearSummary {
        val today = todayEpochDay()
        val from = LocalDate.of(year, 1, 1).toEpochDay()
        val to = minOf(LocalDate.of(year, 12, 31).toEpochDay(), today)
        return YearSummary.of(year, today, uiState.value.byDay.values.flatten(), setlists.playedBetween(from, to))
    }

    fun delete(id: String) {
        viewModelScope.launch { deletions.deleteRehearsal(id) }
    }

    fun setEventColor(c: Long) {
        viewModelScope.launch { settings.setEventColor(c) }
    }

    fun setRehearsalColor(c: Long) {
        viewModelScope.launch { settings.setRehearsalColor(c) }
    }
}

private val BR = Locale.forLanguageTag("pt-BR")

/**
 * Calendário interno: o mês com as tocadas (datas dos repertórios) e os ensaios, cada um com a
 * sua cor. Tocar num dia mostra o que tem nele; dali se abre o repertório ou se marca um ensaio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(onBack: () -> Unit, onOpenSetlist: (String) -> Unit) {
    val container = LocalContext.current.appContainer
    val viewModel: CalendarViewModel = viewModel(
        factory = viewModelFactory {
            initializer { CalendarViewModel(container.setlistRepository, container.rehearsals, container.settingsRepository, container.deletions) }
        }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val today = remember { todayEpochDay() }
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selected by rememberSaveable { mutableStateOf(today) }
    var editing by remember { mutableStateOf<RehearsalEntity?>(null) }
    var coloring by remember { mutableStateOf<Boolean?>(null) } // true = ensaios, false = tocadas
    var reminding by remember { mutableStateOf(false) }
    var summarizing by remember { mutableStateOf(false) }
    val shown = YearMonth.parse(month)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calendário", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
                actions = {
                    IconButton(onClick = { summarizing = true }) { Icon(Icons.Filled.BarChart, contentDescription = "Resumo do ano") }
                    IconButton(onClick = { reminding = true }) {
                        Icon(
                            if (state.reminder == ReminderTime.OFF) Icons.Filled.NotificationsNone else Icons.Filled.NotificationsActive,
                            contentDescription = "Lembretes",
                        )
                    }
                    TextButton(onClick = { month = YearMonth.now().toString(); selected = today }) { Text("Hoje") }
                },
            )
        },
    ) { padding ->
        val wide = LocalConfiguration.current.screenWidthDp >= 600
        val grid: @Composable (Modifier) -> Unit = { mod ->
            Column(mod) {
                MonthHeader(
                    shown,
                    onPrev = { month = shown.minusMonths(1).toString() },
                    onNext = { month = shown.plusMonths(1).toString() },
                )
                MonthGrid(shown, state, today, selected) { selected = it }
                Legend(state, onColor = { coloring = it }, onLiturgy = { viewModel.setLiturgy(!state.liturgy) })
            }
        }
        val onEdit: (CalendarEvent) -> Unit = { e ->
            editing = RehearsalEntity(e.rehearsalId!!, e.day, if (e.setlistId == null) e.title else e.note, e.setlistId)
        }
        val upcoming: @Composable () -> Unit = {
            UpcomingPanel(state, today, onOpenSetlist, onEdit)
        }
        val dayPanel: @Composable (Modifier) -> Unit = { mod ->
            DayPanel(
                day = selected,
                today = today,
                events = state.byDay[selected].orEmpty().sortedBy { it.isRehearsal },
                state = state,
                onOpenSetlist = onOpenSetlist,
                onEdit = onEdit,
                onNew = { editing = RehearsalEntity(UUID.randomUUID().toString(), selected) },
                modifier = mod,
            )
        }
        if (wide) {
            Row(Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(2f).verticalScroll(rememberScrollState())) {
                    grid(Modifier.fillMaxWidth())
                    upcoming()
                }
                dayPanel(Modifier.weight(1f).verticalScroll(rememberScrollState()))
            }
        } else {
            Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                grid(Modifier.fillMaxWidth())
                Spacer(Modifier.height(16.dp))
                dayPanel(Modifier.fillMaxWidth())
                upcoming()
            }
        }
    }

    if (reminding) ReminderDialog(state.reminder, onPick = viewModel::setReminder, onDismiss = { reminding = false })
    if (summarizing) YearSummaryDialog(LocalDate.ofEpochDay(today).year, viewModel::summary, onDismiss = { summarizing = false })
    editing?.let { r ->
        RehearsalDialog(
            initial = r,
            isNew = state.byDay.values.flatten().none { it.rehearsalId == r.id },
            setlists = state.setlists,
            onDismiss = { editing = null },
            onSave = { viewModel.save(it); selected = it.day; editing = null },
            onDelete = { viewModel.delete(r.id); editing = null },
        )
    }
    coloring?.let { rehearsal ->
        AlertDialog(
            onDismissRequest = { coloring = null },
            title = { Text(if (rehearsal) "Cor dos ensaios" else "Cor das tocadas") },
            text = {
                ColorChooser(
                    selected = if (rehearsal) state.rehearsalColor else state.eventColor,
                    presets = PaletteColor.entries.map { ColorOption(it.argb, it.label) },
                    onSelect = { c -> if (rehearsal) viewModel.setRehearsalColor(c) else viewModel.setEventColor(c) },
                    swatchSize = 36,
                )
            },
            confirmButton = { TextButton(onClick = { coloring = null }) { Text("Pronto") } },
        )
    }
}

@Composable
private fun MonthHeader(month: YearMonth, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mês anterior") }
        Text(
            month.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", BR)).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próximo mês") }
    }
}

@Composable
private fun MonthGrid(month: YearMonth, state: CalendarUiState, today: Long, selected: Long, onSelect: (Long) -> Unit) {
    val days = remember(month) { CalendarMonth.days(month) }
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { d ->
            Text(
                d,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
    days.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            week.forEach { date ->
                DayCell(
                    date = date,
                    inMonth = YearMonth.from(date) == month,
                    isToday = date.toEpochDay() == today,
                    isSelected = date.toEpochDay() == selected,
                    events = state.byDay[date.toEpochDay()].orEmpty().sortedBy { it.isRehearsal },
                    state = state,
                    onClick = { onSelect(date.toEpochDay()) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun CalendarUiState.colorOf(e: CalendarEvent) = Color(if (e.isRehearsal) rehearsalColor else eventColor)

/** Um dia: o número e, embaixo, faixas com os nomes (tela larga) ou pontos (tela estreita). */
@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    events: List<CalendarEvent>,
    state: CalendarUiState,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val feast = remember(date, state.liturgy) { if (state.liturgy) Liturgy.of(date).takeIf { it.feast } else null }
    val described = buildString {
        append(date.format(DateTimeFormatter.ofPattern("d 'de' MMMM", BR)))
        feast?.let { append(", ").append(it.name) }
        events.forEach { append(", ").append(if (it.isRehearsal) "ensaio " else "tocada ").append(it.title) }
    }
    BoxWithConstraints(
        modifier
            .aspectRatio(0.9f)
            .padding(2.dp)
            .background(if (isSelected) scheme.secondaryContainer else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = described },
    ) {
        val roomy = maxWidth >= 56.dp
        Column(Modifier.fillMaxSize().padding(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(28.dp)
                    .then(if (isToday) Modifier.border(BorderStroke(2.dp, scheme.primary), CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (inMonth) scheme.onSurface else scheme.onSurface.copy(alpha = 0.35f),
                )
            }
            if (roomy) {
                events.take(3).forEach { e ->
                    Surface(
                        color = state.colorOf(e).copy(alpha = if (inMonth) 1f else 0.4f),
                        contentColor = textOn(state.colorOf(e)),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    ) {
                        Text(
                            e.title,
                            style = MaterialTheme.typography.labelSmall,
                            // Um evento só no dia tem espaço para duas linhas.
                            maxLines = if (events.size == 1) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
                if (events.size > 3) Text("+${events.size - 3}", style = MaterialTheme.typography.labelSmall)
            } else if (events.isNotEmpty()) {
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    events.take(4).forEach { e -> Box(Modifier.size(6.dp).background(state.colorOf(e), CircleShape)) }
                }
            }
        }
        // Domingos, festas e solenidades: um traço na cor litúrgica, embaixo do dia.
        feast?.let {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp).width(20.dp).height(4.dp)
                    .background(Color(it.color.argb).copy(alpha = if (inMonth) 1f else 0.4f), CircleShape)
                    .border(0.5.dp, scheme.outline.copy(alpha = if (inMonth) 1f else 0.4f), CircleShape),
            )
        }
    }
}

/** Legenda das cores; tocar muda a cor. */
@Composable
private fun Legend(state: CalendarUiState, onColor: (Boolean) -> Unit, onLiturgy: () -> Unit) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false to "Tocadas", true to "Ensaios").forEach { (rehearsal, label) ->
            Row(
                Modifier
                    .clickable { onColor(rehearsal) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .semantics { contentDescription = "Cor das ${label.lowercase()}: tocar para mudar" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(12.dp).background(Color(if (rehearsal) state.rehearsalColor else state.eventColor), CircleShape))
                Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
            }
        }
        FilterChip(selected = state.liturgy, onClick = onLiturgy, label = { Text("Litúrgico") })
    }
}

/** O que tem no dia escolhido, e o botão de marcar ensaio nele. */
@Composable
private fun DayPanel(
    day: Long,
    today: Long,
    events: List<CalendarEvent>,
    state: CalendarUiState,
    onOpenSetlist: (String) -> Unit,
    onEdit: (CalendarEvent) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(eventDateText(day, today).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (state.liturgy) LiturgyLine(remember(day) { Liturgy.of(LocalDate.ofEpochDay(day)) })
        if (events.isEmpty()) {
            Text("Nada marcado neste dia.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        events.forEach { e -> EventRow(e, state, null, onOpenSetlist, onEdit) }
        FilledTonalButton(onClick = onNew) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text("Marcar ensaio", modifier = Modifier.padding(start = 6.dp))
        }
    }
}

/** "3º Domingo do Advento", com a cor litúrgica e o ano das leituras. */
@Composable
private fun LiturgyLine(day: LiturgicalDay) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(14.dp).background(Color(day.color.argb), CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        Column(Modifier.padding(start = 8.dp)) {
            Text(day.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                "Cor: ${day.color.label} · ano ${day.cycle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Quantos próximos eventos a lista embaixo do mês mostra. */
private const val UPCOMING_SHOWN = 8

/** Próximas tocadas e ensaios, de hoje em diante, com quanto falta para cada um. */
@Composable
private fun UpcomingPanel(state: CalendarUiState, today: Long, onOpenSetlist: (String) -> Unit, onEdit: (CalendarEvent) -> Unit) {
    val next = remember(state.byDay, today) {
        state.byDay.filterKeys { it >= today }.toSortedMap().values.flatten().take(UPCOMING_SHOWN)
    }
    if (next.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Próximos eventos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        next.forEach { e ->
            val date = listOfNotNull(eventDateText(e.day, today), SetlistGroups.countdown(e.day, today)).joinToString(" · ")
            EventRow(e, state, date, onOpenSetlist, onEdit)
        }
    }
}

/** Uma tocada ou ensaio; tocar abre o repertório ou edita o ensaio. [date] aparece na lista de próximos. */
@Composable
private fun EventRow(
    e: CalendarEvent,
    state: CalendarUiState,
    date: String?,
    onOpenSetlist: (String) -> Unit,
    onEdit: (CalendarEvent) -> Unit,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = { if (e.isRehearsal) onEdit(e) else e.setlistId?.let(onOpenSetlist) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(6.dp).height(36.dp).background(state.colorOf(e), RoundedCornerShape(3.dp)))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                val kind = if (!e.isRehearsal) "Tocada" else if (e.setlistId != null) "Ensaio do repertório" else "Ensaio avulso"
                Text(
                    listOfNotNull(kind, date).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(e.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (e.note.isNotBlank()) Text(e.note, style = MaterialTheme.typography.bodySmall)
            }
            if (e.isRehearsal && e.setlistId != null) {
                TextButton(onClick = { onOpenSetlist(e.setlistId) }) { Text("Abrir") }
            }
        }
    }
}

/**
 * Criar ou mudar um ensaio: dia, repertório (ou avulso) e um nome ou observação. Com
 * [fixedSetlist], o repertório já vem escolhido (é a tela do próprio repertório).
 */
@Composable
fun RehearsalDialog(
    initial: RehearsalEntity,
    isNew: Boolean,
    setlists: List<Setlist>,
    onDismiss: () -> Unit,
    onSave: (RehearsalEntity) -> Unit,
    onDelete: () -> Unit,
    fixedSetlist: Boolean = false,
) {
    var day by remember { mutableStateOf(initial.day) }
    var title by remember { mutableStateOf(initial.title) }
    var setlistId by remember { mutableStateOf(initial.setlistId) }
    var picking by remember { mutableStateOf(false) }
    var choosingSetlist by remember { mutableStateOf(false) }
    val today = remember { todayEpochDay() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Novo ensaio" else "Ensaio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.material3.AssistChip(
                    onClick = { picking = true },
                    label = { Text(eventDateText(day, today)) },
                    leadingIcon = { Icon(Icons.Filled.Event, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                if (!fixedSetlist) {
                    androidx.compose.material3.AssistChip(
                        onClick = { choosingSetlist = true },
                        label = { Text(setlistId?.let { id -> setlists.find { it.id == id }?.name } ?: "Avulso (sem repertório)") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                }
                androidx.compose.material3.OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(60) },
                    singleLine = true,
                    label = { Text(if (setlistId == null) "Nome do ensaio" else "Observação (opcional)") },
                    placeholder = { Text(if (setlistId == null) "Ensaio do coral" else "19h na igreja") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(initial.copy(day = day, title = title.trim(), setlistId = setlistId)) }) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text("Excluir") }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
    )
    if (picking) {
        EventDateDialog(initial = day, onDismiss = { picking = false }, onPick = { d -> d?.let { day = it }; picking = false })
    }
    if (choosingSetlist) {
        // Repertórios com data de hoje em diante primeiro; depois os outros, por nome.
        val ordered = remember(setlists) {
            setlists.sortedWith(compareBy<Setlist> { s -> s.eventDate?.takeIf { it >= today } ?: Long.MAX_VALUE }.thenBy { it.name.lowercase() })
        }
        AlertDialog(
            onDismissRequest = { choosingSetlist = false },
            title = { Text("Repertório do ensaio") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { setlistId = null; choosingSetlist = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("Avulso (sem repertório)", modifier = Modifier.fillMaxWidth(), fontWeight = if (setlistId == null) FontWeight.Bold else FontWeight.Normal)
                    }
                    ordered.forEach { s ->
                        TextButton(onClick = { setlistId = s.id; choosingSetlist = false }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                s.name + (s.eventDate?.let { " · " + eventDateText(it, today) } ?: ""),
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (s.id == setlistId) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingSetlist = false }) { Text("Fechar") } },
        )
    }
}
