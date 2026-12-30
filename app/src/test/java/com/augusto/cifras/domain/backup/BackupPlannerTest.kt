package com.augusto.cifras.domain.backup

import com.augusto.cifras.data.repository.SongContentJson
import com.augusto.cifras.importer.text.ChordSheetTextParser
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPlannerTest {

    private val contentA = ChordSheetTextParser.parse("G  D\nletra A").content
    private val contentB = ChordSheetTextParser.parse("C  F\nletra B").content
    private val contentC = ChordSheetTextParser.parse("A  E\nletra C").content

    private fun fp(title: String, artist: String, c: com.augusto.cifras.domain.model.SongContent) =
        BackupPlanner.fingerprint(title, artist, SongContentJson.encode(c))

    private val existing = listOf(
        ExistingSong("1", "O Pato", "João Gilberto", fp("O Pato", "João Gilberto", contentA)),
        ExistingSong("2", "Garota de Ipanema", "Tom Jobim", fp("Garota de Ipanema", "Tom Jobim", contentA)),
    )

    private fun plan(songs: List<BackupSong>) = BackupPlanner.plan(
        BackupFile(exportedAt = 0, songs = songs, setlists = listOf(BackupSetlist("s1", "Show", songIds = songs.map { it.id }))),
        existing,
    ) { fp(it.title, it.artist, it.content) }

    @Test
    fun classifiesNewIdenticalAndConflicting() {
        val p = plan(
            listOf(
                BackupSong("1", "O Pato", "João Gilberto", content = contentA),        // idêntica
                BackupSong("x", "garota de ipanema", "tom jobim", content = contentB),  // mesmo título/artista, outra versão
                BackupSong("3", "Chega de Saudade", "Tom Jobim", content = contentA),   // nova
            )
        )
        assertEquals(listOf("3"), p.newSongs.map { it.id })
        assertEquals(listOf("1"), p.identical.map { it.incoming.id })
        assertEquals(listOf("x"), p.conflicts.map { it.incoming.id })
    }

    @Test
    fun skipKeepsLibraryAndMapsIds() {
        val p = plan(listOf(BackupSong("x", "Garota de Ipanema", "Tom Jobim", content = contentB)))
        val a = BackupPlanner.resolve(p, ConflictStrategy.SKIP, { "novo" }, setOf("1", "2"))
        assertTrue(a.insert.isEmpty())
        assertTrue(a.replace.isEmpty())
        assertEquals("2", a.idMap["x"])
    }

    @Test
    fun replaceUsesExistingId() {
        val p = plan(listOf(BackupSong("x", "Garota de Ipanema", "Tom Jobim", content = contentB)))
        val a = BackupPlanner.resolve(p, ConflictStrategy.REPLACE, { "novo" }, setOf("1", "2"))
        assertEquals("2", a.replace.single().first)
        assertEquals("2", a.replace.single().second.id)
    }

    @Test
    fun keepBothCreatesNewSong() {
        val p = plan(listOf(BackupSong("x", "Garota de Ipanema", "Tom Jobim", content = contentB)))
        val a = BackupPlanner.resolve(p, ConflictStrategy.KEEP_BOTH, { "novo" }, setOf("1", "2"))
        assertEquals("novo", a.insert.single().id)
        assertEquals("novo", a.idMap["x"])
    }

    @Test
    fun backupFileRoundTrip() {
        val json = Json(from = SongContentJson.json) { encodeDefaults = true; prettyPrint = true }
        val file = BackupFile(
            exportedAt = 123,
            songs = listOf(BackupSong("1", "O Pato", "João Gilberto", originalKey = "G", content = contentA, isFavorite = true)),
            setlists = listOf(BackupSetlist("s", "Show", songIds = listOf("1"))),
        )
        val text = json.encodeToString(BackupFile.serializer(), file)
        assertTrue(text.contains("\"format\": \"cifras-backup\""))
        assertEquals(file, json.decodeFromString(BackupFile.serializer(), text))
    }

    @Test
    fun versionsWithTheSameTitleNeverReplaceTheSameSong() {
        val p = plan(
            listOf(
                BackupSong("principal", "O Pato", "João Gilberto", content = contentB),
                BackupSong("versao", "O Pato", "João Gilberto", content = contentA, versionGroup = "principal"),
                BackupSong("outra", "O Pato", "João Gilberto", content = contentC, versionGroup = "principal"),
            )
        )
        // A igual casa com a da biblioteca; as outras duas entram como novas, sem sobrescrever nada.
        assertEquals(listOf("versao"), p.identical.map { it.incoming.id })
        assertEquals(listOf("principal", "outra"), p.newSongs.map { it.id })
        assertTrue(p.conflicts.isEmpty())
    }
}
