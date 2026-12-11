package com.augusto.cifras.importer.source

import com.augusto.cifras.importer.ImportDraft
import java.net.URI

/**
 * Cifra Club. Não há API pública ou mecanismo oficial de integração para terceiros, então o
 * app não baixa nem lê as páginas do site. O endereço serve só para preencher título e artista,
 * e a cifra é trazida pelo próprio usuário, copiando o texto no navegador.
 */
object CifraClubSource : ChordSheetSource {
    override val name = "Cifra Club"
    override val supportsDirectImport = false

    override fun matches(uri: URI): Boolean =
        uri.host?.lowercase()?.let { it == "cifraclub.com.br" || it.endsWith(".cifraclub.com.br") || it.endsWith("cifraclub.com") } == true

    override fun draftFromUrl(uri: URI): ImportDraft {
        // Formato: /artista/musica/ (às vezes seguido de "imprimir.html", "#tabs=..." etc.)
        val parts = uri.path.orEmpty().split('/').filter { it.isNotBlank() && !it.contains('.') }
        val artist = parts.getOrNull(0)?.let(::slugToTitle).orEmpty()
        val title = parts.getOrNull(1)?.let(::slugToTitle).orEmpty()
        return ImportDraft(title = title, artist = artist, sourceUrl = uri.toString())
    }

    /** A versão para impressão mostra a cifra inteira, sem menus, e é mais fácil de copiar. */
    override fun browserUrl(uri: URI): String {
        val parts = uri.path.orEmpty().split('/').filter { it.isNotBlank() && !it.contains('.') }
        return if (parts.size >= 2) "https://www.cifraclub.com.br/${parts[0]}/${parts[1]}/imprimir.html"
        else uri.toString()
    }

    override val manualSteps = listOf(
        "Toque em \"Abrir no navegador\". Abre a versão para impressão, com a cifra inteira.",
        "Na página, toque e segure numa palavra, escolha \"Selecionar tudo\" e depois \"Copiar\".",
        "Volte para este app e toque em \"Colar da área de transferência\".",
        "Confira a prévia e toque em \"Salvar na biblioteca\".",
    )
}

/** Qualquer outro site: sem download automático, mesmo fluxo de copiar e colar. */
object GenericWebSource : ChordSheetSource {
    override val name = "Site"
    override val supportsDirectImport = false
    override fun matches(uri: URI) = true
    override fun draftFromUrl(uri: URI) = ImportDraft(sourceUrl = uri.toString())
    override val manualSteps = listOf(
        "Toque em \"Abrir no navegador\".",
        "Selecione a cifra na página e toque em \"Copiar\".",
        "Volte para este app e toque em \"Colar da área de transferência\".",
    )
}

/** "joao-gilberto" vira "Joao Gilberto". Acentos não estão no endereço; o usuário pode corrigir na prévia. */
internal fun slugToTitle(slug: String): String =
    java.net.URLDecoder.decode(slug, "UTF-8")
        .replace('-', ' ')
        .trim()
        .split(Regex("\\s+"))
        .joinToString(" ") { word ->
            if (word.lowercase() in SMALL_WORDS) word.lowercase() else word.replaceFirstChar { it.uppercaseChar() }
        }
        .replaceFirstChar { it.uppercaseChar() }

private val SMALL_WORDS = setOf("de", "da", "do", "das", "dos", "e", "o", "a", "os", "as", "em", "no", "na")

/** Endereços do Cifra Club usados pelo navegador do app ao importar. */
object CifraClubImport {
    private val NOT_SONGS = setOf("estilos", "top", "busca", "academy", "news", "letras", "contribuir", "app", "cursos")

    /**
     * Versão para impressão da página de música aberta, ou nulo se não for uma página de música
     * do Cifra Club (ou se já for a versão para impressão).
     */
    fun printUrlFor(url: String?): String? {
        val uri = runCatching { URI(url ?: return null) }.getOrNull() ?: return null
        if (!CifraClubSource.matches(uri)) return null
        val path = uri.path.orEmpty()
        if (path.contains("imprimir")) return null
        val parts = path.split('/').filter { it.isNotBlank() && !it.contains('.') }
        if (parts.size != 2 || parts[0] in NOT_SONGS) return null
        return CifraClubSource.browserUrl(uri)
    }
}
