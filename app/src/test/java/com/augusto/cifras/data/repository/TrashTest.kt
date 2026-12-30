package com.augusto.cifras.data.repository

import android.app.Application
import androidx.room.Room
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.data.entity.FolderEntity
import com.augusto.cifras.data.entity.FolderSongEntity
import com.augusto.cifras.data.entity.ScoreEntity
import com.augusto.cifras.data.entity.SetlistEntity
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.domain.model.SongContent
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TrashTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: AppDatabase
    private lateinit var songs: RoomSongRepository
    private lateinit var deletions: Deletions
    private var now = 100 * Deletions.DAY_MS

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        songs = RoomSongRepository(db.songDao(), db.historyDao())
        deletions = Deletions(db, { File(tmp.root, "scores") }, File(tmp.root, "trash"), songs) { now }
        File(tmp.root, "scores").mkdirs()
    }

    @After fun close() = db.close()

    private suspend fun save(id: String, group: String? = null, at: Long = 1) = songs.save(
        Song(
            id = id, title = id, artist = "", originalKey = null, tuning = null, capo = 0, isFavorite = false,
            content = SongContent.EMPTY, createdAt = at, updatedAt = 1, versionGroup = group,
        )
    )

    private suspend fun trashId(title: String) = deletions.trash.first().first { it.title == title }.id

    @Test fun songComesBackOnlyToWhatStillExists() = runBlocking {
        save("s")
        for (id in listOf("a", "b")) {
            db.folderDao().upsert(FolderEntity(id, id, null, 1))
            db.setlistDao().upsertSetlist(SetlistEntity(id, id, 1, 1))
            db.setlistDao().addSongs(id, listOf("s"), 1)
        }
        db.folderDao().addSongs(listOf(FolderSongEntity("a", "s"), FolderSongEntity("b", "s")))

        deletions.deleteSong("s")
        db.folderDao().deleteById("b")
        db.setlistDao().deleteSetlist("b")
        deletions.restore(trashId("s"))

        assertEquals(listOf("a"), db.folderDao().getSongLinks().map { it.folderId })
        assertEquals(listOf("a"), db.setlistDao().getEntriesWithSong("s").map { it.setlistId })
        assertTrue(deletions.trash.first().isEmpty())
    }

    @Test fun restoringTheMainVersionKeepsLaterEditsOfTheOthers() = runBlocking {
        save("main", at = 1)
        save("v2", "main", at = 2)
        save("v3", "main", at = 3)
        deletions.deleteSong("main")
        songs.saveEdited(songs.getSong("v2")!!.copy(title = "editada"))
        deletions.restore(trashId("main"))

        assertNull(db.songDao().getById("main")!!.versionGroup)
        assertEquals(listOf("main", "main"), listOf("v2", "v3").map { db.songDao().getById(it)!!.versionGroup })
        assertEquals("editada", db.songDao().getById("v2")!!.title)
    }

    @Test fun versionWhoseGroupIsGoneBecomesASongOfItsOwn() = runBlocking {
        save("main", at = 1)
        save("v2", "main", at = 2)
        deletions.deleteSong("v2")
        deletions.deleteSong("main")
        deletions.restore(trashId("v2"))
        assertNull(db.songDao().getById("v2")!!.versionGroup)
    }

    @Test fun setlistComesBackWithoutTheSongsThatAreGone() = runBlocking {
        save("a"); save("b")
        db.setlistDao().upsertSetlist(SetlistEntity("l", "l", 1, 1))
        db.setlistDao().addSongs("l", listOf("a", "b"), 1)
        deletions.deleteSetlist("l")
        deletions.deleteSong("a")
        deletions.restore(trashId("l"))
        assertEquals(listOf("b"), db.setlistDao().getEntriesOf("l").map { it.songId })
    }

    @Test fun pdfStaysForThirtyDays() = runBlocking {
        val pdf = File(tmp.root, "scores/p.pdf").apply { writeText("pdf") }
        val trashed = File(tmp.root, "trash/p.pdf")
        db.scoreDao().upsert(ScoreEntity("p", "p", "", "p.pdf", 3, 1, 1, pageOrder = "0,1,0"))
        deletions.deleteScore("p")
        now += 29 * Deletions.DAY_MS
        deletions.emptyTrash()
        assertTrue(trashed.exists())
        deletions.restore(trashId("p"))
        assertTrue(pdf.exists())
        assertEquals("0,1,0", db.scoreDao().getById("p")!!.pageOrder)

        deletions.deleteScore("p")
        now += 30 * Deletions.DAY_MS
        deletions.emptyTrash()
        assertFalse(trashed.exists())
        assertTrue(deletions.trash.first().isEmpty())
    }

    @Test fun restoringNeverReplacesWhatIsInTheLibrary() = runBlocking {
        save("s")
        deletions.deleteSong("s")
        save("s")
        songs.saveEdited(songs.getSong("s")!!.copy(title = "nova"))
        deletions.restore(trashId("s"))
        assertEquals("nova", db.songDao().getById("s")!!.title)
    }
}
