package com.augusto.cifras.domain.chords

/**
 * Monta um acorde somando intervalos, para a tela de consulta. O nome sai em notação brasileira
 * (C7M(9), Am7(11), D7(9-), F#m7(b5), G7(4), C5+, Bº7, D/F#).
 */
data class ChordBuilder(
    val root: String = "C",
    val quality: Quality = Quality.MAIOR,
    val seventh: Seventh? = null,
    val sixth: Boolean = false,
    val ninth: Alteration? = null,
    val eleventh: Alteration? = null,
    val thirteenth: Alteration? = null,
    val bass: String? = null,
) {
    enum class Quality { MAIOR, MENOR, DIMINUTO, MEIO_DIMINUTO, AUMENTADO, SUS4, SUS2 }
    enum class Seventh { MENOR, MAIOR }
    enum class Alteration(val mark: String) { JUSTA(""), BEMOL("-"), SUSTENIDO("+") }

    /** Escolher a mesma qualidade de novo volta para maior (exceto maior e menor, que trocam a terça). */
    fun withQuality(q: Quality): ChordBuilder = when (q) {
        Quality.MAIOR, Quality.MENOR -> copy(quality = q)
        else -> copy(quality = if (quality == q) Quality.MAIOR else q)
    }

    fun toggleSeventh(s: Seventh) = copy(seventh = if (seventh == s) null else s)
    fun toggleSixth() = copy(sixth = !sixth)
    fun toggleNinth(a: Alteration) = copy(ninth = if (ninth == a) null else a)
    fun toggleEleventh(a: Alteration) = copy(eleventh = if (eleventh == a) null else a)
    fun toggleThirteenth(a: Alteration) = copy(thirteenth = if (thirteenth == a) null else a)
    fun withBass(b: String?) = copy(bass = if (b == root) null else b)

    val symbol: String
        get() = buildString {
            append(root)
            val ext = mutableListOf<String>()
            ninth?.let { ext += "9${it.mark}" }
            eleventh?.let { ext += "11${it.mark}" }
            thirteenth?.let { ext += "13${it.mark}" }
            val hasSeventh = seventh != null
            when (quality) {
                Quality.MAIOR -> {}
                Quality.MENOR -> append("m")
                Quality.DIMINUTO -> append("º")
                Quality.MEIO_DIMINUTO -> append("m")
                Quality.AUMENTADO -> if (hasSeventh || sixth) ext.add(0, "5+") else append("5+")
                Quality.SUS4 -> if (hasSeventh || sixth) ext.add(0, "4") else append("4")
                Quality.SUS2 -> append("sus2")
            }
            if (sixth) append("6")
            when {
                quality == Quality.MEIO_DIMINUTO -> { append("7"); ext.add(0, "b5") }
                quality == Quality.DIMINUTO && seventh != null -> append("7")
                seventh == Seventh.MENOR -> append("7")
                seventh == Seventh.MAIOR -> append("7M")
            }
            if (ext.isNotEmpty()) append(ext.joinToString(",", "(", ")"))
            bass?.let { append('/').append(it) }
        }
}
