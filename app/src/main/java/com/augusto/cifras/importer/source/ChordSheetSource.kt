package com.augusto.cifras.importer.source

import com.augusto.cifras.importer.ImportDraft
import com.augusto.cifras.importer.web.PageTextExtractor
import java.net.URI

/**
 * Um site de cifras. Cada site tem seu leitor; o resto do app só conhece esta interface, então
 * um site novo entra criando um objeto e pondo em [SourceRegistry.sources].
 */
interface ChordSheetSource {
    /** Nome mostrado ao usuário. */
    val name: String

    fun matches(uri: URI): Boolean

    /** O que dá para saber só pelo endereço, sem acessar a internet (por exemplo, título e artista). */
    fun draftFromUrl(uri: URI): ImportDraft

    /** Página a carregar para ler a cifra (por exemplo, a versão para impressão). */
    fun browserUrl(uri: URI): String = uri.toString()

    /** Script que lê a página carregada; o resultado vai para [PageTextExtractor.toImportText]. */
    val pageScript: String get() = PageTextExtractor.SCRIPT
}

/** Resultado de interpretar um endereço digitado ou compartilhado. */
data class UrlMatch(val url: String, val source: ChordSheetSource, val draft: ImportDraft) {
    /** Página que o app carrega para ler a cifra. */
    val pageUrl: String get() = runCatching { source.browserUrl(URI(url)) }.getOrDefault(url)
}

object SourceRegistry {

    /** O site é escolhido pelo endereço; a primeira fonte que reconhecer o link é usada. */
    val sources: List<ChordSheetSource> = listOf(CifraClubSource, MusicasParaMissaSource, BananaCifrasSource, GenericWebSource)

    private val URL_REGEX = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    /** Encontra o primeiro endereço num texto (apps costumam compartilhar "título + link"). */
    fun findUrl(text: String): String? = findUrls(text).firstOrNull()

    /** Todos os endereços de um texto, na ordem, sem repetir. */
    fun findUrls(text: String): List<String> =
        URL_REGEX.findAll(text).map { it.value.trimEnd('.', ',', ')', ']', ';') }.distinct().toList()

    fun match(url: String): UrlMatch? {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        if (uri.host.isNullOrBlank()) return null
        val source = sources.first { it.matches(uri) }
        return UrlMatch(url.trim(), source, source.draftFromUrl(uri))
    }
}
