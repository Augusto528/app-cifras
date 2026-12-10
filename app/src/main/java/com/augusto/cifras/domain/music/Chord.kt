package com.augusto.cifras.domain.music

/**
 * Um acorde interpretado: fundamental, sufixo (qualidade e extensões) e baixo opcional.
 * Exemplos: "F#m7" = (F#, "m7", null); "C/E" = (C, "", E); "C6/9" = (C, "6/9", null).
 */
data class Chord(
    val root: Note,
    val suffix: String = "",
    val bass: Note? = null,
) {
    override fun toString(): String = buildString {
        append(root)
        append(suffix)
        if (bass != null) append('/').append(bass)
    }

    val isMinor: Boolean
        get() = suffix.startsWith("m") && !suffix.startsWith("maj")
}
