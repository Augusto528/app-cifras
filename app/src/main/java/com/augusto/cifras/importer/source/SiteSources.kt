package com.augusto.cifras.importer.source

import com.augusto.cifras.importer.ImportDraft
import com.augusto.cifras.importer.web.PageTextExtractor
import java.net.URI

private fun URI.isHost(domain: String) = host?.lowercase()?.let { it == domain || it.endsWith(".$domain") } == true

private fun URI.pathParts() = path.orEmpty().split('/').filter { it.isNotBlank() }

/** Músicas para Missa: a cifra fica em `#div-cifra` e o título em `#titulo-musica`; não há artista. */
object MusicasParaMissaSource : ChordSheetSource {
    override val name = "Músicas para Missa"
    override fun matches(uri: URI) = uri.isHost("musicasparamissa.com.br")
    override fun draftFromUrl(uri: URI): ImportDraft {
        // /musica/gloria-a-deus-ls/
        val slug = uri.pathParts().let { if (it.firstOrNull() == "musica") it.getOrNull(1) else null }
        return ImportDraft(title = slug?.let(::slugToTitle).orEmpty(), sourceUrl = uri.toString())
    }
    override val pageScript = PageTextExtractor.script(title = "#titulo-musica", artist = "", key = "", pre = "#div-cifra")
}

/** Banana Cifras: endereços como /simplificada/a/artista/musica ou /a/artista/musica. */
object BananaCifrasSource : ChordSheetSource {
    override val name = "Banana Cifras"
    override fun matches(uri: URI) = uri.isHost("bananacifras.com")
    override fun draftFromUrl(uri: URI): ImportDraft {
        val parts = uri.pathParts()
        if (parts.size < 2) return ImportDraft(sourceUrl = uri.toString())
        return ImportDraft(
            title = slugToTitle(parts.last()),
            artist = slugToTitle(parts[parts.size - 2]),
            sourceUrl = uri.toString(),
        )
    }
}
