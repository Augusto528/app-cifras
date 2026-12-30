package com.augusto.cifras.presentation

import android.app.Application
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.data.repository.RoomSongRepository
import com.augusto.cifras.presentation.editor.SongEditorViewModel
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SongEditorDraftTest {
    @get:Rule val tmp = TemporaryFolder()
    private val db by lazy { Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build() }
    private val draft get() = File(tmp.root, "nova.json")

    private fun editor() = SongEditorViewModel(RoomSongRepository(db.songDao(), db.historyDao()), null, drafts = tmp.root)

    private fun waitFor(what: String, condition: () -> Boolean) {
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS)
            if (condition()) return
            Thread.sleep(10)
        }
        throw AssertionError(what)
    }

    @Test fun textNotSavedComesBackUntilSavedOrDiscarded() {
        val first = editor()
        waitFor("abrir") { !first.uiState.value.isLoading }
        first.onTitleChange("Minha")
        first.onTitleChange("Minha música")
        first.onBodyChange("G\nola")
        waitFor("gravar") { draft.exists() && "ola" in draft.readText() }
        first.viewModelScope.cancel() // o app fechou

        val second = editor()
        waitFor("recuperar") { second.uiState.value.recovered }
        assertEquals("Minha música", second.uiState.value.title)
        assertEquals("G\nola", second.uiState.value.body)
        second.dropRecovered()
        waitFor("descartar") { !second.uiState.value.hasChanges && !draft.exists() }
        assertEquals("", second.uiState.value.title)

        second.onTitleChange("Outra")
        waitFor("gravar de novo") { draft.exists() }
        second.save()
        waitFor("salvar") { second.uiState.value.savedId != null }
        assertFalse(draft.exists())

        val third = editor()
        waitFor("abrir limpo") { !third.uiState.value.isLoading }
        assertFalse(third.uiState.value.recovered)
        third.onTitleChange("X")
        waitFor("terceiro rascunho") { draft.exists() }
        var closed = false
        third.discard { closed = true }
        waitFor("fechar") { closed }
        assertTrue(!draft.exists())
    }
}
