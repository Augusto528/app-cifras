package com.augusto.cifras

import com.augusto.cifras.data.repository.Deletions
import com.augusto.cifras.data.backup.AutoBackup
import com.augusto.cifras.data.repository.ScoreRepository
import com.augusto.cifras.data.repository.FolderRepository
import android.app.Application
import android.content.Context
import com.augusto.cifras.data.backup.BackupRepository
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.data.repository.RoomSetlistRepository
import com.augusto.cifras.data.repository.RoomSongRepository
import com.augusto.cifras.domain.repository.SetlistRepository
import com.augusto.cifras.domain.repository.SongRepository
import com.augusto.cifras.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CifrasApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.applicationScope.launch { container.runMaintenance() }
        container.applicationScope.launch {
            container.settingsRepository.settings.map { it.reminder }.distinctUntilChanged()
                .collect { runCatching { com.augusto.cifras.data.reminder.Reminders.schedule(this@CifrasApp, it) } }
        }
    }
}

/** Injeção de dependências manual: um único lugar cria e compartilha as dependências. */
class AppContainer(private val context: Context) {
    val filesDir: java.io.File get() = context.filesDir

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database: AppDatabase by lazy { AppDatabase.build(context) }

    private val roomSongRepository by lazy { RoomSongRepository(database.songDao(), database.historyDao()) }

    val songRepository: SongRepository get() = roomSongRepository

    val setlistRepository: SetlistRepository by lazy { RoomSetlistRepository(database.setlistDao()) }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }

    val scoreRepository: ScoreRepository by lazy { ScoreRepository(context, database.scoreDao()) }
    val folderRepository: FolderRepository by lazy { FolderRepository(database.folderDao()) }
    /** Ensaios do calendário. */
    val rehearsals by lazy { database.rehearsalDao() }
    val groupRepository by lazy { com.augusto.cifras.data.repository.LibraryGroupRepository(database.groupDao()) }

    val backupRepository: BackupRepository by lazy {
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
        BackupRepository(database, version, scoreRepository, context.cacheDir, folderRepository, groupRepository, java.io.File(context.filesDir, "memos"))
    }

    val deletions: Deletions by lazy {
        Deletions(database, { scoreRepository.folder }, java.io.File(context.filesDir, "scores-trash"), roomSongRepository)
    }

    val autoBackup: AutoBackup by lazy { AutoBackup(context, backupRepository, settingsRepository) }

    /** Gravações de trechos (voz ou instrumento) de cada música, em files/memos/<id da música>. */
    val memos by lazy { com.augusto.cifras.data.audio.MemoStore(java.io.File(context.filesDir, "memos")) }

    /** Palco sincronizado pela rede Wi-Fi (um aparelho conduz, os outros seguem). */
    val stageSync by lazy { com.augusto.cifras.data.sync.StageSync(context) }

    /** Busca e baixa as versões novas publicadas no GitHub. */
    val updater by lazy { com.augusto.cifras.data.update.AppUpdater(context, applicationScope) }

    /** Biblioteca igual nos outros aparelhos, pelo Google Drive. */
    val driveSync by lazy {
        com.augusto.cifras.data.sync.DriveSync(
            database, com.augusto.cifras.data.sync.DriveAuth(context), settingsRepository, applicationScope, { updater.onFreeNetwork() },
        ) { drive ->
            com.augusto.cifras.data.sync.SyncEngine(
                drive,
                com.augusto.cifras.data.sync.SyncLibrary(database, backupRepository),
                java.io.File(context.noBackupFilesDir, "sync"),
                { scoreRepository.folder },
                java.io.File(context.filesDir, "memos"),
            )
        }
    }

    /** Tarefas rápidas ao abrir o app, como completar dados de versões antigas. */
    suspend fun runMaintenance() {
        runCatching { roomSongRepository.backfillSearchText() }
        runCatching { roomSongRepository.backfillChordText() }
        runCatching { deletions.emptyTrash() }
        runCatching { autoBackup.runIfDue() }
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as CifrasApp).container
