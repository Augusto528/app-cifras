package com.augusto.cifras.importer.source

import com.augusto.cifras.importer.ImportDraft
import java.net.URI

/**
 * Uma origem de cifras na internet. Cada site tem seu adaptador; o resto do app só conhece
 * esta interface, então novas fontes entram sem mudar telas ou banco.
 */
interface ChordSheetSource {
    /** Nome mostrado ao usuário. */
    val name: String

    /**
     * Verdadeiro só quando o site oferece um meio autorizado de obter a cifra (API oficial ou
     * permissão explícita). Sem isso, o app nunca baixa a página: o usuário copia e cola.
     */
    val supportsDirectImport: Boolean

    fun matches(uri: URI): Boolean

    /** O que dá para saber só pelo endereço, sem acessar a internet (por exemplo, título e artista). */
    fun draftFromUrl(uri: URI): ImportDraft

    /** Endereço a abrir no navegador para o usuário copiar a cifra (por exemplo, a versão para impressão). */
    fun browserUrl(uri: URI): String = uri.toString()

    /** Instruções para trazer a cifra manualmente. */
    val manualSteps: List<String>
}

/** Resultado de interpretar um endereço digitado ou compartilhado. */
data class UrlMatch(val url: String, val source: ChordSheetSource, val draft: ImportDraft)

object SourceRegistry {

    /** Ordem importa: a primeira fonte que reconhecer o endereço é usada. */
    val sources: List<ChordSheetSource> = listOf(CifraClubSource, GenericWebSource)

    private val URL_REGEX = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    /** Encontra o primeiro endereço num texto (apps costumam compartilhar "título + link"). */
    fun findUrl(text: String): String? = URL_REGEX.find(text)?.value?.trimEnd('.', ',', ')', ']')

    fun match(url: String): UrlMatch? {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        if (uri.host.isNullOrBlank()) return null
        val source = sources.first { it.matches(uri) }
        return UrlMatch(url.trim(), source, source.draftFromUrl(uri))
    }
}
