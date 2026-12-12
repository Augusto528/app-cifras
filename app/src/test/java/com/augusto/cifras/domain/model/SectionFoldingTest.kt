package com.augusto.cifras.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionFoldingTest {
    private val line = CommentLine("la la la")
    private val content = SongContent(
        sections = listOf(
            Section(SectionType.INTRO, null, listOf(line)),
            Section(SectionType.VERSE, "Parte 1", listOf(line, line)),
            Section(SectionType.CHORUS, "Refrão", listOf(line)),
        )
    )

    @Test
    fun foldedPartsKeepOnlyTheirLabel() {
        val shown = SectionFolding.fold(SectionFolding.keyed(content), setOf(1, 2))
        assertEquals(listOf(0, 1, 2), shown.sections.map { it.key })
        assertEquals(listOf(1, 0, 0), shown.sections.map { it.lines.size })
        assertEquals("Refrão", shown.sections[2].label)
    }

    @Test
    fun partWithoutLabelCannotBeFolded() {
        val shown = SectionFolding.fold(SectionFolding.keyed(content), setOf(0))
        assertEquals(1, shown.sections[0].lines.size)
    }

    @Test
    fun foldedPartsBalanceColumnsAndSurviveSplitting() {
        val shown = SectionFolding.fold(SectionFolding.keyed(content), setOf(1))
        val parts = SheetColumns.split(SheetColumns.withoutTabs(shown), 2)
        assertTrue(parts.flatMap { it.sections }.any { it.key == 1 && it.lines.isEmpty() })
    }

    @Test
    fun renameChangesOnlyThatLabelAndIgnoresBlank() {
        val renamed = SectionFolding.rename(content, 1, "  Estrofe A ")
        assertEquals(listOf(null, "Estrofe A", "Refrão"), renamed.sections.map { it.label })
        assertEquals(content, SectionFolding.rename(content, 2, "   "))
        assertEquals(content, SectionFolding.rename(content, 9, "X"))
    }

    @Test
    fun keyIsNotSaved() {
        val json = com.augusto.cifras.data.repository.SongContentJson.encode(SectionFolding.keyed(content))
        assertEquals(content, com.augusto.cifras.data.repository.SongContentJson.decode(json))
    }

    @Test
    fun collapsedPartsSurviveSaving() {
        assertEquals("1,3", SectionFolding.encode(setOf(3, 1)))
        assertEquals(null, SectionFolding.encode(emptySet()))
        assertEquals(setOf(1, 3), SectionFolding.decode("1,3"))
        assertEquals(emptySet<Int>(), SectionFolding.decode(null))
        assertEquals(setOf(2), SectionFolding.decode("x,2,-1,"))
    }
}
