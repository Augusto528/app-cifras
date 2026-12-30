package com.augusto.cifras.importer.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourceRegistryTest {

    @Test
    fun cifraClubUrlGivesTitleAndArtist() {
        val match = SourceRegistry.match("https://www.cifraclub.com.br/joao-gilberto/o-pato/")!!
        assertEquals(CifraClubSource, match.source)
        assertEquals("O Pato", match.draft.title)
        assertEquals("Joao Gilberto", match.draft.artist)
    }

    @Test
    fun cifraClubPrintUrl() {
        val match = SourceRegistry.match("https://m.cifraclub.com.br/tom-jobim/garota-de-ipanema/imprimir.html")!!
        assertEquals("Garota de Ipanema", match.draft.title)
        assertEquals("Tom Jobim", match.draft.artist)
    }

    @Test
    fun otherSitesUseGenericSource() {
        assertEquals(GenericWebSource, SourceRegistry.match("https://exemplo.com/musica")!!.source)
    }

    @Test
    fun findsUrlInsideSharedText() {
        assertEquals(
            "https://www.cifraclub.com.br/joao-gilberto/o-pato/",
            SourceRegistry.findUrl("O Pato - João Gilberto https://www.cifraclub.com.br/joao-gilberto/o-pato/"),
        )
        assertNull(SourceRegistry.findUrl("sem link aqui"))
    }

    @Test
    fun cifraClubOpensPrintVersion() {
        val uri = java.net.URI("https://m.cifraclub.com.br/joao-gilberto/o-pato/#instrument=guitar")
        assertEquals("https://www.cifraclub.com.br/joao-gilberto/o-pato/imprimir.html", CifraClubSource.browserUrl(uri))
    }

    @Test
    fun findsEveryUrlInPastedList() {
        val text = """
            https://www.cifraclub.com.br/a/b/
            https://exemplo.com/musica, https://www.cifraclub.com.br/a/b/
        """
        assertEquals(listOf("https://www.cifraclub.com.br/a/b/", "https://exemplo.com/musica"), SourceRegistry.findUrls(text))
    }

    @Test
    fun cifraClubKeepsChosenKeyInPrintVersion() {
        val main = java.net.URI("https://www.cifraclub.com.br/banda-dom/cancao-de-pedro/#tabs=false&capo=0&key=7")
        val print = java.net.URI("https://www.cifraclub.com.br/banda-dom/cancao-de-pedro/imprimir.html?capo=0&keyShape=7&tabs=false")
        assertEquals(
            "https://www.cifraclub.com.br/banda-dom/cancao-de-pedro/imprimir.html?tabs=false&capo=0&keyShape=7",
            CifraClubSource.browserUrl(main),
        )
        assertEquals(
            "https://www.cifraclub.com.br/banda-dom/cancao-de-pedro/imprimir.html?capo=0&keyShape=7&tabs=false",
            CifraClubSource.browserUrl(print),
        )
    }

    @Test
    fun siteIsChosenByLink() {
        val mpm = SourceRegistry.match("https://musicasparamissa.com.br/musica/gloria-a-deus-ls/")!!
        assertEquals(MusicasParaMissaSource, mpm.source)
        assertEquals("Gloria a Deus Ls", mpm.draft.title)
        val banana = SourceRegistry.match("https://www.bananacifras.com/simplificada/a/angelo-la-serra/gloria-i")!!
        assertEquals(BananaCifrasSource, banana.source)
        assertEquals("Gloria I", banana.draft.title)
        assertEquals("Angelo La Serra", banana.draft.artist)
    }

    @Test
    fun percentInTheAddressDoesNotBreakTheLink() {
        assertEquals("100% Você", SourceRegistry.match("https://www.cifraclub.com.br/banda/100%25-você/")?.draft?.title)
    }
}
