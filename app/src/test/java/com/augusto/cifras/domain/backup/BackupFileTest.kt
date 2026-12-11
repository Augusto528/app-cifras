package com.augusto.cifras.domain.backup

import com.augusto.cifras.data.repository.SongContentJson
import com.augusto.cifras.domain.model.InkStroke
import com.augusto.cifras.domain.model.SongInk
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFileTest {

    private val json = Json(from = SongContentJson.json) { encodeDefaults = true }

    @Test
    fun oldBackupWithoutScoresStillOpens() {
        val text = """{"format":"cifras-backup","formatVersion":1,"exportedAt":1,
            "setlists":[{"id":"s","name":"Show","songIds":["a","b"]}]}"""
        val file = json.decodeFromString(BackupFile.serializer(), text)
        assertTrue(file.scores.isEmpty())
        assertTrue(file.setlists.single().items.isEmpty())
        assertEquals(listOf("a", "b"), file.setlists.single().songIds)
    }

    @Test
    fun scoresAndMixedItemsRoundTrip() {
        val ink = SongInk().with(2, listOf(InkStroke(0xFFD32F2FL, 0.12f, listOf(1f, 2f, 3f, 4f))))
        val file = BackupFile(
            exportedAt = 5,
            setlists = listOf(BackupSetlist("s", "Show", songIds = listOf("a"), items = listOf("song:a", "score:p"))),
            scores = listOf(BackupScore("p", "Ave Maria", "Schubert", pageCount = 3, ink = ink)),
        )
        val back = json.decodeFromString(BackupFile.serializer(), json.encodeToString(BackupFile.serializer(), file))
        assertEquals(file, back)
        assertEquals(listOf("song:a", "score:p"), back.setlists.single().items)
        assertEquals(1, back.scores.single().ink.strokes(2).size)
    }

    @Test
    fun folderOfVersion26IsStillRead() {
        val text = """{"format":"cifras-backup","exportedAt":1,
            "songs":[{"id":"a","title":"A","folderId":"f1"},{"id":"b","title":"B","folderIds":["f1","f2"]}]}"""
        val file = json.decodeFromString(BackupFile.serializer(), text)
        assertEquals(listOf("f1"), file.songs[0].allFolderIds)
        assertEquals(listOf("f1", "f2"), file.songs[1].allFolderIds)
    }

    @Test
    fun newFieldsOfVersion30RoundTrip() {
        val file = BackupFile(
            exportedAt = 9,
            songs = listOf(
                BackupSong("a", "Hino", listenUrl = "https://youtu.be/x", playCount = 4),
                BackupSong("b", "Hino", versionGroup = "a", versionName = "Acústica"),
            ),
            setlists = listOf(
                BackupSetlist(
                    "s", "Culto",
                    items = listOf("sep:Louvor", "song:a"),
                    itemKeys = listOf(BackupItemKey(color = 0xFF2E8B57), BackupItemKey(transposeSteps = 2, note = "só refrão")),
                ),
            ),
            folders = listOf(BackupFolder("f", "Natal", position = 2)),
        )
        val back = json.decodeFromString(BackupFile.serializer(), json.encodeToString(BackupFile.serializer(), file))
        assertEquals(file, back)
        assertEquals("só refrão", back.setlists.single().itemKeys[1]?.note)
    }

    @Test
    fun backupOfVersion29HasNoVersionsOrSeparators() {
        val text = """{"format":"cifras-backup","exportedAt":1,
            "songs":[{"id":"a","title":"A"}],
            "setlists":[{"id":"s","name":"Show","items":["song:a"],"itemKeys":[{"transposeSteps":1}]}]}"""
        val file = json.decodeFromString(BackupFile.serializer(), text)
        assertEquals(null, file.songs.single().versionGroup)
        assertEquals(0, file.songs.single().playCount)
        assertEquals(1, file.setlists.single().itemKeys.single()?.transposeSteps)
    }
}
