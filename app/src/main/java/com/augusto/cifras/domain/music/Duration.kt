package com.augusto.cifras.domain.music

/** "3:30" → 210; "210" → 210. Vazio ou inválido → nulo. */
fun parseDuration(text: String): Int? {
    val t = text.trim()
    if (t.isEmpty()) return null
    val parts = t.split(':')
    val seconds = when (parts.size) {
        1 -> parts[0].toIntOrNull()
        2 -> {
            val m = parts[0].ifEmpty { "0" }.toIntOrNull()
            val s = parts[1].toIntOrNull()
            if (m == null || s == null || s >= 60) null else m * 60 + s
        }
        else -> null
    }
    return seconds?.takeIf { it in 10..3600 }
}

fun formatDuration(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)
