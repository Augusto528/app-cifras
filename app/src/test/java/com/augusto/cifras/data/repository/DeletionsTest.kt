package com.augusto.cifras.data.repository

import android.app.Application
import androidx.room.Room
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.importer.text.ChordSheetTextParser
import java.io.File
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DeletionsTest {
    @Test
    fun undoBringsBackTheEditHistory() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        val songs = RoomSongRepository(db.songDao(), db.historyDao())
        val deletions = Deletions(db, { File("") }, File(""), songs)
        val song = Song(
            id = "s", title = "Música", artist = "", originalKey = "G", tuning = null, capo = 0, isFavorite = false,
            content = ChordSheetTextParser.parse("G\nola").content, createdAt = 1, updatedAt = 1,
        )
        songs.save(song)
        songs.saveEdited(song.copy(content = ChordSheetTextParser.parse("D\nola").content, updatedAt = 2))
        assertEquals(1, songs.observeHistory("s").first().size)

        val event = async(start = CoroutineStart.UNDISPATCHED) { deletions.events.first() }
        deletions.deleteSong("s")
        event.await().undo!!()
        assertEquals(1, songs.observeHistory("s").first().size)
        db.close()
    }
}
