package com.augusto.cifras.domain.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Um item da biblioteca (cifra, partitura, repertório...) com a hora em que cada campo mudou.
 * Juntar campo a campo permite, por exemplo, corrigir a letra no celular enquanto o tablet muda o tom.
 */
@Serializable
data class SyncRecord(
    val fields: Map<String, JsonElement>,
    /** Hora (ms) da última mudança de cada campo. */
    val times: Map<String, Long>,
    /** Hora em que foi excluído; 0 = nunca. Uma mudança depois da exclusão traz o item de volta. */
    val deletedAt: Long = 0,
) {
    val alive: Boolean get() = (times.values.maxOrNull() ?: 0) >= deletedAt
}

/** Biblioteca de um aparelho, por "tipo:id". É o arquivo que cada aparelho grava no Drive. */
@Serializable
data class SyncState(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val records: Map<String, SyncRecord> = emptyMap(),
) {
    companion object {
        const val FORMAT = "cifras-sync"
        const val VERSION = 1
    }
}

object SyncMerge {
    /** Com mais itens que isto sumindo de uma vez e a biblioteca vazia, é banco perdido, não exclusão. */
    private const val MAX_WIPE = 3

    /** Marca com a hora [now] o que mudou na biblioteca ([local]) desde a última sincronização. */
    fun observe(state: SyncState, local: Map<String, JsonObject>, now: Long): SyncState {
        val alive = state.records.count { it.value.alive }
        if (local.isEmpty() && alive > MAX_WIPE) return state

        val out = state.records.toMutableMap()
        for ((key, fields) in local) {
            val old = state.records[key]
            // Item ou campo visto pela primeira vez: vale a data que ele já tinha, para a edição mais nova ganhar.
            val firstSeen = time(fields, "updatedAt") ?: time(fields, "createdAt") ?: 1L
            out[key] = when {
                old == null -> SyncRecord(fields, fields.mapValues { firstSeen })
                !old.alive -> SyncRecord(old.fields + fields, (old.times + fields).mapValues { maxOf(now, old.deletedAt + 1) }, old.deletedAt)
                else -> {
                    val changed = fields.filter { (name, value) -> old.fields[name] != value }
                    if (changed.isEmpty()) old
                    else old.copy(
                        fields = old.fields + changed,
                        times = old.times + changed.mapValues { (name, _) -> old.times[name]?.let { maxOf(now, it + 1) } ?: firstSeen },
                    )
                }
            }
        }
        for ((key, old) in state.records) {
            if (key !in local && old.alive) out[key] = old.copy(deletedAt = maxOf(now, (old.times.values.maxOrNull() ?: 0) + 1))
        }
        return state.copy(records = out)
    }

    /** Junta dois aparelhos: em cada campo vale a mudança mais recente. A ordem não altera o resultado. */
    fun merge(a: SyncState, b: SyncState): SyncState {
        val out = a.records.toMutableMap()
        for ((key, theirs) in b.records) out[key] = out[key]?.let { merge(it, theirs) } ?: theirs
        return a.copy(records = out)
    }

    private fun merge(a: SyncRecord, b: SyncRecord): SyncRecord {
        val fields = a.fields.toMutableMap()
        val times = a.times.toMutableMap()
        for ((name, value) in b.fields) {
            val mine = times[name] ?: -1
            val theirs = b.times[name] ?: 0
            // Empate: escolha fixa, para os dois aparelhos chegarem ao mesmo valor.
            if (theirs > mine || (theirs == mine && value.toString() > fields[name].toString())) {
                fields[name] = value
                times[name] = theirs
            }
        }
        return SyncRecord(fields, times, maxOf(a.deletedAt, b.deletedAt))
    }

    private fun time(fields: JsonObject, name: String): Long? = fields[name]?.jsonPrimitive?.longOrNull?.takeIf { it > 0 }
}
