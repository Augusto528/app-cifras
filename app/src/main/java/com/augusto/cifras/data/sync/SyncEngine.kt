package com.augusto.cifras.data.sync

import com.augusto.cifras.domain.sync.SyncState
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class SyncVersionException : Exception("Outro aparelho usa uma versão mais nova do app")

/** Partituras que faltam baixar ou enviar (esperando o Wi-Fi) e quantas chegaram agora. */
data class SyncOutcome(val pendingPdfs: Int, val downloadedPdfs: Int)

/**
 * Uma rodada de sincronização. No Drive, cada aparelho grava só o próprio arquivo ("aparelho-<id>.json.gz")
 * e lê o dos outros, então dois aparelhos ao mesmo tempo nunca apagam o que o outro gravou. Os PDFs
 * das partituras não mudam depois de criados e ficam em "score-<id>.pdf".
 */
class SyncEngine(
    private val drive: DriveClient,
    private val library: SyncLibrary,
    /** Guarda o estado deste aparelho; fora do backup do Android, para outro aparelho não virar "este". */
    private val dir: File,
    private val scoresDir: () -> File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @Serializable
    private data class Saved(
        val device: String,
        val state: SyncState = SyncState(),
        /** Arquivos dos outros aparelhos já lidos (id no Drive -> md5). */
        val seen: Map<String, String> = emptyMap(),
    )

    private val stateFile get() = File(dir, "estado.json.gz")

    /** Arquivos do Drive na última rodada em que não faltou nada. */
    private var settled: List<DriveFile>? = null

    /** [libraryChanged] falso e Drive igual ao da última rodada: não há o que fazer. */
    suspend fun sync(libraryChanged: Boolean, withPdfs: Boolean): SyncOutcome {
        val files = drive.list()
        if (!libraryChanged && files == settled) return SyncOutcome(0, 0)
        val saved = load()
        val myName = "$DEVICE_PREFIX${saved.device}$DEVICE_SUFFIX"

        val news = files.filter {
            it.name.startsWith(DEVICE_PREFIX) && it.name != myName && (it.md5Checksum == null || saved.seen[it.id] != it.md5Checksum)
        }
        val peers = news.map { file -> drive.download(file.id) { decode(SyncState.serializer(), it) } }
        if (peers.any { it.version > SyncState.VERSION }) throw SyncVersionException()

        val result = library.reconcile(saved.state, peers)
        save(saved.copy(state = result.state, seen = saved.seen + news.mapNotNull { f -> f.md5Checksum?.let { f.id to it } }))
        result.removedScores.filter { it.matches(SyncLibrary.SAFE_ID) }.forEach { File(scoresDir(), "$it.pdf").delete() }

        val bytes = encode(SyncState.serializer(), result.state)
        val mine = files.firstOrNull { it.name == myName }
        if (mine?.md5Checksum != md5(bytes)) drive.upload(myName, mine?.id, bytes.size.toLong()) { bytes.inputStream() }

        return syncPdfs(result.state, files, withPdfs).also { settled = files.takeIf { _ -> it.pendingPdfs == 0 } }
    }

    private fun syncPdfs(state: SyncState, files: List<DriveFile>, transfer: Boolean): SyncOutcome {
        val remote = files.filter { it.name.startsWith(PDF_PREFIX) }.associateBy { it.name }
        var pending = 0
        var downloaded = 0
        for ((key, record) in state.records) {
            if (!key.startsWith("${SyncLibrary.SCORE}:")) continue
            val id = key.substringAfter(':')
            if (!id.matches(SyncLibrary.SAFE_ID)) continue
            val name = "$PDF_PREFIX$id.pdf"
            val local = File(scoresDir(), "$id.pdf")
            val there = remote[name]
            when {
                // Excluída há tempo: libera o espaço no Drive.
                !record.alive -> if (there != null && clock() - record.deletedAt > KEEP_DELETED_MS) drive.delete(there.id)
                local.exists() == (there != null) -> Unit
                !transfer -> pending++
                there != null -> { drive.download(there.id, local); downloaded++ }
                else -> drive.upload(name, null, local.length()) { local.inputStream() }
            }
        }
        return SyncOutcome(pending, downloaded)
    }

    private fun load(): Saved =
        // Estado ilegível: começa de novo, juntando com o que está no Drive.
        runCatching { stateFile.inputStream().use { decode(Saved.serializer(), it) } }.getOrNull()
            ?: Saved(UUID.randomUUID().toString()).also(::save)

    private fun save(saved: Saved) {
        dir.mkdirs()
        val partial = File(dir, "estado.parcial")
        partial.writeBytes(encode(Saved.serializer(), saved))
        check(partial.renameTo(stateFile)) { "sem espaço para gravar" }
    }

    private fun <T> encode(serializer: kotlinx.serialization.KSerializer<T>, value: T): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(json.encodeToString(serializer, value).toByteArray()) }
        return out.toByteArray()
    }

    private fun <T> decode(serializer: kotlinx.serialization.KSerializer<T>, input: InputStream): T =
        json.decodeFromString(serializer, GZIPInputStream(input).use { it.readBytes().decodeToString() })

    private fun md5(bytes: ByteArray) = MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        private const val DEVICE_PREFIX = "aparelho-"
        private const val DEVICE_SUFFIX = ".json.gz"
        private const val PDF_PREFIX = "score-"
        private const val KEEP_DELETED_MS = 30L * 24 * 60 * 60 * 1000
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
