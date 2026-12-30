package com.augusto.cifras.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderTreeTest {

    private val tree = FolderTree(
        listOf(
            Folder("missa", "Missa", null, 0),
            Folder("entrada", "Entrada", "missa", 0),
            Folder("comunhao", "Comunhão", "missa", 0),
            Folder("natal", "Natal", "entrada", 0),
            Folder("bossa", "Bossa nova", null, 0),
        )
    )

    @Test
    fun childrenAreSortedByName() {
        assertEquals(listOf("Bossa nova", "Missa"), tree.children(null).map { it.name })
        assertEquals(listOf("Comunhão", "Entrada"), tree.children("missa").map { it.name })
    }

    @Test
    fun pathGoesFromRootToFolder() {
        assertEquals(listOf("missa", "entrada", "natal"), tree.path("natal").map { it.id })
        assertTrue(tree.path(null).isEmpty())
        assertTrue(tree.path("apagada").isEmpty())
    }

    @Test
    fun folderCannotMoveIntoItselfOrItsSubfolders() {
        assertFalse(tree.canMove("missa", "missa"))
        assertFalse(tree.canMove("missa", "natal"))
        assertTrue(tree.canMove("natal", "bossa"))
        assertTrue(tree.canMove("natal", null))
        assertEquals(setOf("missa", "entrada", "comunhao", "natal"), tree.descendants("missa"))
    }

    @Test
    fun deletedFolderFallsBackToRoot() {
        assertNull(tree.existing("apagada"))
        assertEquals("bossa", tree.existing("bossa"))
    }

    @Test
    fun cycleInBrokenDataDoesNotHang() {
        val broken = FolderTree(listOf(Folder("a", "A", "b", 0), Folder("b", "B", "a", 0)))
        assertEquals(2, broken.path("b").size)
        assertEquals(setOf("a", "b"), broken.descendants("a"))
    }

    @Test
    fun songCanBeInManyFolders() {
        val links = FolderLinks(songs = mapOf("missa" to setOf("s1", "s2"), "natal" to setOf("s1")))
        assertEquals(setOf("missa", "natal"), links.foldersOfSong("s1").toSet())
        assertEquals(setOf("s1", "s2"), links.songsIn("missa"))
        assertTrue(links.scoresIn("missa").isEmpty())
    }

    @Test
    fun flattenedListsEachFolderBeforeItsSubfolders() {
        assertEquals(listOf("bossa", "missa", "comunhao", "entrada", "natal"), tree.flattened().map { it.id })
    }

    @Test
    fun folderFilterIncludesSubfolders() {
        val links = FolderLinks(songs = mapOf("entrada" to setOf("s1"), "natal" to setOf("s2"), "bossa" to setOf("s3")), scores = mapOf("natal" to setOf("p1")))
        assertEquals(setOf("s1", "s2"), links.songsUnder(tree, "entrada"))
        assertEquals(setOf("p1"), links.scoresUnder(tree, "missa"))
        assertEquals(setOf("s3"), links.songsUnder(tree, "bossa"))
    }

    @Test
    fun foldersWithMissingParentOrInACycleStayVisible() {
        // A pasta de cima foi apagada noutro aparelho.
        assertEquals(listOf("x"), FolderTree(listOf(Folder("x", "X", "apagada", 0))).children(null).map { it.id })
        // Cada aparelho pôs uma dentro da outra.
        val broken = FolderTree(listOf(Folder("a", "A", "b", 0), Folder("b", "B", "a", 0), Folder("c", "C", "b", 0)))
        assertEquals(listOf("a", "b", "c"), broken.flattened().map { it.id })
        assertEquals(listOf("a", "b", "c"), broken.path("c").map { it.id })
    }
}
