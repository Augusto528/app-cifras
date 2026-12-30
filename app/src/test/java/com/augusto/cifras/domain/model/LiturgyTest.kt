package com.augusto.cifras.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Datas conferidas com o calendário do Brasil em gcatholic.org, de 2024 a 2029. */
class LiturgyTest {
    private fun day(text: String) = Liturgy.of(LocalDate.parse(text))

    @Test fun movedFeastsOfBrazil() {
        val years = 2024..2029
        val expected = mapOf(
            "Epifania do Senhor" to listOf("01-07", "01-05", "01-04", "01-03", "01-02", "01-07"),
            "Batismo do Senhor" to listOf("01-08", "01-12", "01-11", "01-10", "01-09", "01-08"),
            "São José" to listOf("03-19", "03-19", "03-19", "03-19", "03-20", "03-19"),
            "Anunciação do Senhor" to listOf("04-08", "03-25", "03-25", "04-05", "03-25", "04-09"),
            "Ascensão do Senhor" to listOf("05-12", "06-01", "05-17", "05-09", "05-28", "05-13"),
            "Corpus Christi" to listOf("05-30", "06-19", "06-04", "05-27", "06-15", "05-31"),
            "Sagrado Coração de Jesus" to listOf("06-07", "06-27", "06-12", "06-04", "06-23", "06-08"),
            "São Pedro e São Paulo" to listOf("06-30", "06-29", "06-28", "07-04", "07-02", "07-01"),
            "Assunção de Nossa Senhora" to listOf("08-18", "08-17", "08-16", "08-15", "08-20", "08-19"),
            "Todos os Santos" to listOf("11-03", "11-01", "11-01", "11-07", "11-05", "11-04"),
            "Finados" to List(6) { "11-02" },
            "Imaculada Conceição" to List(6) { "12-08" },
            "Sagrada Família" to listOf("12-29", "12-28", "12-27", "12-26", "12-31", "12-30"),
            "Cristo Rei" to listOf("11-24", "11-23", "11-22", "11-21", "11-26", "11-25"),
            "1º Domingo do Advento" to listOf("12-01", "11-30", "11-29", "11-28", "12-03", "12-02"),
        )
        expected.forEach { (name, days) -> years.zip(days).forEach { (y, d) -> assertEquals("$y-$d", name, day("$y-$d").name) } }
    }

    @Test fun sundaysAndWeeksOf2026() {
        assertEquals("2º Domingo do Tempo Comum", day("2026-01-18").name)
        assertEquals("6º Domingo do Tempo Comum", day("2026-02-15").name)
        assertEquals("1º Domingo da Quaresma", day("2026-02-22").name)
        assertEquals(LiturgicalColor.ROSE, day("2026-03-15").color)
        assertEquals("2º Domingo da Páscoa", day("2026-04-12").name)
        assertEquals("10º Domingo do Tempo Comum", day("2026-06-07").name)
        assertEquals("33º Domingo do Tempo Comum", day("2026-11-15").name)
        assertEquals("10ª semana do Tempo Comum", day("2026-06-10").name)
        assertEquals("Semana Santa", day("2026-03-31").name)
        assertEquals('A', day("2026-06-07").cycle)
        assertEquals('B', day("2026-11-29").cycle)
    }

    @Test fun everyDayHasOneAnswer() {
        generateSequence(LocalDate.of(2020, 1, 1)) { it.plusDays(1) }.takeWhile { it.year < 2060 }.forEach {
            val n = Regex("^(\\d+)").find(Liturgy.of(it).name)?.value?.toInt()
            assertTrue("$it ${Liturgy.of(it).name}", n == null || n in 1..34)
        }
    }
}
