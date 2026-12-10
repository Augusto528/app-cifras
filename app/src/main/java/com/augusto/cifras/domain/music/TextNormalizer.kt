package com.augusto.cifras.domain.music

import java.text.Normalizer

/** Normaliza texto para busca: minúsculas e sem acentos ("Canção" vira "cancao"). */
object TextNormalizer {
    private val MARKS = Regex("\\p{Mn}+")

    fun normalize(text: String): String =
        MARKS.replace(Normalizer.normalize(text.lowercase().trim(), Normalizer.Form.NFD), "")
}
