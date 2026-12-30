package com.augusto.cifras.presentation.editor

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.FlowRow
import com.augusto.cifras.presentation.components.isNarrow
import androidx.compose.ui.text.font.FontWeight
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.augusto.cifras.appContainer

private const val BODY_HINT = """[Intro] G  D  Em  C

[Primeira parte]
G              D
Escreva os acordes na linha de cima
Em             C
e a letra na linha de baixo

[Refrão]
..."""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongEditorScreen(
    songId: String?,
    folderId: String? = null,
    onClose: () -> Unit,
    onSaved: (String) -> Unit,
    onDeleted: () -> Unit,
) {
    val container = LocalContext.current.appContainer
    val viewModel: SongEditorViewModel = viewModel(
        key = "editor-$songId",
        factory = viewModelFactory { initializer { SongEditorViewModel(container.songRepository, songId, folderId, container.folderRepository, deletions = container.deletions, drafts = java.io.File(container.filesDir, "rascunhos")) } },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }
    LaunchedEffect(state.deleted) { if (state.deleted) onDeleted() }

    val tryClose = { if (state.hasChanges) confirmDiscard = true else onClose() }
    BackHandler(enabled = state.hasChanges) { confirmDiscard = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "Nova música" else "Editar música", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = tryClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (!state.isNew && !state.notFound) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Excluir música")
                        }
                    }
                    TextButton(onClick = viewModel::save, enabled = !state.isSaving && !state.notFound) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Text("Salvar", modifier = Modifier.padding(start = 4.dp))
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.padding(32.dp))
                state.notFound -> Text("Esta música não existe mais.", Modifier.padding(32.dp))
                else -> EditorForm(state, viewModel)
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Descartar alterações?") },
            text = { Text("As mudanças feitas nesta música não foram salvas.") },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; viewModel.discard(onClose) }) { Text("Descartar") }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Continuar editando") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir música?") },
            text = { Text("\"${state.title}\" será removida da biblioteca. Ela fica 30 dias na lixeira, nas Configurações.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.delete() }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun EditorForm(state: SongEditorUiState, viewModel: SongEditorViewModel) {
    Column(
        Modifier
            .widthIn(max = 1000.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.recovered) Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Recuperamos o que você escreveu e não tinha salvado.", Modifier.weight(1f).padding(vertical = 12.dp))
                TextButton(onClick = viewModel::dropRecovered) { Text("Descartar") }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = if (isNarrow()) 1 else 2) {
            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::onTitleChange,
                label = { Text("Título *") },
                isError = state.titleError != null,
                supportingText = state.titleError?.let { msg -> @Composable { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = state.artist,
                onValueChange = viewModel::onArtistChange,
                label = { Text("Artista") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = state.originalKey,
                onValueChange = viewModel::onKeyChange,
                label = { Text(if (isNarrow()) "Tom" else "Tom original") },
                placeholder = { Text("Ex.: G, Am, F#") },
                isError = state.keyError != null,
                supportingText = state.keyError?.let { msg -> @Composable { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = state.capo,
                onValueChange = viewModel::onCapoChange,
                label = { Text(if (isNarrow()) "Capo" else "Capotraste (casa)") },
                isError = state.capoError != null,
                supportingText = state.capoError?.let { msg -> @Composable { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = state.tuning,
                onValueChange = viewModel::onTuningChange,
                label = { Text("Afinação") },
                placeholder = { Text("Padrão") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1.4f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = state.bpm,
                onValueChange = viewModel::onBpmChange,
                label = { Text("BPM") },
                placeholder = { Text("Ex.: 90") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = state.duration,
                onValueChange = viewModel::onDurationChange,
                label = { Text("Duração") },
                placeholder = { Text("Ex.: 3:30") },
                supportingText = { Text("Com a duração, a rolagem ajusta a velocidade sozinha") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = state.listenUrl,
            onValueChange = viewModel::onListenUrlChange,
            label = { Text("Link para ouvir") },
            placeholder = { Text("Ex.: link do YouTube") },
            supportingText = { Text("Com link e internet, aparece o botão \"Ouvir\" na música.") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.notes,
            onValueChange = viewModel::onNotesChange,
            label = { Text("Anotações") },
            placeholder = { Text("Ex.: repetir o refrão 2x, entrada no 4") },
            minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Cifra: acordes na linha de cima e letra na de baixo. Use [Intro], [Refrão], [Solo] etc. para as seções.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = state.body,
            onValueChange = viewModel::onBodyChange,
            placeholder = { Text(BODY_HINT, fontFamily = FontFamily.Monospace) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp),
        )
    }
}
