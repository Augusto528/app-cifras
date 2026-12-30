package com.augusto.cifras.data.sync

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import com.augusto.cifras.data.backup.BackupRepository
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.data.entity.FolderEntity
import com.augusto.cifras.data.entity.FolderSongEntity
import com.augusto.cifras.data.entity.RehearsalEntity
import com.augusto.cifras.data.entity.ScoreEntity
import com.augusto.cifras.data.entity.SetlistEntity
import com.augusto.cifras.data.entity.SetlistSongEntity
import com.augusto.cifras.data.repository.FolderRepository
import com.augusto.cifras.data.repository.LibraryGroupRepository
import com.augusto.cifras.data.repository.ScoreRepository
import com.augusto.cifras.data.repository.toEntity
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.importer.text.ChordSheetTextParser
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Dois aparelhos com banco de verdade, sincronizando por um Drive de mentira. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SyncEngineTest {
    @get:Rule val tmp = TemporaryFolder()

    private val drive = FakeDrive()
    private var now = 1_000_000L

    private inner class Device(name: String) {
        val root: File = tmp.newFolder(name)
        val context: Context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getFilesDir() = root
        }
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val scores = ScoreRepository(context, db.scoreDao())
        val backup = BackupRepository(db, null, scores, root, FolderRepository(db.folderDao()), LibraryGroupRepository(db.groupDao()))
        var engine = newEngine()

        fun newEngine() = SyncEngine(DriveClient(drive.url) { "chave" }, SyncLibrary(db, backup) { now }, File(root, "sync"), { scores.folder }, File(root, "memos")) { now }

        suspend fun sync(pdfs: Boolean = true): SyncOutcome { now += 1000; return engine.sync(libraryChanged = true, withPdfs = pdfs) }

        suspend fun song(id: String, text: String = "G\nola") = db.songDao().upsert(
            Song(id = id, title = "Música $id", artist = "X", originalKey = "G", tuning = null, capo = 0, isFavorite = false, content = ChordSheetTextParser.parse(text).content, createdAt = now, updatedAt = now).toEntity()
        )

        fun pdf(id: String) = File(scores.folder, "$id.pdf")

        suspend fun score(id: String) {
            pdf(id).writeText("pdf $id")
            db.scoreDao().upsert(ScoreEntity(id, "Partitura $id", "", "$id.pdf", 2, now, now))
        }

        suspend fun setlist(id: String) = db.setlistDao().getEntriesOf(id).map { it.songId ?: it.scoreId ?: it.label }
    }

    private val tablet by lazy { Device("tablet") }
    private val phone by lazy { Device("celular") }

    @After fun close() { drive.close(); tablet.db.close(); phone.db.close() }

    private suspend fun both() { tablet.sync(); phone.sync(); tablet.sync(); phone.sync() }

    private suspend fun fill() {
        tablet.song("a"); tablet.song("b"); tablet.score("p")
        tablet.db.folderDao().upsert(FolderEntity("f", "Louvor", null, now))
        tablet.db.folderDao().addSongs(listOf(FolderSongEntity("f", "a")))
        tablet.db.setlistDao().upsertSetlist(SetlistEntity("s", "Domingo", now, now, 20_000))
        tablet.db.setlistDao().insertEntries(
            listOf(
                SetlistSongEntity(setlistId = "s", songId = "a", position = 0, transposeSteps = 2, note = "calma"),
                SetlistSongEntity(setlistId = "s", label = "Intervalo", position = 1),
                SetlistSongEntity(setlistId = "s", scoreId = "p", position = 2),
            )
        )
        tablet.db.rehearsalDao().upsertAll(listOf(RehearsalEntity("r1", 19_999, "geral", "s"), RehearsalEntity("r2", 19_990, "avulso")))
    }

    @Test
    fun `celular vazio recebe tudo do tablet`() = runBlocking {
        fill(); both()
        assertEquals(tablet.backup.snapshot().copy(exportedAt = 0), phone.backup.snapshot().copy(exportedAt = 0))
        assertEquals(2, phone.db.songDao().count())
        assertEquals(listOf("a", "Intervalo", "p"), phone.setlist("s"))
        assertEquals("pdf p", phone.pdf("p").readText())
        // Sem mudanças, nada mais é enviado.
        val sent = drive.uploads.size
        both()
        assertEquals(sent, drive.uploads.size)
    }

    @Test
    fun `edicoes nos dois aparelhos se juntam e a cifra trocada fica no historico`() = runBlocking {
        fill(); both()
        val entry = tablet.db.setlistDao().getEntriesOf("s").first().entryId
        tablet.db.songDao().setTransposeSteps("a", 3)
        tablet.db.songDao().setLastOpened("a", 77)
        tablet.db.songDao().setAudioUri("a", "content://audio")
        phone.song("a", "D\nletra corrigida")
        phone.song("c")
        phone.db.setlistDao().addSongs("s", listOf("c"), now)
        both()
        for (d in listOf(tablet, phone)) {
            val a = d.db.songDao().getById("a")!!
            assertTrue(a.content.contains("letra corrigida"))
            assertEquals(3, a.transposeSteps)
            assertEquals(listOf("a", "Intervalo", "p", "c"), d.setlist("s"))
        }
        // O que é só do aparelho não muda, e o item aberto no palco mantém o id.
        assertEquals(77L, tablet.db.songDao().getById("a")!!.lastOpenedAt)
        assertEquals("content://audio", tablet.db.songDao().getById("a")!!.audioUri)
        assertNull(phone.db.songDao().getById("a")!!.audioUri)
        assertEquals(entry, tablet.db.setlistDao().getEntriesOf("s").first().entryId)
        assertTrue(tablet.db.historyDao().get(1)!!.content.contains("ola"))
    }

    @Test
    fun `excluir num aparelho exclui no outro, com o PDF`() = runBlocking {
        fill(); both()
        phone.db.songDao().deleteById("b")
        phone.db.scoreDao().deleteById("p")
        phone.db.folderDao().deleteById("f")
        both()
        assertNull(tablet.db.songDao().getById("b"))
        assertNull(tablet.db.scoreDao().getById("p"))
        assertFalse(tablet.pdf("p").exists())
        assertEquals(listOf("a", "Intervalo"), tablet.setlist("s"))
        assertTrue(tablet.db.folderDao().getAll().isEmpty())
        assertEquals(1, tablet.db.songDao().count())
        // No Drive o PDF só some depois de 30 dias, para dar tempo de desfazer.
        assertTrue("score-p.pdf" in drive.names())
        now += 31L * 24 * 60 * 60 * 1000
        both()
        assertFalse("score-p.pdf" in drive.names())
    }

    @Test
    fun `sem Wi-Fi a partitura aparece e o PDF chega depois`() = runBlocking {
        fill(); tablet.sync()
        assertEquals(1, phone.sync(pdfs = false).pendingFiles)
        assertNotNull(phone.db.scoreDao().getById("p"))
        assertFalse(phone.pdf("p").exists())
        assertEquals(SyncOutcome(0, 1), phone.sync())
        assertTrue(phone.pdf("p").exists())
    }

    @Test
    fun `reinstalar o app recupera a biblioteca sem apagar a do outro`() = runBlocking {
        fill(); both()
        phone.db.clearAllTables()
        File(phone.root, "sync").deleteRecursively()
        both()
        assertEquals(2, tablet.db.songDao().count())
        assertEquals(2, phone.db.songDao().count())
        // Banco perdido, com o estado antigo ainda guardado.
        tablet.db.clearAllTables()
        both()
        assertEquals(2, phone.db.songDao().count())
        assertEquals(2, tablet.db.songDao().count())
    }

    private fun Device.memo(song: String, time: Long) = File(root, "memos/$song/memo-$time.m4a")
    private fun Device.record(song: String, time: Long) = memo(song, time).apply { parentFile!!.mkdirs(); writeText("som $time"); setLastModified(time) }

    @Test
    fun `gravacoes passam de um aparelho ao outro e a exclusao tambem`() = runBlocking {
        fill(); now = 10_000_000; tablet.record("a", 1000); tablet.record("a", 2000); both()
        assertEquals("som 1000", phone.memo("a", 1000).readText())
        assertEquals(1000, phone.memo("a", 1000).lastModified())
        phone.memo("a", 1000).delete(); phone.record("b", 3000)
        both()
        assertFalse(tablet.memo("a", 1000).exists())
        assertTrue(tablet.memo("a", 2000).exists())
        assertTrue(tablet.memo("b", 3000).exists())
        assertEquals(2, drive.names().count { it.startsWith("gravacao_") })
    }

    @Test
    fun `gravacao em andamento espera e a pasta do Drive apagada nao apaga nada daqui`() = runBlocking {
        fill(); now = 10_000_000; tablet.record("a", now)
        assertEquals(1, tablet.sync().pendingFiles)
        now += 120_000
        assertEquals(0, tablet.sync().pendingFiles)
        phone.sync()
        drive.files.clear()
        both()
        assertTrue(tablet.root.resolve("memos/a").list()!!.size == 1)
        assertTrue(phone.root.resolve("memos/a").list()!!.size == 1)
        assertEquals(1, drive.names().count { it.startsWith("gravacao_") })
    }

    @Test
    fun `excluir a musica guarda a gravacao ate a lixeira vencer`() = runBlocking {
        fill(); now = 10_000_000; tablet.record("a", 1000); both()
        phone.db.songDao().deleteById("a")
        both()
        assertTrue(tablet.memo("a", 1000).exists())
        assertEquals(1, drive.names().count { it.startsWith("gravacao_") })
        now += 31L * 24 * 60 * 60 * 1000
        both()
        assertEquals(0, drive.names().count { it.startsWith("gravacao_") })
    }
}
