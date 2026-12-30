package com.augusto.cifras.data.repository

import com.augusto.cifras.domain.model.ScoreMarker
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.model.SongInk
import kotlinx.serialization.json.Json

/** Serialização do conteúdo da cifra. Tolerante a campos novos para facilitar evoluções. */
object SongContentJson {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        classDiscriminator = "kind"
    }

    fun encode(content: SongContent): String = json.encodeToString(SongContent.serializer(), content)

    fun decode(text: String): SongContent =
        if (text.isBlank()) SongContent.EMPTY else json.decodeFromString(SongContent.serializer(), text)

    fun encodeInk(ink: SongInk): String = if (ink.isEmpty) "" else json.encodeToString(SongInk.serializer(), ink)

    /** Texto vazio ou ilegível vira "sem anotações", sem derrubar a tela. */
    fun decodeInk(text: String): SongInk =
        if (text.isBlank()) SongInk.EMPTY
        else runCatching { json.decodeFromString(SongInk.serializer(), text) }.getOrDefault(SongInk.EMPTY)

    fun encodeMarkers(markers: List<ScoreMarker>): String = if (markers.isEmpty()) "" else json.encodeToString(markers)

    fun decodeMarkers(text: String): List<ScoreMarker> =
        if (text.isBlank()) emptyList() else runCatching { json.decodeFromString<List<ScoreMarker>>(text) }.getOrDefault(emptyList())
}
