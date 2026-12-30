package com.augusto.cifras.importer.source

import com.augusto.cifras.importer.ImportDraft
import java.net.URI

/** Cifra Club: lê a versão para impressão, que traz a cifra inteira sem menus. */
object CifraClubSource : ChordSheetSource {
    override val name = "Cifra Club"

    override fun matches(uri: URI): Boolean =
        uri.host?.lowercase()?.let { it == "cifraclub.com.br" || it.endsWith(".cifraclub.com.br") || it.endsWith("cifraclub.com") } == true

    override fun draftFromUrl(uri: URI): ImportDraft {
        // Formato: /artista/musica/ (às vezes seguido de "imprimir.html", "#tabs=..." etc.)
        val parts = uri.path.orEmpty().split('/').filter { it.isNotBlank() && !it.contains('.') }
        val artist = parts.getOrNull(0)?.let(::slugToTitle).orEmpty()
        val title = parts.getOrNull(1)?.let(::slugToTitle).orEmpty()
        return ImportDraft(title = title, artist = artist, sourceUrl = uri.toString())
    }

    /**
     * A versão para impressão mostra a cifra inteira, sem menus. O tom e o capotraste escolhidos
     * no site (no link da música vêm depois do "#", como `key=7`) seguem para ela; na impressão o
     * site chama o tom de `keyShape`.
     */
    override fun browserUrl(uri: URI): String {
        val parts = uri.path.orEmpty().split('/').filter { it.isNotBlank() && !it.contains('.') }
        if (parts.size < 2) return uri.toString()
        val params = linkedMapOf<String, String>()
        for (raw in listOfNotNull(uri.rawQuery, uri.rawFragment)) {
            raw.split('&').mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 && it[0].isNotBlank() } }
                .forEach { (k, v) -> params[k] = v }
        }
        params.remove("key")?.let { params.putIfAbsent("keyShape", it) }
        params.remove("instrument")
        val query = params.entries.joinToString("&") { "${it.key}=${it.value}" }
        return "https://www.cifraclub.com.br/${parts[0]}/${parts[1]}/imprimir.html" + if (query.isEmpty()) "" else "?$query"
    }
}

/** Qualquer outro site: leitura genérica (título, artista e blocos de cifra da página). */
object GenericWebSource : ChordSheetSource {
    override val name = "Outro site (leitura genérica)"
    override fun matches(uri: URI) = true
    override fun draftFromUrl(uri: URI) = ImportDraft(sourceUrl = uri.toString())
}

/** "joao-gilberto" vira "Joao Gilberto". Acentos não estão no endereço; o usuário pode corrigir na prévia. */
internal fun slugToTitle(slug: String): String =
    // O endereço já chega decodificado (URI.path); decodificar de novo quebraria com um "%" no nome.
    slug.replace('-', ' ')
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
