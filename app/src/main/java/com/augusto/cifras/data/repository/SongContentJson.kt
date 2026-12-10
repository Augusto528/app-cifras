package com.augusto.cifras.data.repository

import com.augusto.cifras.domain.model.SongContent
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
}
