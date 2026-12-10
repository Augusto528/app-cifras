package com.augusto.cifras.domain.music

/**
 * Reconhece símbolos de acorde em notação popular (a usada em cifras brasileiras).
 *
 * Aceita: maiores e menores, sétimas, extensões (9, 11, 13, add9, 7(9), 7(b13)), suspensos,
 * diminutos (dim, º, °), meio-diminutos (m7(b5), ø), aumentados (aug, +, 5+), inversões e
 * baixos diferentes da fundamental (C/E, D/F#), sustenidos e bemóis (inclusive ♯ e ♭).
 */
object ChordParser {

    private val CHORD_REGEX = Regex("^([A-G])([#b♯♭]?)(.*?)(?:/([A-G])([#b♯♭]?))?$")

    /**
     * Tokens permitidos no sufixo. A ordem importa: palavras mais longas primeiro.
     * Um sufixo só é válido se puder ser escrito inteiro com estes tokens.
     */
    private val SUFFIX_REGEX = Regex(
        "^(?:maj|min|dim|aug|sus|add|alt|omit|no|M|m|º|°|ø|Δ|\\+|-|[0-9]|[()#b♯♭/,.])*$"
    )

    fun parse(symbol: String?): Chord? {
        if (symbol.isNullOrBlank()) return null
        val text = symbol.trim()
        val match = CHORD_REGEX.matchEntire(text) ?: return null
        val (rootLetter, rootAcc, suffix, bassLetter, bassAcc) = match.destructured
        if (!SUFFIX_REGEX.matches(suffix)) return null
        if (!isPlausibleSuffix(suffix)) return null
        val root = Note.parse(rootLetter + rootAcc) ?: return null
        val bass = if (bassLetter.isNotEmpty()) Note.parse(bassLetter + bassAcc) ?: return null else null
        return Chord(root, suffix, bass)
    }

    fun isChord(symbol: String): Boolean = parse(symbol) != null

    /** Evita aceitar palavras que só por acaso cabem na gramática, como "Em-" ou "A(". */
    private fun isPlausibleSuffix(suffix: String): Boolean {
        var depth = 0
        for (c in suffix) {
            when (c) {
                '(' -> depth++
                ')' -> if (--depth < 0) return false
            }
        }
        if (depth != 0) return false
        if (suffix.endsWith("/") || suffix.endsWith(",") || suffix.endsWith(".")) return false
        if (suffix.startsWith("/") || suffix.startsWith(",")) return false
        return true
    }
}
