package com.augusto.cifras.presentation.library

import com.augusto.cifras.domain.model.LibraryGroup
import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.presentation.importflow.findDuplicateIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryGroupsTest {
    private fun song(id: String, title: String = id, artist: String = "", group: String? = null, key: String? = null, chords: Set<String> = emptySet()) =
        SongSummary(id, title, artist, key, false, 0, searchText = title.lowercase(), groupId = group, chords = chords)

    private val louvor = LibraryGroup("g1", "Louvor", 0, false)
    private val natal = LibraryGroup("g2", "Natal", 1, true)

    @Test
    fun songsAreGroupedByCategoryAndTheRestAtTheEnd() {
        val songs = listOf(song("a", group = "g2"), song("b", group = "g1"), song("c"), song("d", group = "sumiu"))
        val sections = LibrarySearch.grouped(songs, listOf(louvor, natal)) { it.groupId }
        assertEquals(listOf("g1", "g2", null), sections.map { it.first?.id })
        assertEquals(listOf("c", "d"), sections[2].second.map { it.id })
    }

    @Test
    fun categoryTabShowsOnlyItsSongs() {
        val songs = listOf(song("a", group = "g1"), song("b"))
        fun shown(tab: String?) = LibrarySearch.inGroup(songs, listOf(louvor, natal), tab) { it.groupId }.map { it.id }
        assertEquals(listOf("a", "b"), shown(null))
        assertEquals(listOf("a"), shown("g1"))
        assertEquals(listOf("b"), shown(NO_GROUP))
        // Categoria vazia (ou excluída) mostra todas, e a aba volta para "Todas".
        assertEquals(listOf("a", "b"), shown("g2"))
        // Dentro de pastas e na pesquisa não há categorias: a aba não esconde nada.
        assertEquals(listOf("a", "b"), LibrarySearch.inGroup(songs, emptyList(), "g1") { it.groupId }.map { it.id })
    }

    @Test
    fun filtersByKeyAndChord() {
        val songs = listOf(song("a", key = "G", chords = setOf("G", "F#m")), song("b", key = "g", chords = setOf("C")), song("c", key = "Am"))
        assertEquals(listOf("a", "b"), LibrarySearch.filter(songs, LibraryFilters(key = "G")).map { it.id })
        assertEquals(listOf("a"), LibrarySearch.filter(songs, LibraryFilters(chord = "F#m")).map { it.id })
        assertEquals(listOf("G", "Am"), LibrarySearch.keysOf(songs))
    }

    @Test
    fun duplicateFoundByTitleWhenArtistMissingOrPartial() {
        val library = listOf(song("1", "Tempo Perdido", "Legião Urbana"), song("2", "Outra"))
        assertEquals("1", findDuplicateIn(library, "tempo perdido", "")?.id)
        assertEquals("1", findDuplicateIn(library, "Tempo Perdido", "Legião")?.id)
        assertNull(findDuplicateIn(library, "Tempo Perdido", "Cover Band"))
    }

    @Test
    fun upcomingEventsAreTheNextThreeDaysWithSongs() {
        fun ev(id: String, day: Long?, songs: Int = 3) = com.augusto.cifras.domain.model.Setlist(id, id, songs, 0, day)
        val list = listOf(ev("depois", 104), ev("ontem", 99), ev("vazio", 101, songs = 0), ev("d3", 103), ev("hoje", 100), ev("sem", null))
        assertEquals(listOf("hoje", "d3"), LibrarySearch.upcomingEvents(list, today = 100).map { it.id })
    }
}
