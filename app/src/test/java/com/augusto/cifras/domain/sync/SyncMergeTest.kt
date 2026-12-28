package com.augusto.cifras.domain.sync

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMergeTest {
    private fun song(title: String, key: String = "G", updatedAt: Long = 10) = JsonObject(
        mapOf("title" to JsonPrimitive(title), "key" to JsonPrimitive(key), "updatedAt" to JsonPrimitive(updatedAt))
    )

    private fun SyncState.field(name: String) = (records.getValue("song:1").fields.getValue(name) as JsonPrimitive).content

    private val base = SyncMerge.observe(SyncState(), mapOf("song:1" to song("A")), now = 100)

    @Test
    fun `mudancas em campos diferentes ficam as duas`() {
        val tablet = SyncMerge.observe(base, mapOf("song:1" to song("A", key = "D")), now = 200)
        val phone = SyncMerge.observe(base, mapOf("song:1" to song("B")), now = 300)
        for (merged in listOf(SyncMerge.merge(tablet, phone), SyncMerge.merge(phone, tablet))) {
            assertEquals("B", merged.field("title"))
            assertEquals("D", merged.field("key"))
        }
    }

    @Test
    fun `no mesmo campo vale a mudanca mais nova`() {
        val tablet = SyncMerge.observe(base, mapOf("song:1" to song("T")), now = 200)
        val phone = SyncMerge.observe(base, mapOf("song:1" to song("P")), now = 300)
        assertEquals("P", SyncMerge.merge(tablet, phone).field("title"))
        assertEquals("P", SyncMerge.merge(phone, tablet).field("title"))
    }

    @Test
    fun `exclusao vale sobre o que era antigo e perde para edicao posterior`() {
        val deleted = SyncMerge.observe(base, emptyMap(), now = 200)
        assertFalse(SyncMerge.merge(base, deleted).records.getValue("song:1").alive)
        val edited = SyncMerge.observe(base, mapOf("song:1" to song("B")), now = 300)
        assertTrue(SyncMerge.merge(deleted, edited).records.getValue("song:1").alive)
    }

    @Test
    fun `desfazer a exclusao traz de volta mesmo com relogio atrasado`() {
        val deleted = SyncMerge.observe(base, emptyMap(), now = 200)
        val undone = SyncMerge.observe(deleted, mapOf("song:1" to song("A")), now = 150)
        assertTrue(SyncMerge.merge(deleted, undone).records.getValue("song:1").alive)
    }

    @Test
    fun `biblioteca que some inteira nao apaga a do outro aparelho`() {
        val many = SyncMerge.observe(SyncState(), (1..10).associate { "song:$it" to song("S$it") }, now = 100)
        assertEquals(10, SyncMerge.observe(many, emptyMap(), now = 200).records.count { it.value.alive })
    }

    @Test
    fun `primeira vez com a mesma musica nos dois vale a edicao mais recente`() {
        val old = SyncMerge.observe(SyncState(), mapOf("song:1" to song("velha", updatedAt = 10)), now = 500)
        val new = SyncMerge.observe(SyncState(), mapOf("song:1" to song("nova", updatedAt = 20)), now = 400)
        assertEquals("nova", SyncMerge.merge(old, new).field("title"))
    }
}
