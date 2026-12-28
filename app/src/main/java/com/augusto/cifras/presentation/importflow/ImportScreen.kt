package com.augusto.cifras.presentation.importflow

import androidx.compose.foundation.layout.FlowRow
import com.augusto.cifras.presentation.components.isNarrow
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.augusto.cifras.appContainer
import com.augusto.cifras.importer.ImportDraft
import com.augusto.cifras.domain.music.capitalizeFirst
import com.augusto.cifras.importer.source.CifraClubSource
import androidx.compose.material.icons.filled.Search
import com.augusto.cifras.presentation.components.ChordSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    sharedText: String?,
    folderId: String? = null,
    onBack: () -> Unit,
    onBrowse: (String) -> Unit,
    onSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val container = context.appContainer
    val viewModel: ImportViewModel = viewModel(
        key = "import-${sharedText.hashCode()}",
        factory = viewModelFactory { initializer { ImportViewModel(container.songRepository, sharedText, folderId, container.folderRepository, container.groupRepository) } },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val narrow = isNarrow()

    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val review = state.reviewIndex
                    val reviewable = state.links.filter { it.status != LinkStatus.FAILED }
                    Text(
                        when {
                            review != null -> (if (narrow) "" else "Revisar ") + "${reviewable.indexOf(state.links[review]) + 1} de ${reviewable.size}"
                            state.draft != null -> if (narrow) "Revisar" else "Revisar antes de salvar"
                            state.batchActive -> "Importar links"
                            else -> "Importar cifra"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (state.draft != null || state.batchActive) viewModel.backToInput() else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (state.draft != null && state.reviewIndex != null) {
                        TextButton(onClick = viewModel::skipCurrent) { Text("Pular") }
                        TextButton(onClick = viewModel::save) {
                            if (!narrow) Icon(Icons.Filled.Check, contentDescription = null)
                            Text("Salvar", modifier = Modifier.padding(start = 4.dp))
                        }
                        TextButton(onClick = viewModel::saveAll) { Text(if (narrow) "Todas" else "Salvar todas") }
                    } else if (state.draft != null) {
                        TextButton(onClick = viewModel::save) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                            Text(if (narrow) "Salvar" else "Salvar na biblioteca", modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
        ) {
            state.nextToFetch?.let { LinkFetcher(it, viewModel::onLinkFetched) }
            val draft = state.draft
            if (draft == null && state.batchActive) {
                BatchStatus(state, onFinish = onBack)
            } else if (draft == null) {
                InputStep(
                    state, viewModel,
                    readClipboard = { readClipboard(context) },
                    onBrowse = onBrowse,
                )
            } else {
                PreviewStep(state, draft, viewModel)
            }
        }
    }

    state.duplicate?.let { existing ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDuplicate,
            title = { Text("Essa música já existe") },
            text = {
                Text(
                    "Já existe \"${existing.title}\"" +
                        (if (existing.artist.isNotBlank()) " de ${existing.artist}" else "") +
                        " na biblioteca. Substituir a cifra salva, guardar esta como outra versão da mesma música, ou salvar separada?"
                )
            },
            confirmButton = { TextButton(onClick = viewModel::replaceDuplicate) { Text("Substituir") } },
            dismissButton = {
                Row {
                    TextButton(onClick = viewModel::dismissDuplicate) { Text("Cancelar") }
                    TextButton(onClick = viewModel::saveAsNew) { Text("Separada") }
                    TextButton(onClick = viewModel::saveAsVersion) { Text("Como versão") }
                }
            },
        )
    }
}

@Composable
private fun InputStep(
    state: ImportUiState,
    viewModel: ImportViewModel,
    readClipboard: () -> String?,
    onBrowse: (String) -> Unit,
) {
    Column(
        Modifier
            .widthIn(max = 1000.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.mode == ImportMode.TEXT,
                onClick = { viewModel.onModeChange(ImportMode.TEXT) },
                label = { Text("Colar texto") },
            )
            FilterChip(
                selected = state.mode == ImportMode.LINK,
                onClick = { viewModel.onModeChange(ImportMode.LINK) },
                label = { Text("Links de sites") },
            )
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Buscar no Cifra Club", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Abre o site aqui dentro. Encontre a música e toque em \"Importar esta cifra\".",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Button(onClick = {
                    val url = state.urlMatch?.takeIf { it.source == CifraClubSource }?.url ?: CIFRA_CLUB_HOME
                    onBrowse(url)
                }) {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Text("Buscar", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }

        state.inputMessage?.let { msg ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(msg, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }

        when (state.mode) {
            ImportMode.TEXT -> {
                Text(
                    "Cole a cifra inteira, com título e artista nas primeiras linhas se tiver. O app separa acordes, letra, " +
                        "seções e tom, e mostra uma prévia para você conferir antes de salvar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { viewModel.paste(readClipboard()) }) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = null)
                        Text("Colar da área de transferência", modifier = Modifier.padding(start = 6.dp))
                    }
                    Button(onClick = viewModel::readText, enabled = state.pastedText.isNotBlank()) {
                        Text("Ler cifra")
                    }
                }
                Text(
                    "Ou leia de uma foto ou de um PDF (o texto é reconhecido no aparelho, sem internet). Confira os acordes na prévia.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ScanButtons(state.scanning, onStart = { viewModel.setScanning(true) }, onText = viewModel::fromScan)
                OutlinedTextField(
                    value = state.pastedText,
                    onValueChange = viewModel::onPastedTextChange,
                    placeholder = { Text("Cole aqui a cifra", fontFamily = FontFamily.Monospace) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 360.dp),
                )
            }

            ImportMode.LINK -> LinkInput(state, viewModel, readClipboard)
        }
    }
}

@Composable
private fun PreviewStep(state: ImportUiState, draft: ImportDraft, viewModel: ImportViewModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 900.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                DraftForm(state, draft, viewModel, Modifier.weight(1f))
                PreviewPane(state, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                DraftForm(state, draft, viewModel, Modifier.fillMaxWidth(), scrollable = false)
                PreviewPane(state, Modifier.fillMaxWidth(), scrollable = false)
            }
        }
    }
}

@Composable
private fun DraftForm(
    state: ImportUiState,
    draft: ImportDraft,
    viewModel: ImportViewModel,
    modifier: Modifier,
    scrollable: Boolean = true,
) {
    Column(
        modifier
            .then(if (scrollable) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = if (isNarrow()) 1 else 2) {
            OutlinedTextField(
                value = draft.title,
                onValueChange = { v -> viewModel.editDraft { copy(title = v.capitalizeFirst()) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                label = { Text("Título *") },
                isError = state.titleError != null,
                supportingText = state.titleError?.let { msg -> @Composable { Text(msg) } },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = draft.artist,
                onValueChange = { v -> viewModel.editDraft { copy(artist = v.capitalizeFirst()) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                label = { Text("Artista") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = draft.key,
                onValueChange = { v -> viewModel.editDraft { copy(key = v.capitalizeFirst()) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                label = { Text("Tom") },
                isError = state.keyError != null,
                supportingText = state.keyError?.let { msg -> @Composable { Text(msg) } },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = if (draft.capo > 0) draft.capo.toString() else "",
                onValueChange = { v -> viewModel.editDraft { copy(capo = v.filter(Char::isDigit).take(2).toIntOrNull() ?: 0) } },
                label = { Text(if (isNarrow()) "Capo" else "Capotraste") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = draft.tuning,
                onValueChange = { v -> viewModel.editDraft { copy(tuning = v.capitalizeFirst()) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                label = { Text("Afinação") },
                placeholder = { Text("Padrão") },
                singleLine = true,
                modifier = Modifier.weight(1.3f),
            )
        }
        val groups by viewModel.groups.collectAsStateWithLifecycle()
        com.augusto.cifras.presentation.library.GroupPicker(
            groups = groups,
            selected = state.groupId,
            onSelect = viewModel::setGroup,
            onCreate = viewModel::createGroup,
        )
        OutlinedTextField(
            value = draft.listenUrl.orEmpty(),
            onValueChange = { v -> viewModel.editDraft { copy(listenUrl = v.trim().ifEmpty { null }) } },
            label = { Text("Link para ouvir (opcional)") },
            placeholder = { Text("Ex.: link do YouTube") },
            supportingText = { Text("Com link e internet, aparece o botão \"Ouvir\" na música.") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.body,
            onValueChange = { v -> viewModel.editDraft { copy(body = v) } },
            label = { Text("Cifra") },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp),
        )
    }
}

@Composable
private fun PreviewPane(state: ImportUiState, modifier: Modifier, scrollable: Boolean = true) {
    val narrow = isNarrow()
    Column(
        modifier
            .then(if (scrollable) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier)
            .padding(16.dp)
    ) {
        Text("Prévia", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                .then(if (narrow) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                .padding(16.dp)
        ) {
            if (state.preview.isEmpty) {
                Text("Nada para mostrar ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                ChordSheet(state.preview, fontSize = 16f, wrap = narrow)
            }
        }
    }
}

private fun readClipboard(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}
