package com.augusto.cifras.importer.web

import com.augusto.cifras.importer.text.TextImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ListenLinkTest {
    private val pre = "G       C\nQuando eu canto"

    @Test
    fun videoOfThePageBecomesTheListenLink() {
        val text = PageTextExtractor.build("Hino", "Banda", "Tom: G", pre, "", video = "dQw4w9WgXcQ")!!
        val draft = TextImporter.import(text)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", draft.listenUrl)
        assertEquals("Hino", draft.title)
        assertFalse(draft.body.contains("Ouvir"))
    }

    @Test
    fun invalidVideoIdIsIgnored() {
        val text = PageTextExtractor.build("Hino", "Banda", "", pre, "", video = "nada")!!
        assertNull(TextImporter.import(text).listenUrl)
    }

    @Test
    fun pastedTextWithoutLinkHasNone() {
        assertNull(TextImporter.import("Hino\nBanda\n\n$pre").listenUrl)
    }
}
