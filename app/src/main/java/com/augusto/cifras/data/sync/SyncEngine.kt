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

/** Partituras e gravações que faltam baixar ou enviar (esperando o Wi-Fi) e quantas chegaram agora. */
data class SyncOutcome(val pendingFiles: Int, val downloadedFiles: Int)

/**
 * Uma rodada de sincronização. No Drive, cada aparelho grava só o próprio arquivo ("aparelho-<id>.json.gz")
 * e lê o dos outros, então dois aparelhos ao mesmo tempo nunca apagam o que o outro gravou. Os PDFs
 * das partituras não mudam depois de criados e ficam em "score-<id>.pdf"; as gravações de ensaio também não mudam e ficam em
 * "gravacao_<música>_<arquivo>".
 */
class SyncEngine(
    private val drive: DriveClient,
    private val library: SyncLibrary,
    /** Guarda o estado deste aparelho; fora do backup do Android, para outro aparelho não virar "este". */
    private val dir: File,
    private val scoresDir: () -> File,
    /** Gravações, em <pasta>/<id da música>/<arquivo>. */
    private val memosDir: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @Serializable
    private data class Saved(
        val device: String,
        val state: SyncState = SyncState(),
        /** Arquivos dos outros aparelhos já lidos (id no Drive -> md5). */
        val seen: Map<String, String> = emptyMap(),
        /** Gravações que já estiveram aqui e no Drive: se uma some de um lado, foi apagada. */
        val memos: Set<String> = emptySet(),
    )

    private val stateFile get() = File(dir, "estado.json.gz")

    /** Arquivos do Drive na última rodada em que não faltou nada. */
    private var settled: Pair<List<DriveFile>, Set<String>>? = null

    /** [libraryChanged] falso e Drive igual ao da última rodada: não há o que fazer. */
    suspend fun sync(libraryChanged: Boolean, withPdfs: Boolean): SyncOutcome {
        val files = drive.list()
        val memosHere = localMemos().keys
        if (!libraryChanged && files to memosHere == settled) return SyncOutcome(0, 0)
        val saved = load()
        val myName = "$DEVICE_PREFIX${saved.device}$DEVICE_SUFFIX"

        val news = files.filter {
            it.name.startsWith(DEVICE_PREFIX) && it.name != myName && (it.md5Checksum == null || saved.seen[it.id] != it.md5Checksum)
        }
        val peers = news.map { file -> drive.download(file.id) { decode(SyncState.serializer(), it) } }
        if (peers.any { it.version > SyncState.VERSION }) throw SyncVersionException()

        val result = library.reconcile(saved.state, peers)
        val updated = saved.copy(state = result.state, seen = saved.seen + news.mapNotNull { f -> f.md5Checksum?.let { f.id to it } })
        save(updated)
        result.removedScores.filter { it.matches(SyncLibrary.SAFE_ID) }.forEach { File(scoresDir(), "$it.pdf").delete() }

        val bytes = encode(SyncState.serializer(), result.state)
        val mine = files.firstOrNull { it.name == myName }
        if (mine?.md5Checksum != md5(bytes)) drive.upload(myName, mine?.id, bytes.size.toLong()) { bytes.inputStream() }

        val pdfs = syncPdfs(result.state, files, withPdfs)
        // Sem o arquivo deste aparelho, a pasta do Drive foi apagada: nada do que falta lá conta como exclusão.
        val memos = syncMemos(updated.copy(memos = if (mine == null) emptySet() else saved.memos), files, withPdfs)
        return SyncOutcome(pdfs.pendingFiles + memos.pendingFiles, pdfs.downloadedFiles + memos.downloadedFiles)
            .also { settled = (files to memosHere).takeIf { _ -> it.pendingFiles == 0 } }
    }

    private fun localMemos(): Map<String, File> = memosDir.listFiles().orEmpty().filter { it.isDirectory }
        .flatMap { dir -> dir.listFiles().orEmpty().filter { it.isFile && it.length() > 0 }.map { "$MEMO_PREFIX${dir.name}_${it.name}" to it } }
        .filter { (name, _) -> name.matches(MEMO_NAME) }.toMap()

    private fun syncMemos(saved: Saved, files: List<DriveFile>, transfer: Boolean): SyncOutcome {
        val here = localMemos()
        val remote = files.filter { it.name.matches(MEMO_NAME) }.associateBy { it.name }
        val known = saved.memos.toMutableSet()
        var pending = 0
        var downloaded = 0
        try {
            for (name in here.keys + remote.keys + saved.memos) {
                val (songId, fileName) = MEMO_NAME.matchEntire(name)!!.destructured
                val local = here[name]
                val there = remote[name]
                val song = saved.state.records["${SyncLibrary.SONG}:$songId"] ?: continue
                when {
                    // Música excluída: a gravação daqui fica, para o caso de ela voltar da lixeira.
                    !song.alive -> if (there != null && clock() - song.deletedAt > KEEP_DELETED_MS) { drive.delete(there.id); known -= name }
                    local != null && there != null -> known += name
                    local == null && there == null -> known -= name
                    name in known -> { if (there != null) drive.delete(there.id) else local?.delete(); known -= name }
                    // Ainda sendo gravada, ou esperando o Wi-Fi.
                    !transfer || local != null && clock() - local.lastModified() < RECORDING_MS -> pending++
                    local != null -> { drive.upload(name, null, local.length()) { local.inputStream() }; known += name }
                    there != null -> {
                        val target = File(File(memosDir, songId).apply { mkdirs() }, fileName)
                        drive.download(there.id, target)
                        // A lista mostra a data da gravação, que está no nome do arquivo.
                        fileName.removePrefix("memo-").takeWhile { it.isDigit() }.toLongOrNull()?.let(target::setLastModified)
                        known += name
                        downloaded++
                    }
                }
            }
        } finally {
            // Mesmo se a internet cair no meio, o que já foi feito fica anotado.
            save(saved.copy(memos = known))
        }
        return SyncOutcome(pending, downloaded)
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
        private const val MEMO_PREFIX = "gravacao_"
        private val MEMO_NAME = Regex(MEMO_PREFIX + "([A-Za-z0-9-]{1,64})_(memo-[A-Za-z0-9-]{1,40}\\.m4a)")
        private const val RECORDING_MS = 60_000L
        private const val KEEP_DELETED_MS = 30L * 24 * 60 * 60 * 1000
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
