package com.augusto.cifras.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.augusto.cifras.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Backup automático num arquivo escolhido uma vez pelo seletor do Android (por exemplo, no
 * Google Drive). O app guarda a permissão para esse arquivo e o regrava ao sair do app, no
 * intervalo escolhido. O Drive guarda as versões anteriores do arquivo por um tempo.
 */
class AutoBackup(
    private val context: Context,
    private val backup: BackupRepository,
    private val settings: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()

    /** Guarda o arquivo escolhido e faz o primeiro backup nele. */
    suspend fun setTarget(uri: Uri): Boolean {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        settings.setAutoBackupUri(uri.toString())
        return runNow()
    }

    suspend fun disable() {
        val current = settings.autoBackup.first().uri
        settings.setAutoBackupUri(null)
        current?.let { uri ->
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(uri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
    }

    /** Faz o backup se já passou o intervalo desde o último. */
    suspend fun runIfDue() {
        if (settings.autoBackup.first().isDue(clock())) runNow()
    }

    /** Grava o backup agora. Devolve se deu certo; o erro fica registrado para a tela. */
    suspend fun runNow(): Boolean = mutex.withLock {
        val uri = settings.autoBackup.first().uri?.let(Uri::parse) ?: return false
        val ok = runCatching {
            withContext(Dispatchers.IO) {
                val out = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                    ?: context.contentResolver.openOutputStream(uri, "w")
                    ?: error("sem acesso")
                out.use { backup.exportTo(it) }
            }
        }.isSuccess
        if (ok) {
            settings.recordAutoBackup(clock(), null)
        } else {
            settings.recordAutoBackup(null, "Não foi possível gravar o arquivo. Escolha o arquivo de novo ou verifique a internet.")
        }
        ok
    }

    companion object {
        /** Nome amigável de onde o arquivo está. */
        fun placeOf(uri: String?): String = when {
            uri == null -> ""
            "com.google.android.apps.docs" in uri -> "Google Drive"
            "externalstorage" in uri || "downloads" in uri -> "este tablet"
            else -> "pasta escolhida"
        }
    }
}
