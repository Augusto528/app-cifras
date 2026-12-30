package com.augusto.cifras.presentation.editor

import com.augusto.cifras.data.repository.Deletions
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.domain.music.Note
import com.augusto.cifras.domain.music.capitalizeFirst
import com.augusto.cifras.domain.music.formatDuration
import com.augusto.cifras.domain.music.parseDuration
import com.augusto.cifras.domain.repository.SongRepository
import com.augusto.cifras.importer.text.ChordSheetFormatter
import com.augusto.cifras.importer.text.ChordSheetTextParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class SongEditorUiState(
    val isLoading: Boolean = true,
    val isNew: Boolean = true,
    val title: String = "",
    val artist: String = "",
    val originalKey: String = "",
    val capo: String = "",
    val tuning: String = "",
    val body: String = "",
    val notes: String = "",
    val bpm: String = "",
    /** "3:30" ou segundos. */
    val duration: String = "",
    val listenUrl: String = "",
    val titleError: String? = null,
    val keyError: String? = null,
    val capoError: String? = null,
    val hasChanges: Boolean = false,
    /** Veio do rascunho de uma edição que não chegou a ser salva. */
    val recovered: Boolean = false,
    val isSaving: Boolean = false,
    /** Id da música depois de salva: a tela deve fechar. */
    val savedId: String? = null,
    /** Verdadeiro depois de excluir. */
    val deleted: Boolean = false,
    val notFound: Boolean = false,
)

class SongEditorViewModel(
    private val repository: SongRepository,
    private val songId: String?,
    /** Pasta aberta na biblioteca; a música nova vai para ela. */
    private val newFolderId: String? = null,
    private val folders: com.augusto.cifras.data.repository.FolderRepository? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val deletions: Deletions? = null,
    /** Pasta dos rascunhos, para não perder o texto se o app fechar no meio da edição. */
    private val drafts: File? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SongEditorUiState())
    val uiState: StateFlow<SongEditorUiState> = _uiState.asStateFlow()

    private var original: Song? = null

    private val draft = drafts?.let { File(it, "${songId ?: "nova"}.json") }

    /** Gravar e apagar o rascunho, um de cada vez: uma gravação atrasada não traz de volta o que foi descartado. */
    private val draftLock = Mutex()

    /** Grava o rascunho enquanto a pessoa escreve, no máximo uma vez por segundo. */
    private val draftJob = viewModelScope.launch {
        if (drafts != null && draft != null) uiState.filter { it.hasChanges }.conflate().collect {
            withContext(Dispatchers.IO) {
                draftLock.withLock {
                    // O estado de agora: o rascunho pode ter sido descartado durante a espera.
                    val state = uiState.value
                    if (state.hasChanges) runCatching {
                        drafts.mkdirs()
                        val partial = File(drafts, "${draft.name}.parcial")
                        partial.writeText(json.encodeToString(state))
                        partial.renameTo(draft)
                    }
                }
            }
            delay(1_000)
        }
    }

    init {
        load(useDraft = true)
    }

    private suspend fun readDraft(): SongEditorUiState? = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<SongEditorUiState>(draft!!.readText()) }.getOrNull()
            ?.copy(isLoading = false, isSaving = false, titleError = null, keyError = null, capoError = null, hasChanges = true, recovered = true)
    }

    private suspend fun clearDraft() {
        draftJob.cancelAndJoin()
        withContext(Dispatchers.IO) { draft?.delete() }
    }

    /** Fecha sem salvar. */
    fun discard(then: () -> Unit) {
        viewModelScope.launch { clearDraft(); then() }
    }

    /** Deixa de lado o rascunho recuperado e volta ao que está salvo. */
    fun dropRecovered() = load(useDraft = false)

    private fun load(useDraft: Boolean) {
        viewModelScope.launch {
            val recovered = if (useDraft) readDraft() else null
            if (songId == null) {
                _uiState.value = recovered ?: SongEditorUiState(isLoading = false, isNew = true)
            } else {
                val song = repository.getSong(songId)
                original = song
                _uiState.value = if (song == null) {
                    SongEditorUiState(isLoading = false, notFound = true)
                } else {
                    recovered ?: SongEditorUiState(
                        isLoading = false,
                        isNew = false,
                        title = song.title,
                        artist = song.artist,
                        originalKey = song.originalKey.orEmpty(),
                        capo = if (song.capo > 0) song.capo.toString() else "",
                        tuning = song.tuning.orEmpty(),
                        body = ChordSheetFormatter.format(song.content),
                        notes = song.notes,
                        bpm = song.bpm?.toString().orEmpty(),
                        duration = song.durationSeconds?.let(::formatDuration).orEmpty(),
                        listenUrl = song.listenUrl.orEmpty(),
                    )
                }
            }
            if (!useDraft) withContext(Dispatchers.IO) {
                draftLock.withLock { if (!uiState.value.hasChanges) draft?.delete() }
            }
        }
    }

    fun onTitleChange(v: String) = edit { copy(title = v.capitalizeFirst(), titleError = null) }
    fun onArtistChange(v: String) = edit { copy(artist = v.capitalizeFirst()) }
    fun onKeyChange(v: String) = edit { copy(originalKey = v.capitalizeFirst(), keyError = null) }
    fun onCapoChange(v: String) = edit { copy(capo = v.filter(Char::isDigit).take(2), capoError = null) }
    fun onTuningChange(v: String) = edit { copy(tuning = v.capitalizeFirst()) }
    fun onBodyChange(v: String) = edit { copy(body = v) }
    fun onNotesChange(v: String) = edit { copy(notes = v.capitalizeFirst()) }
    fun onBpmChange(v: String) = edit { copy(bpm = v.filter(Char::isDigit).take(3)) }
    fun onListenUrlChange(v: String) = edit { copy(listenUrl = v.trim()) }
    fun onDurationChange(v: String) = edit { copy(duration = v.filter { it.isDigit() || it == ':' }.take(6)) }

    private inline fun edit(crossinline block: SongEditorUiState.() -> SongEditorUiState) {
        _uiState.update { it.block().copy(hasChanges = true) }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return

        val parsed = ChordSheetTextParser.parse(state.body)
        val key = state.originalKey.trim().ifEmpty { parsed.key.orEmpty() }
        val capo = state.capo.toIntOrNull() ?: parsed.capo ?: 0

        val titleError = if (state.title.isBlank()) "Informe o título" else null
        val keyError = if (key.isNotEmpty() && !isValidKey(key)) "Use um tom como C, F#, Bb ou Am" else null
        val capoError = if (capo !in 0..12) "Use um valor de 0 a 12" else null
        if (titleError != null || keyError != null || capoError != null) {
            _uiState.update { it.copy(titleError = titleError, keyError = keyError, capoError = capoError) }
            return
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val now = clock()
            val base = original
            val song = Song(
                id = base?.id ?: UUID.randomUUID().toString(),
                title = state.title.trim(),
                artist = state.artist.trim(),
                originalKey = key.ifEmpty { null },
                tuning = state.tuning.trim().ifEmpty { parsed.tuning },
                capo = capo,
                content = parsed.content,
                createdAt = base?.createdAt ?: now,
                updatedAt = now,
                isFavorite = base?.isFavorite ?: false,
                transposeSteps = base?.transposeSteps ?: 0,
                scrollSpeed = base?.scrollSpeed,
                notes = state.notes.trim(),
                ink = base?.ink ?: com.augusto.cifras.domain.model.SongInk.EMPTY,
                bpm = state.bpm.toIntOrNull()?.takeIf { it in 20..300 },
                durationSeconds = parseDuration(state.duration),
                playCapo = base?.playCapo,
                lastOpenedAt = base?.lastOpenedAt,
                listenUrl = state.listenUrl.ifBlank { null },
                playCount = base?.playCount ?: 0,
                lastPlayedAt = base?.lastPlayedAt,
                versionGroup = base?.versionGroup,
                versionName = base?.versionName,
                scoreId = base?.scoreId,
                audioUri = base?.audioUri,
                groupId = base?.groupId,
                studyStatus = base?.studyStatus,
            )
            if (base == null) repository.save(song) else repository.saveEdited(song)
            // Música nova criada com uma pasta aberta: entra nela também.
            if (base == null && newFolderId != null) folders?.addSongs(newFolderId, listOf(song.id))
            clearDraft()
            _uiState.update { it.copy(isSaving = false, hasChanges = false, savedId = song.id) }
        }
    }

    fun delete() {
        val id = original?.id ?: return
        viewModelScope.launch {
            deletions?.deleteSong(id) ?: repository.delete(id)
            clearDraft()
            _uiState.update { it.copy(hasChanges = false, deleted = true) }
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Tom: uma nota, opcionalmente seguida de "m" (menor). */
        fun isValidKey(key: String): Boolean {
            val k = key.trim()
            val note = if (k.endsWith("m") && k.length > 1) k.dropLast(1) else k
            return Note.parse(note) != null
        }
    }
}
