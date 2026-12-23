package com.augusto.cifras.data.export

import com.augusto.cifras.domain.export.ExportSong
import com.augusto.cifras.domain.model.SongContent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExportJobTest {
    private val song = ExportSong("Hino", "", null, null, SongContent())
    private val score = PdfItem.ScoreItem("Hino", File("hino.pdf"))

    private fun hasScores(vararg items: PdfItem) = ExportJob("Culto", "Culto", items.toList()).hasScores

    @Test
    fun `reconhece partitura solta e partitura ligada a cifra`() {
        assertFalse(hasScores(PdfItem.SongItem(song)))
        assertTrue(hasScores(PdfItem.SongItem(song, score)))
        assertTrue(hasScores(PdfItem.SongItem(song), score))
    }
}
