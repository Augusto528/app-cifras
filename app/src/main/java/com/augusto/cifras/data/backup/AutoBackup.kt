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

    /** Faz o backup se já passou o intervalo desde o último, e a cópia diária no tablet. */
    suspend fun runIfDue() {
        if (settings.autoBackup.first().isDue(clock())) runNow()
        saveLocalCopyIfDue()
    }

    private val localDir = java.io.File(context.filesDir, "backups")

    /** Cópias guardadas no próprio tablet, a mais nova primeiro. */
    fun localCopies(): List<java.io.File> =
        localDir.listFiles { f -> f.name.startsWith("backup-") && f.name.endsWith(".zip") }
            .orEmpty().sortedByDescending { it.name }

    /** Uma cópia por dia dentro do app, guardando as [LOCAL_KEEP] mais novas (independe do Drive). */
    suspend fun saveLocalCopyIfDue() = mutex.withLock {
        val now = clock()
        val newest = localCopies().firstOrNull()
        if (newest != null && now - newest.lastModified() < LOCAL_INTERVAL) return@withLock
        runCatching {
            withContext(Dispatchers.IO) {
                localDir.mkdirs()
                val tmp = java.io.File(localDir, "parcial.tmp")
                tmp.outputStream().use { backup.exportTo(it) }
                // Nome pela data e hora, que ordena do mais antigo para o mais novo.
                val name = java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.ROOT).format(java.util.Date(now))
                tmp.renameTo(java.io.File(localDir, "backup-$name.zip"))
                localCopies().drop(LOCAL_KEEP).forEach { it.delete() }
            }
        }
    }

    /** Grava o backup agora. Devolve se deu certo; o erro fica registrado para a tela. */
    suspend fun runNow(): Boolean = mutex.withLock {
        val uri = settings.autoBackup.first().uri?.let(Uri::parse) ?: return false
        val ok = runCatching {
            withContext(Dispatchers.IO) {
                // Abrir o destino apaga o backup anterior; por isso o novo fica pronto antes.
                val ready = java.io.File(context.cacheDir, "backup-automatico.zip")
                try {
                    ready.outputStream().use { backup.exportTo(it) }
                    val out = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: context.contentResolver.openOutputStream(uri, "w")
                        ?: error("sem acesso")
                    out.use { o -> ready.inputStream().use { it.copyTo(o) } }
                } finally {
                    ready.delete()
                }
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
        const val LOCAL_KEEP = 5
        private const val LOCAL_INTERVAL = 20L * 60 * 60 * 1000

        /** Nome amigável de onde o arquivo está. */
        fun placeOf(uri: String?): String = when {
            uri == null -> ""
            "com.google.android.apps.docs" in uri -> "Google Drive"
            "externalstorage" in uri || "downloads" in uri -> "este tablet"
            else -> "pasta escolhida"
        }
    }
}
