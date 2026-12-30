package com.augusto.cifras.data.backup

import com.augusto.cifras.domain.backup.BackupItemKey
import com.augusto.cifras.data.entity.FolderScoreEntity
import com.augusto.cifras.data.entity.FolderSongEntity
import com.augusto.cifras.data.repository.FolderRepository
import com.augusto.cifras.domain.model.Folder
import com.augusto.cifras.domain.backup.BackupFolder
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.augusto.cifras.data.repository.ScoreRepository
import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.backup.BackupScore
import androidx.room.withTransaction
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.data.entity.SetlistEntity
import com.augusto.cifras.data.entity.SetlistSongEntity
import com.augusto.cifras.data.entity.SongEntity
import com.augusto.cifras.data.repository.SongContentJson
import com.augusto.cifras.data.repository.toDomain
import com.augusto.cifras.data.repository.toEntity
import com.augusto.cifras.domain.backup.BackupFile
import com.augusto.cifras.domain.backup.BackupPlanner
import com.augusto.cifras.domain.backup.BackupSetlist
import com.augusto.cifras.domain.backup.BackupRehearsal
import com.augusto.cifras.data.entity.RehearsalEntity
import com.augusto.cifras.domain.backup.BackupSong
import com.augusto.cifras.domain.backup.ConflictStrategy
import com.augusto.cifras.domain.backup.ExistingSong
import com.augusto.cifras.domain.backup.RestorePlan
import com.augusto.cifras.domain.model.Song
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.UUID

class BackupException(message: String) : Exception(message)

data class RestoreResult(
    val added: Int,
    val replaced: Int,
    val skipped: Int,
    val setlists: Int,
)

/** Exporta e restaura a biblioteca inteira em um arquivo JSON. */
class BackupRepository(
    private val db: AppDatabase,
    private val appVersion: String?,
    private val scores: ScoreRepository,
    private val cacheDir: File,
    private val folders: FolderRepository? = null,
    private val groups: com.augusto.cifras.data.repository.LibraryGroupRepository? = null,
    /** Gravações de cada música (files/memos/<id>/), que vão junto no backup completo. */
    private val memoDir: File? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** PDFs do último backup lido, extraídos para uma pasta temporária até a restauração. */
    private val restoreDir: File get() = File(cacheDir, "restore-scores")
    private var lastRead: BackupFile? = null

    /**
     * Grava o backup como .zip: backup.json com músicas, repertórios e partituras, e os PDFs
     * das partituras em scores/.
     */
    suspend fun exportTo(out: OutputStream, onlySetlist: String? = null) {
        val text = export(onlySetlist)
        val wanted = onlySetlist?.let { id -> db.setlistDao().getEntriesOf(id).mapNotNull { it.scoreId }.toSet() }
        val all = scores.getAll().filter { wanted == null || it.id in wanted }
        withContext(Dispatchers.IO) {
            ZipOutputStream(out.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(text.toByteArray())
                zip.closeEntry()
                // Gravações de trechos de cada música (só no backup completo).
                val memoRoot = memoDir
                if (onlySetlist == null && memoRoot != null && memoRoot.isDirectory) {
                    memoRoot.listFiles().orEmpty().filter { it.isDirectory }.forEach { dir ->
                        dir.listFiles().orEmpty().filter { it.isFile }.forEach { f ->
                            zip.putNextEntry(ZipEntry("memos/${dir.name}/${f.name}"))
                            f.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
                for (score in all) {
                    val file = scores.fileOf(score)
                    if (!file.exists()) continue
                    zip.putNextEntry(ZipEntry("scores/${score.id}.pdf"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    /** Lê um backup .zip (novo) ou .json (antigo). */
    suspend fun read(input: InputStream): BackupFile = withContext(Dispatchers.IO) {
        val buffered = input.buffered()
        buffered.mark(4)
        val head = ByteArray(2)
        val n = buffered.read(head)
        buffered.reset()
        val text: String
        restoreDir.deleteRecursively()
        if (n == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()) {
            var json: String? = null
            restoreDir.mkdirs()
            ZipInputStream(buffered).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    when {
                        entry.name == "backup.json" -> json = zip.readBytes().decodeToString()
                        entry.name.startsWith("scores/") && entry.name.endsWith(".pdf") -> {
                            val name = entry.name.removePrefix("scores/")
                            // Só nomes simples: nada de caminhos para fora da pasta.
                            if (name.matches(Regex("[A-Za-z0-9-]+\\.pdf"))) {
                                File(restoreDir, name).outputStream().use { zip.copyTo(it) }
                            }
                        }
                        entry.name.startsWith("memos/") -> {
                            val parts = entry.name.removePrefix("memos/").split('/')
                            // Só "<id>/<arquivo>" com nomes simples: nada de caminhos para fora da pasta.
                            if (parts.size == 2 && parts[0].matches(Regex("[A-Za-z0-9-]{1,64}")) &&
                                parts[1].matches(Regex("[A-Za-z0-9._-]{1,80}"))
                            ) {
                                val dir = File(File(restoreDir, "memos"), parts[0]).apply { mkdirs() }
                                File(dir, parts[1]).outputStream().use { zip.copyTo(it) }
                            }
                        }
                    }
                }
            }
            text = json ?: throw BackupException("Este arquivo não é um backup do app de cifras.")
        } else {
            text = buffered.readBytes().decodeToString()
        }
        parse(text).also { lastRead = it }
    }
    private val json = Json(from = SongContentJson.json) {
        prettyPrint = true
        encodeDefaults = true
    }

    /**
     * Backup em texto. Com [onlySetlist], só aquele repertório e o que ele usa, para mandar a
     * outra pessoa: sem pastas e com cada música como principal (as outras versões não vão).
     */
    suspend fun export(onlySetlist: String? = null): String =
        json.encodeToString(BackupFile.serializer(), snapshot(onlySetlist))

    /** Tudo o que está na biblioteca, no formato do backup (também usado pela sincronização). */
    suspend fun snapshot(onlySetlist: String? = null): BackupFile {
        val sharedEntries = onlySetlist?.let { db.setlistDao().getEntriesOf(it) }
        val songIds = sharedEntries?.mapNotNull { it.songId }?.toSet()
        val scoreIds = sharedEntries?.mapNotNull { it.scoreId }?.toSet()
        val songs = db.songDao().getAll().filter { songIds == null || it.id in songIds }
        val setlists = db.setlistDao().getAll().filter { onlySetlist == null || it.id == onlySetlist }
        val entries = db.setlistDao().getAllEntries().groupBy { it.setlistId }
        val rehearsals = db.rehearsalDao().getAll()
        val rehearsalsOf = rehearsals.groupBy { it.setlistId }
        val songFolders = if (onlySetlist == null) db.folderDao().getSongLinks().groupBy({ it.songId }, { it.folderId }) else emptyMap()
        val scoreFolders = if (onlySetlist == null) db.folderDao().getScoreLinks().groupBy({ it.scoreId }, { it.folderId }) else emptyMap()
        return BackupFile(
            exportedAt = clock(),
            appVersion = appVersion,
            songs = songs.map { e ->
                val b = e.toDomain().toBackup(songFolders[e.id].orEmpty())
                if (onlySetlist == null) b
                else b.copy(versionGroup = null, versionName = null, groupId = null, audioUri = null, studyStatus = null)
            },
            setlists = setlists.map { s ->
                BackupSetlist(
                    id = s.id,
                    name = s.name,
                    createdAt = s.createdAt,
                    updatedAt = s.updatedAt,
                    songIds = entries[s.id].orEmpty().sortedBy { it.position }.mapNotNull { it.songId },
                    items = entries[s.id].orEmpty().sortedBy { it.position }.mapNotNull { it.backupItem() },
                    itemKeys = entries[s.id].orEmpty().sortedBy { it.position }
                        .filter { it.backupItem() != null }
                        .map { e ->
                            if (e.transposeSteps == null && e.playCapo == null && e.note == null && e.color == null && e.collapsed.isNullOrBlank()) null
                            else BackupItemKey(e.transposeSteps, e.playCapo, e.note, e.color, com.augusto.cifras.domain.model.SectionFolding.decode(e.collapsed).sorted())
                        },
                    eventDate = s.eventDate,
                    rehearsals = rehearsalsOf[s.id].orEmpty().map { BackupRehearsal(it.id, it.day, it.title) },
                )
            },
            rehearsals = if (onlySetlist != null) emptyList()
            else rehearsals.filter { it.setlistId == null }.map { BackupRehearsal(it.id, it.day, it.title) },
            scores = scores.getAll().filter { scoreIds == null || it.id in scoreIds }.map {
                BackupScore(
                    it.id, it.title, it.artist, it.pageCount, it.createdAt, it.updatedAt, it.ink,
                    folderIds = scoreFolders[it.id].orEmpty(),
                    cropMargins = it.cropMargins,
                    isFavorite = it.isFavorite,
                    playCount = it.playCount,
                    lastPlayedAt = it.lastPlayedAt,
                    groupId = if (onlySetlist != null) null else it.groupId,
                    pageOrder = it.pageOrder,
                    markers = it.markers,
                )
            },
            folders = if (onlySetlist != null) emptyList() else folders?.getAll().orEmpty().map { BackupFolder(it.id, it.name, it.parentId, it.createdAt, it.color, it.position) },
            groups = if (onlySetlist != null) emptyList() else groups?.getAll().orEmpty().map {
                com.augusto.cifras.domain.backup.BackupGroup(it.id, it.name, it.position, it.collapsed)
            },
        )
    }

    fun parse(text: String): BackupFile {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: SerializationException) {
            throw BackupException("Este arquivo não é um backup do app de cifras.")
        } catch (e: IllegalArgumentException) {
            throw BackupException("Este arquivo não é um backup do app de cifras.")
        }
        if (file.format != BackupFile.FORMAT) throw BackupException("Este arquivo não é um backup do app de cifras.")
        if (file.formatVersion > BackupFile.CURRENT_VERSION) {
            throw BackupException("Este backup foi feito por uma versão mais nova do app. Atualize o app para restaurar.")
        }
        return file
    }

    suspend fun analyze(file: BackupFile): RestorePlan {
        val existing = db.songDao().getAll().map { e ->
            val content = SongContentJson.encode(SongContentJson.decode(e.content))
            ExistingSong(e.id, e.title, e.artist, BackupPlanner.fingerprint(e.title, e.artist, content))
        }
        return BackupPlanner.plan(file, existing) { s ->
            BackupPlanner.fingerprint(s.title, s.artist, SongContentJson.encode(s.content))
        }
    }

    suspend fun restore(plan: RestorePlan, strategy: ConflictStrategy): RestoreResult {
        val songDao = db.songDao()
        val setlistDao = db.setlistDao()
        var setlistCount = 0
        val existingIds = songDao.getAll().map { it.id }.toSet()
        val actions = BackupPlanner.resolve(plan, strategy, { UUID.randomUUID().toString() }, existingIds)

        val folderIds = restoreFolders()
        lastRead?.groups.orEmpty().forEach { g ->
            groups?.saveFromBackup(
                com.augusto.cifras.domain.model.LibraryGroup(g.id, g.name.ifBlank { "Separador" }, g.position, g.collapsed)
            )
        }
        val scoreIdMap = restoreScores(strategy)

        db.withTransaction {
            // A versão principal pode ter ganhado outro id (manter os dois).
            fun SongEntity.remapVersion() = copy(versionGroup = versionGroup?.let { g -> actions.idMap[g] ?: g }?.takeIf { it != id })
            actions.insert.forEach { songDao.upsert(it.toEntity().remapVersion()) }
            actions.replace.forEach { (_, song) -> songDao.upsert(song.toEntity().remapVersion()) }

            // Pastas de cada música e partitura (só as pastas que existem).
            val backup = lastRead
            if (backup != null) {
                db.folderDao().addSongs(
                    backup.songs.flatMap { b ->
                        val id = actions.idMap[b.id] ?: return@flatMap emptyList()
                        b.allFolderIds.filter { it in folderIds }.map { FolderSongEntity(it, id) }
                    }
                )
                db.folderDao().addScores(
                    backup.scores.flatMap { b ->
                        val id = scoreIdMap[b.id] ?: return@flatMap emptyList()
                        b.allFolderIds.filter { it in folderIds }.map { FolderScoreEntity(it, id) }
                    }
                )
            }

            val existingSetlists = setlistDao.getAll().associateBy { it.id }
            for (s in plan.setlists) {
                val items = entriesOf(s, { actions.idMap[it] }, { scoreIdMap[it] })
                val current = existingSetlists[s.id]
                val targetId = when {
                    current == null -> s.id
                    strategy == ConflictStrategy.REPLACE -> s.id
                    strategy == ConflictStrategy.KEEP_BOTH -> UUID.randomUUID().toString()
                    else -> null // SKIP: mantém o repertório da biblioteca.
                } ?: continue
                val name = if (current != null && strategy == ConflictStrategy.KEEP_BOTH) "${s.name} (backup)" else s.name
                setlistDao.upsertSetlist(SetlistEntity(targetId, name, s.createdAt.takeIf { it > 0 } ?: clock(), clock(), s.eventDate))
                setlistDao.deleteEntriesOf(targetId)
                setlistDao.insertEntries(items.mapIndexed { i, e -> e.copy(setlistId = targetId, position = i) })
                db.rehearsalDao().deleteOf(targetId)
                // Na cópia ("manter os dois") os ensaios ganham ids novos, para não tirar os do original.
                db.rehearsalDao().upsertAll(s.rehearsals.map {
                    RehearsalEntity(if (targetId == s.id) it.id else UUID.randomUUID().toString(), it.day, it.title, targetId)
                })
                setlistCount++
            }
        }
        lastRead?.rehearsals.orEmpty().forEach { r ->
            db.rehearsalDao().upsert(RehearsalEntity(r.id, r.day, r.title, null))
        }
        restoreMemos(actions.idMap)
        val skipped = plan.identical.size + if (strategy == ConflictStrategy.SKIP) plan.conflicts.size else 0
        return RestoreResult(
            added = actions.insert.size,
            replaced = actions.replace.size,
            skipped = skipped,
            setlists = setlistCount,
        )
    }

    /**
     * Itens de um repertório do backup, na ordem e sem o id do repertório. As funções dizem o id de cada
     * cifra e partitura na biblioteca; nulo tira o item.
     */
    internal fun entriesOf(
        s: BackupSetlist,
        songId: (String) -> String?,
        scoreId: (String) -> String?,
    ): List<SetlistSongEntity> = if (s.items.isNotEmpty()) {
        s.items.mapIndexedNotNull { index, item ->
            val key = s.itemKeys.getOrNull(index)
            when {
                item.startsWith("song:") -> songId(item.removePrefix("song:"))
                    ?.let { SetlistSongEntity(setlistId = "", songId = it, position = 0) }
                item.startsWith("score:") -> scoreId(item.removePrefix("score:"))
                    ?.let { SetlistSongEntity(setlistId = "", scoreId = it, position = 0) }
                item.startsWith("sep:") ->
                    SetlistSongEntity(setlistId = "", position = 0, label = item.removePrefix("sep:").ifBlank { "Separador" })
                else -> null
            }?.copy(
                transposeSteps = key?.transposeSteps?.coerceIn(-11, 11),
                playCapo = key?.playCapo?.coerceIn(0, 12),
                note = key?.note?.takeIf { it.isNotBlank() },
                color = key?.color,
                collapsed = key?.collapsed?.let { com.augusto.cifras.domain.model.SectionFolding.encode(it.toSet()) },
            )
        }
    } else {
        s.songIds.mapNotNull(songId).map { SetlistSongEntity(setlistId = "", songId = it, position = 0) }
    }

    private fun Song.toBackup(folderIds: List<String>) = BackupSong(
        id = id, title = title, artist = artist, originalKey = originalKey, tuning = tuning, capo = capo,
        content = content, createdAt = createdAt, updatedAt = updatedAt, isFavorite = isFavorite,
        transposeSteps = transposeSteps, scrollSpeed = scrollSpeed,
        notes = notes, ink = ink, bpm = bpm, durationSeconds = durationSeconds, playCapo = playCapo,
        folderIds = folderIds,
        listenUrl = listenUrl, playCount = playCount, lastPlayedAt = lastPlayedAt,
        versionGroup = versionGroup, versionName = versionName,
        scoreId = scoreId, audioUri = audioUri, groupId = groupId, studyStatus = studyStatus?.name,
    )

    /** Copia as gravações do backup para as músicas restauradas (pelo id que ficaram). */
    private suspend fun restoreMemos(idMap: Map<String, String>) = withContext(Dispatchers.IO) {
        val target = memoDir ?: return@withContext
        File(restoreDir, "memos").listFiles().orEmpty().filter { it.isDirectory }.forEach { dir ->
            val songId = idMap[dir.name] ?: return@forEach
            val out = File(target, songId).apply { mkdirs() }
            dir.listFiles().orEmpty().forEach { f ->
                val dest = File(out, f.name)
                if (!dest.exists()) f.copyTo(dest)
            }
        }
    }

    /** Item do repertório no formato do backup; nulo para um item sem nada. */
    private fun SetlistSongEntity.backupItem(): String? =
        songId?.let { "song:$it" } ?: scoreId?.let { "score:$it" } ?: label?.let { "sep:$it" }

    /** Grava as pastas do backup; devolve os ids de todas as pastas que existem depois disso. */
    private suspend fun restoreFolders(): Set<String> {
        val repo = folders ?: return emptySet()
        val incoming = lastRead?.folders.orEmpty()
        val now = clock()
        val known = repo.getAll().map { it.id }.toSet() + incoming.map { it.id }
        incoming.forEach { f ->
            // Pasta de cima que não existe (ou a própria pasta): vai para a raiz.
            val parent = f.parentId?.takeIf { it in known && it != f.id }
            repo.saveFromBackup(Folder(f.id, f.name.ifBlank { "Pasta" }, parent, f.createdAt.takeIf { it > 0 } ?: now, f.color, f.position))
        }
        return repo.getAll().map { it.id }.toSet()
    }

    internal fun BackupSong.toEntity(): SongEntity {
        val now = clock()
        return Song(
            id = id, title = title.ifBlank { "Sem título" }, artist = artist, originalKey = originalKey,
            tuning = tuning, capo = capo.coerceIn(0, 12), content = content,
            createdAt = createdAt.takeIf { it > 0 } ?: now, updatedAt = updatedAt.takeIf { it > 0 } ?: now,
            isFavorite = isFavorite, transposeSteps = transposeSteps, scrollSpeed = scrollSpeed,
            notes = notes, ink = ink, bpm = bpm?.coerceIn(20, 300), durationSeconds = durationSeconds,
            playCapo = playCapo?.coerceIn(0, 12),
            listenUrl = listenUrl, playCount = playCount.coerceAtLeast(0), lastPlayedAt = lastPlayedAt,
            versionGroup = versionGroup?.takeIf { it != id }, versionName = versionName,
            scoreId = scoreId, audioUri = audioUri, groupId = groupId,
            studyStatus = com.augusto.cifras.domain.model.StudyStatus.of(studyStatus),
        ).toEntity()
    }

    /**
     * Copia as partituras do último backup lido. Uma partitura que já existe (mesmo id) só é
     * substituída com "substituir"; nos outros casos, a da biblioteca é mantida.
     */
    private suspend fun restoreScores(strategy: ConflictStrategy): Map<String, String> {
        val file = lastRead ?: return emptyMap()
        val map = mutableMapOf<String, String>()
        for (b in file.scores) {
            // O id vira nome de arquivo: só letras, números e hífen.
            if (!b.id.matches(Regex("[A-Za-z0-9-]{1,64}"))) continue
            val pdf = File(restoreDir, "${b.id}.pdf")
            val existing = scores.get(b.id)
            if (existing != null && strategy != ConflictStrategy.REPLACE) {
                map[b.id] = existing.id
                continue
            }
            if (!pdf.exists()) {
                if (existing != null) map[b.id] = existing.id
                continue
            }
            withContext(Dispatchers.IO) { pdf.copyTo(File(scores.folder, "${b.id}.pdf"), overwrite = true) }
            val now = clock()
            scores.saveFromBackup(
                Score(
                    id = b.id,
                    title = b.title.ifBlank { "Partitura" },
                    artist = b.artist,
                    fileName = "${b.id}.pdf",
                    pageCount = b.pageCount.takeIf { it > 0 } ?: (ScoreRepository.pageCount(pdf) ?: 1),
                    createdAt = b.createdAt.takeIf { it > 0 } ?: now,
                    updatedAt = b.updatedAt.takeIf { it > 0 } ?: now,
                    ink = b.ink,
                    cropMargins = b.cropMargins,
                    isFavorite = b.isFavorite,
                    playCount = b.playCount.coerceAtLeast(0),
                    lastPlayedAt = b.lastPlayedAt,
                    groupId = b.groupId,
                    pageOrder = b.pageOrder,
                    markers = b.markers,
                )
            )
            map[b.id] = b.id
        }
        return map
    }
}
