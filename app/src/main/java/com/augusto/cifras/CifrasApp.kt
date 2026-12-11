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
    }
}

/** Injeção de dependências manual: um único lugar cria e compartilha as dependências. */
class AppContainer(private val context: Context) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database: AppDatabase by lazy { AppDatabase.build(context) }

    private val roomSongRepository by lazy { RoomSongRepository(database.songDao()) }

    val songRepository: SongRepository get() = roomSongRepository

    val setlistRepository: SetlistRepository by lazy { RoomSetlistRepository(database.setlistDao()) }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }

    val scoreRepository: ScoreRepository by lazy { ScoreRepository(context, database.scoreDao()) }
    val folderRepository: FolderRepository by lazy { FolderRepository(database.folderDao()) }

    val backupRepository: BackupRepository by lazy {
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
        BackupRepository(database, version, scoreRepository, context.cacheDir, folderRepository)
    }

    val deletions: Deletions by lazy {
        Deletions(database, { scoreRepository.folder }, java.io.File(context.filesDir, "scores-trash"), roomSongRepository)
    }

    val autoBackup: AutoBackup by lazy { AutoBackup(context, backupRepository, settingsRepository) }

    /** Tarefas rápidas ao abrir o app, como completar dados de versões antigas. */
    suspend fun runMaintenance() {
        runCatching { roomSongRepository.backfillSearchText() }
        runCatching { deletions.emptyTrash() }
        runCatching { autoBackup.runIfDue() }
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as CifrasApp).container
