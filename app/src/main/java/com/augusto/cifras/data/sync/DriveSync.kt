package com.augusto.cifras.data.sync

import android.content.Intent
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.settings.SettingsRepository
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class DriveSyncStatus(
    val running: Boolean = false,
    /** Problema da última tentativa; nulo = tudo certo. */
    val error: String? = null,
    /** O Google pede autorização de novo. */
    val needsConsent: Boolean = false,
    /** Partituras e gravações esperando o Wi-Fi. */
    val pendingFiles: Int = 0,
)

/**
 * Sincroniza a biblioteca entre os aparelhos pelo Google Drive enquanto o app está aberto: ao abrir,
 * logo depois de cada mudança, de minuto em minuto (para receber o que veio de outro aparelho) e ao sair.
 * Sem internet tudo continua funcionando, e a próxima rodada junta as mudanças.
 */
class DriveSync(
    private val db: AppDatabase,
    private val auth: DriveAuth,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val onFreeNetwork: () -> Boolean,
    newEngine: (DriveClient) -> SyncEngine,
) {
    private var token: String? = null
    private var email: String? = null
    private val drive = DriveClient { token ?: auth.token(email).also { token = it } }
    private val engine = newEngine(drive)
    private val mutex = Mutex()
    private val changed = AtomicBoolean(true)
    private var job: Job? = null

    private val _status = MutableStateFlow(DriveSyncStatus())
    val status: StateFlow<DriveSyncStatus> = _status.asStateFlow()

    /** Aumenta quando chegam arquivos, para as capas das partituras e as gravações aparecerem. */
    private val _arrivals = MutableStateFlow(0)
    val arrivals: StateFlow<Int> = _arrivals.asStateFlow()

    /** App aberto. */
    @OptIn(FlowPreview::class)
    fun open() {
        job?.cancel()
        job = scope.launch {
            settings.driveSync.map { it.enabled }.distinctUntilChanged().collectLatest { enabled ->
                if (!enabled) return@collectLatest
                val edits = db.invalidationTracker.createFlow(*TABLES).onEach { changed.set(true) }.debounce(EDIT_DELAY_MS)
                val timer = flow { while (true) { emit(Unit); delay(POLL_MS) } }
                merge(edits, timer).conflate().collect { sync() }
            }
        }
    }

    /** App saiu da tela: manda o que ainda não foi. */
    fun close() {
        job?.cancel()
        job = null
        changed.set(true)
        scope.launch { sync() }
    }

    fun syncNow() {
        changed.set(true)
        scope.launch { sync(anyNetwork = true) }
    }

    /** Liga a sincronização. Lança [NeedsConsentException] com a tela do Google, se faltar autorizar. */
    suspend fun connect() = withContext(Dispatchers.IO) { start(auth.token(null)) }

    /** Continua [connect] com a resposta da tela do Google. */
    suspend fun finishConsent(data: Intent?) = withContext(Dispatchers.IO) { start(auth.finish(data)) }

    private suspend fun start(newToken: String) {
        mutex.withLock {
            token = newToken
            email = runCatching { drive.accountEmail() }.getOrNull()
            settings.setDriveSync(true, email)
        }
        changed.set(true)
        scope.launch { sync() }
    }

    /** Para de sincronizar neste aparelho. Nada é apagado, nem aqui nem no Drive. */
    suspend fun disconnect() = mutex.withLock {
        settings.setDriveSync(false, null)
        token = null
        email = null
        _status.value = DriveSyncStatus()
    }

    // NonCancellable: fechar o app no meio não pode separar o que foi gravado no banco do estado salvo.
    private suspend fun sync(anyNetwork: Boolean = false) = withContext(NonCancellable + Dispatchers.IO) {
        mutex.withLock {
            val config = settings.driveSync.first()
            if (!config.enabled) return@withLock
            email = config.email
            _status.update { it.copy(running = true) }
            val libraryChanged = changed.getAndSet(false)
            val round: suspend () -> SyncOutcome = { engine.sync(libraryChanged, withPdfs = anyNetwork || onFreeNetwork()) }
            val result = runCatching {
                try {
                    round()
                } catch (e: DriveHttpException) {
                    if (e.code != 401) throw e
                    // Chave vencida: pede outra e tenta mais uma vez.
                    token?.let(auth::forget)
                    token = null
                    round()
                }
            }
            result.onSuccess { done ->
                if (done.downloadedFiles > 0) _arrivals.update { it + 1 }
                settings.recordDriveSync(System.currentTimeMillis())
                _status.value = DriveSyncStatus(pendingFiles = done.pendingFiles)
            }.onFailure { e ->
                changed.set(true)
                _status.update { it.copy(running = false, error = message(e), needsConsent = e is NeedsConsentException) }
            }
        }
    }

    companion object {
        private const val EDIT_DELAY_MS = 4_000L
        private const val POLL_MS = 60_000L
        private val TABLES = arrayOf("songs", "scores", "setlists", "setlist_songs", "folders", "folder_songs", "folder_scores", "library_groups", "rehearsals")

        /** Explicação do problema para a pessoa. */
        fun message(e: Throwable): String = when {
            e is NeedsConsentException -> "O Google pediu para autorizar de novo."
            e is SyncVersionException -> "O outro aparelho usa uma versão mais nova do app. Atualize o app aqui também."
            e is DriveHttpException && ("accessNotConfigured" in e.body || "SERVICE_DISABLED" in e.body) ->
                "A Google Drive API ainda não foi ativada no cadastro do Google."
            e is DriveHttpException && "storageQuotaExceeded" in e.body -> "O Google Drive está cheio."
            e is DriveHttpException -> "O Google Drive respondeu com erro (${e.code}). O app tenta de novo sozinho."
            e is ApiException && e.statusCode == CommonStatusCodes.CANCELED -> "Autorização cancelada."
            e is ApiException && e.statusCode == CommonStatusCodes.NETWORK_ERROR -> OFFLINE
            e is ApiException && (e.statusCode == CommonStatusCodes.DEVELOPER_ERROR || "console" in e.message.orEmpty()) ->
                "O Google ainda não conhece este app. Falta fazer o cadastro (passo a passo da sincronização)."
            e is ApiException -> "O Google não autorizou (código ${e.statusCode})."
            e is IOException -> OFFLINE
            else -> "Não deu para sincronizar agora. O app tenta de novo sozinho."
        }

        private const val OFFLINE = "Sem conexão. O app sincroniza sozinho quando a internet voltar."
    }
}
