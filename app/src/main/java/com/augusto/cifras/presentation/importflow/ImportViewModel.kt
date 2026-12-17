package com.augusto.cifras.presentation.importflow

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.domain.music.TextNormalizer
import com.augusto.cifras.domain.repository.SongRepository
import com.augusto.cifras.importer.ImportDraft
import com.augusto.cifras.importer.source.SourceRegistry
import com.augusto.cifras.importer.source.UrlMatch
import com.augusto.cifras.importer.text.ChordSheetTextParser
import com.augusto.cifras.importer.text.TextImporter
import com.augusto.cifras.presentation.editor.SongEditorViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class ImportMode { TEXT, LINK }

data class ImportUiState(
    val mode: ImportMode = ImportMode.TEXT,
    val pastedText: String = "",
    val url: String = "",
    val urlMatch: UrlMatch? = null,
    /** Preenchido depois de "Ler cifra": a tela mostra a prévia editável. */
    val draft: ImportDraft? = null,
    val preview: SongContent = SongContent.EMPTY,
    val titleError: String? = null,
    val keyError: String? = null,
    /** Música já existente com o mesmo título e artista; pede confirmação. */
    val duplicate: SongSummary? = null,
    val savedId: String? = null,
    /** Aviso para o usuário quando o texto não pôde ser usado. */
    val inputMessage: String? = null,
    /** Separador da tela inicial escolhido para a música nova. */
    val groupId: String? = null,
    /** Lendo uma foto ou PDF. */
    val scanning: Boolean = false,
)

class ImportViewModel(
    private val songs: SongRepository,
    sharedText: String?,
    /** Pasta aberta na biblioteca ao importar; a música nova vai para ela. */
    private val targetFolderId: String? = null,
    private val folders: com.augusto.cifras.data.repository.FolderRepository? = null,
    private val groupRepo: com.augusto.cifras.data.repository.LibraryGroupRepository? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportUiState())
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    private val library = songs.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Separadores da tela inicial, para escolher onde a música vai aparecer. */
    val groups: StateFlow<List<com.augusto.cifras.domain.model.LibraryGroup>> =
        (groupRepo?.observeAll() ?: kotlinx.coroutines.flow.flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setGroup(id: String?) = _uiState.update { it.copy(groupId = id) }

    fun createGroup(name: String) {
        val repo = groupRepo ?: return
        viewModelScope.launch {
            val id = repo.create(name)
            _uiState.update { it.copy(groupId = id) }
        }
    }

    fun setScanning(on: Boolean) = _uiState.update { it.copy(scanning = on, inputMessage = null) }

    /** Texto lido de uma foto ou PDF da cifra. */
    fun fromScan(text: String?) {
        val clean = text?.trim().orEmpty()
        if (clean.isEmpty()) {
            _uiState.update { it.copy(scanning = false, inputMessage = "Não consegui ler texto nessa imagem. Tente uma foto mais nítida e reta.") }
            return
        }
        _uiState.update { it.copy(scanning = false, mode = ImportMode.TEXT, pastedText = clean, inputMessage = null) }
        readText()
    }

    init {
        if (!sharedText.isNullOrBlank()) receiveShared(sharedText)
    }

    /**
     * Texto vindo do compartilhamento do Android. Um link (com ou sem título junto) abre o
     * modo Link; um texto maior é tratado como cifra e já vai para a prévia.
     */
    private fun receiveShared(text: String) {
        val url = SourceRegistry.findUrl(text)
        if (url != null) {
            // Sites e apps mandam junto com o link só um trecho de prévia da música, não a cifra
            // inteira. Por isso, com um link, o caminho é sempre o modo Link.
            onModeChange(ImportMode.LINK)
            onUrlChange(url)
        } else {
            _uiState.update { it.copy(mode = ImportMode.TEXT, pastedText = text) }
            readText()
        }
    }

    /**
     * Texto vindo da área de transferência. Se for só um link, vai para o modo Link;
     * se for uma cifra, vai direto para a prévia.
     */
    fun paste(text: String?) {
        val clean = text?.trim().orEmpty()
        if (clean.isEmpty()) {
            _uiState.update { it.copy(inputMessage = "A área de transferência está vazia. Copie a cifra primeiro.") }
            return
        }
        val url = SourceRegistry.findUrl(clean)
        if (url != null && clean.lines().count { it.isNotBlank() } <= 3) {
            _uiState.update { it.copy(inputMessage = "Você copiou um link, não a cifra. Abra-o no navegador e copie o texto da música.") }
            onModeChange(ImportMode.LINK)
            onUrlChange(url)
            return
        }
        _uiState.update { it.copy(mode = ImportMode.TEXT, pastedText = clean, inputMessage = null) }
        readText()
    }

    fun onModeChange(mode: ImportMode) = _uiState.update { it.copy(mode = mode) }
    fun onPastedTextChange(v: String) = _uiState.update { it.copy(pastedText = v, inputMessage = null) }

    fun onUrlChange(v: String) {
        val match = SourceRegistry.findUrl(v)?.let(SourceRegistry::match) ?: SourceRegistry.match(v)
        _uiState.update { it.copy(url = v, urlMatch = match) }
    }

    /** Texto colado depois de abrir um link: vira cifra, mantendo título e artista do endereço. */
    fun pasteForLink(text: String?) = paste(text)

    fun readText() {
        val state = _uiState.value
        if (state.pastedText.isBlank()) return
        val fromUrl = state.urlMatch?.draft
        val imported = TextImporter.import(state.pastedText, sourceUrl = fromUrl?.sourceUrl)
        if (ChordSheetTextParser.parse(imported.body).content.isEmpty) {
            _uiState.update {
                it.copy(inputMessage = "Não encontrei acordes nem letra nesse texto. Confira se copiou a cifra inteira.")
            }
            return
        }
        val draft = imported.copy(
            title = imported.title.ifBlank { fromUrl?.title.orEmpty() },
            artist = imported.artist.ifBlank { fromUrl?.artist.orEmpty() },
        )
        setDraft(draft)
    }

    fun backToInput() = _uiState.update { it.copy(draft = null, titleError = null, keyError = null) }

    fun editDraft(block: ImportDraft.() -> ImportDraft) {
        val current = _uiState.value.draft ?: return
        setDraft(current.block())
    }

    private fun setDraft(draft: ImportDraft) {
        _uiState.update {
            it.copy(
                draft = draft,
                preview = ChordSheetTextParser.parse(draft.body).content,
                titleError = null,
                keyError = null,
                inputMessage = null,
            )
        }
    }

    /** Primeiro passo de salvar: confere dados e duplicatas. */
    fun save() {
        val draft = _uiState.value.draft ?: return
        val titleError = if (draft.title.isBlank()) "Informe o título" else null
        val keyError = if (draft.key.isNotBlank() && !SongEditorViewModel.isValidKey(draft.key)) "Use um tom como C, F#, Bb ou Am" else null
        if (titleError != null || keyError != null) {
            _uiState.update { it.copy(titleError = titleError, keyError = keyError) }
            return
        }
        val existing = findDuplicate(draft)
        if (existing != null) {
            _uiState.update { it.copy(duplicate = existing) }
        } else {
            persist(replaceId = null)
        }
    }

    fun dismissDuplicate() = _uiState.update { it.copy(duplicate = null) }
    fun replaceDuplicate() = _uiState.value.duplicate?.let { persist(replaceId = it.id) }
    fun saveAsNew() = persist(replaceId = null)
    /** Guarda como outra versão da música que já existe (aparece em "Versões"). */
    fun saveAsVersion() = _uiState.value.duplicate?.let { persist(replaceId = null, versionOf = it.versionRoot) }

    /**
     * Mesma música já salva: primeiro título e artista iguais; depois o mesmo título quando um
     * dos dois não tem artista, ou quando o artista foi escrito diferente ("Legião" e "Legião Urbana").
     */
    private fun findDuplicate(draft: ImportDraft): SongSummary? = findDuplicateIn(library.value, draft.title, draft.artist)

    private fun persist(replaceId: String?, versionOf: String? = null) {
        val draft = _uiState.value.draft ?: return
        _uiState.update { it.copy(duplicate = null) }
        viewModelScope.launch {
            val now = clock()
            val previous = replaceId?.let { songs.getSong(it) }
            val parsed = ChordSheetTextParser.parse(draft.body)
            val song = Song(
                scoreId = previous?.scoreId,
                audioUri = previous?.audioUri,
                groupId = previous?.groupId ?: _uiState.value.groupId,
                id = previous?.id ?: UUID.randomUUID().toString(),
                title = draft.title.trim(),
                artist = draft.artist.trim(),
                originalKey = draft.key.trim().ifEmpty { parsed.key },
                tuning = draft.tuning.trim().ifEmpty { null },
                capo = draft.capo.coerceIn(0, 12),
                content = parsed.content,
                createdAt = previous?.createdAt ?: now,
                updatedAt = now,
                isFavorite = previous?.isFavorite ?: false,
                transposeSteps = 0,
                scrollSpeed = previous?.scrollSpeed,
                notes = previous?.notes.orEmpty(),
                bpm = previous?.bpm,
                durationSeconds = previous?.durationSeconds,
                lastOpenedAt = previous?.lastOpenedAt,
                listenUrl = draft.listenUrl?.trim()?.ifEmpty { null } ?: previous?.listenUrl,
                playCount = previous?.playCount ?: 0,
                lastPlayedAt = previous?.lastPlayedAt,
                versionGroup = previous?.versionGroup ?: versionOf,
                versionName = previous?.versionName ?: versionOf?.let { "Importada" },
            )
            if (previous != null) songs.saveEdited(song) else songs.save(song)
            if (previous == null && targetFolderId != null) folders?.addSongs(targetFolderId, listOf(song.id))
            _uiState.update { it.copy(savedId = song.id) }
        }
    }
}

/** Música da biblioteca que parece ser a mesma (veja [ImportViewModel.save]). */
fun findDuplicateIn(library: List<SongSummary>, title: String, artist: String): SongSummary? {
    val t = TextNormalizer.normalize(title)
    val a = TextNormalizer.normalize(artist)
    if (t.isEmpty()) return null
    val sameTitle = library.filter { TextNormalizer.normalize(it.title) == t }
    return sameTitle.firstOrNull { TextNormalizer.normalize(it.artist) == a }
        ?: sameTitle.firstOrNull {
            val other = TextNormalizer.normalize(it.artist)
            a.isEmpty() || other.isEmpty() || other.startsWith(a) || a.startsWith(other)
        }
}
