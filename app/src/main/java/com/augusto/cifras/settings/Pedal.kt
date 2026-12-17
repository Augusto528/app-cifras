package com.augusto.cifras.settings

/** O que um botão do pedal faz. */
enum class PedalAction(val label: String) {
    NEXT_PAGE("Próxima página"),
    PREV_PAGE("Página anterior"),
    NEXT_SONG("Próxima música"),
    PREV_SONG("Música anterior"),
    TOGGLE_SCROLL("Ligar/desligar a rolagem"),
    TOGGLE_LINKED("Alternar cifra e partitura"),
    NONE("Nada"),
}

/**
 * Ajustes do pedal de virar página (pedais Bluetooth se apresentam como teclado). [keys] liga o
 * código de cada tecla (o keyCode do Android) a uma ação.
 */
data class PedalConfig(
    val keys: Map<Int, PedalAction> = DEFAULT_KEYS,
    /** Segurar o botão de página troca de música (próxima ou anterior). */
    val holdChangesSong: Boolean = false,
    /** Quanto da tela a cifra rola a cada página, em porcentagem. */
    val turnPercent: Int = 85,
    /** Nas partituras, virar meia página por vez (a metade de cima troca primeiro). */
    val scoreHalfTurn: Boolean = false,
    /** Ignora toques repetidos mais rápidos que isto, para não virar duas páginas sem querer. */
    val debounceMs: Int = 300,
) {
    fun actionFor(keyCode: Int): PedalAction? = keys[keyCode]

    fun encodeKeys(): String = keys.entries.joinToString(";") { "${it.key}=${it.value.name}" }

    companion object {
        // Códigos do Android: página abaixo/acima, setas, espaço, próxima/anterior de mídia, Enter.
        const val PAGE_DOWN = 93
        const val PAGE_UP = 92
        const val DPAD_UP = 19
        const val DPAD_DOWN = 20
        const val DPAD_LEFT = 21
        const val DPAD_RIGHT = 22
        const val SPACE = 62
        const val MEDIA_NEXT = 87
        const val MEDIA_PREVIOUS = 88
        const val ENTER = 66

        val DEFAULT_KEYS: Map<Int, PedalAction> = mapOf(
            PAGE_DOWN to PedalAction.NEXT_PAGE,
            DPAD_DOWN to PedalAction.NEXT_PAGE,
            DPAD_RIGHT to PedalAction.NEXT_PAGE,
            SPACE to PedalAction.NEXT_PAGE,
            MEDIA_NEXT to PedalAction.NEXT_PAGE,
            PAGE_UP to PedalAction.PREV_PAGE,
            DPAD_UP to PedalAction.PREV_PAGE,
            DPAD_LEFT to PedalAction.PREV_PAGE,
            MEDIA_PREVIOUS to PedalAction.PREV_PAGE,
        )

        val TURN_PERCENTS = listOf(50, 75, 85, 100)
        val DEBOUNCES = listOf(0, 300, 600)

        fun decodeKeys(text: String?): Map<Int, PedalAction> {
            if (text.isNullOrBlank()) return DEFAULT_KEYS
            return text.split(';').mapNotNull { part ->
                val (code, action) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
                val c = code.toIntOrNull() ?: return@mapNotNull null
                val a = PedalAction.entries.firstOrNull { it.name == action } ?: return@mapNotNull null
                c to a
            }.toMap()
        }

        /** Nome legível de uma tecla. */
        fun keyName(code: Int): String = when (code) {
            PAGE_DOWN -> "Page Down"
            PAGE_UP -> "Page Up"
            DPAD_UP -> "Seta para cima"
            DPAD_DOWN -> "Seta para baixo"
            DPAD_LEFT -> "Seta para a esquerda"
            DPAD_RIGHT -> "Seta para a direita"
            SPACE -> "Espaço"
            ENTER -> "Enter"
            MEDIA_NEXT -> "Próxima faixa"
            MEDIA_PREVIOUS -> "Faixa anterior"
            in 29..54 -> ('A' + (code - 29)).toString()
            in 7..16 -> ('0' + (code - 7)).toString()
            else -> "Tecla $code"
        }
    }
}
