package com.augusto.cifras.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters.nextOrSame
import java.time.temporal.TemporalAdjusters.previousOrSame

/** Cor litúrgica do dia. */
enum class LiturgicalColor(val label: String, val argb: Long) {
    GREEN("verde", 0xFF2E8B57),
    PURPLE("roxo", 0xFF6A1B9A),
    WHITE("branco", 0xFFFFFFFF),
    RED("vermelho", 0xFFC62828),
    ROSE("rosa", 0xFFF48FB1),
}

/** [feast]: domingo, festa ou solenidade; os outros dias só dizem o tempo litúrgico. [cycle]: ano A, B ou C. */
data class LiturgicalDay(val name: String, val color: LiturgicalColor, val feast: Boolean, val cycle: Char)

/**
 * Calendário litúrgico católico do Brasil, calculado no aparelho: domingos, solenidades e festas,
 * com as solenidades que aqui passam para o domingo (Epifania, Ascensão, São Pedro e São Paulo,
 * Assunção e Todos os Santos). Não traz memórias de santos nem festas próprias de cada diocese.
 */
object Liturgy {
    fun of(date: LocalDate): LiturgicalDay {
        val year = Year(date.year)
        val litYear = if (date < year.advent) date.year else date.year + 1
        val cycle = "CAB"[litYear % 3]
        year.feasts[date]?.let { (name, color) -> return LiturgicalDay(name, color, true, cycle) }
        val (name, color) = year.season(date)
        return LiturgicalDay(name, color, date.dayOfWeek == DayOfWeek.SUNDAY, cycle)
    }

    /** Páscoa pelo algoritmo de Meeus. */
    fun easter(y: Int): LocalDate {
        val a = y % 19
        val b = y / 100
        val c = y % 100
        val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
        val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val n = h + l - 7 * m + 114
        return LocalDate.of(y, n / 31, n % 31 + 1)
    }

    private class Year(val y: Int) {
        private fun day(month: Int, day: Int) = LocalDate.of(y, month, day)
        private fun LocalDate.sunday() = with(nextOrSame(DayOfWeek.SUNDAY))
        private val LocalDate.isSunday get() = dayOfWeek == DayOfWeek.SUNDAY

        val easter = easter(y)
        val advent: LocalDate = day(11, 27).sunday()
        private val ash = easter.minusDays(46)
        private val palm = easter.minusDays(7)
        private val pentecost = easter.plusDays(49)
        private val kingship = advent.minusDays(7)
        private val epiphany = day(1, 2).sunday()
        private val baptism = epiphany.plusDays(if (epiphany.dayOfMonth >= 7) 1 else 7)

        /** Do mais importante ao menos: num dia com duas celebrações, fica a primeira. */
        val feasts: Map<LocalDate, Pair<String, LiturgicalColor>> = buildMap {
            fun put(date: LocalDate, name: String, color: LiturgicalColor) { putIfAbsent(date, name to color) }
            val white = LiturgicalColor.WHITE
            val red = LiturgicalColor.RED
            val purple = LiturgicalColor.PURPLE

            put(easter, "Domingo de Páscoa", white)
            put(ash, "Quarta-feira de Cinzas", purple)
            put(palm, "Domingo de Ramos", red)
            put(easter.minusDays(3), "Quinta-feira Santa", white)
            put(easter.minusDays(2), "Sexta-feira da Paixão", red)
            put(easter.minusDays(1), "Sábado Santo e Vigília Pascal", white)
            put(easter.plusDays(42), "Ascensão do Senhor", white)
            put(pentecost, "Pentecostes", red)
            put(day(12, 25), "Natal do Senhor", white)
            put(epiphany, "Epifania do Senhor", white)

            put(day(1, 1), "Santa Maria, Mãe de Deus", white)
            put(pentecost.plusDays(7), "Santíssima Trindade", white)
            val corpus = easter.plusDays(60)
            val heart = easter.plusDays(68)
            put(corpus, "Corpus Christi", white)
            put(heart, "Sagrado Coração de Jesus", white)
            put(kingship, "Cristo Rei", white)
            val joseph = day(3, 19)
            put(if (joseph in palm..easter) palm.minusDays(1) else if (joseph.isSunday) joseph.plusDays(1) else joseph, "São José", white)
            val annunciation = day(3, 25)
            put(
                if (annunciation in palm..easter.plusDays(7)) easter.plusDays(8) else if (annunciation.isSunday) annunciation.plusDays(1) else annunciation,
                "Anunciação do Senhor", white,
            )
            val john = day(6, 24)
            put(if (john == corpus || john == heart) john.minusDays(1) else john, "Nascimento de São João Batista", white)
            put(day(6, 28).sunday(), "São Pedro e São Paulo", red)
            put(day(8, 15).sunday(), "Assunção de Nossa Senhora", white)
            put(day(10, 12), "Nossa Senhora Aparecida", white)
            put(day(11, 2), "Finados", purple)
            // Quando o domingo é Finados, Todos os Santos fica no próprio dia 1º.
            put(if (day(11, 2).isSunday) day(11, 1) else day(11, 1).sunday(), "Todos os Santos", white)
            put(day(12, 8), "Imaculada Conceição", white)

            put(baptism, "Batismo do Senhor", white)
            put(if (day(12, 25).isSunday) day(12, 30) else day(12, 26).sunday(), "Sagrada Família", white)
            put(day(2, 2), "Apresentação do Senhor", white)
            put(day(8, 6), "Transfiguração do Senhor", white)
            put(day(9, 14), "Exaltação da Santa Cruz", red)
            put(day(11, 9), "Dedicação da Basílica de Latrão", white)

            // Festas de santos: cedem o lugar ao domingo, à Semana Santa e à oitava da Páscoa.
            fun saint(month: Int, d: Int, name: String, color: LiturgicalColor) {
                val date = day(month, d)
                if (!date.isSunday && date !in palm..easter.plusDays(7)) put(date, name, color)
            }
            saint(1, 25, "Conversão de São Paulo", white)
            saint(2, 22, "Cátedra de São Pedro", white)
            saint(4, 25, "São Marcos", red)
            saint(5, 3, "São Filipe e São Tiago", red)
            saint(5, 14, "São Matias", red)
            saint(5, 31, "Visitação de Nossa Senhora", white)
            saint(7, 3, "São Tomé", red)
            saint(7, 22, "Santa Maria Madalena", white)
            saint(7, 25, "São Tiago", red)
            saint(8, 10, "São Lourenço", red)
            saint(8, 24, "São Bartolomeu", red)
            saint(9, 8, "Natividade de Nossa Senhora", white)
            saint(9, 21, "São Mateus", red)
            saint(9, 29, "São Miguel, São Gabriel e São Rafael", white)
            saint(10, 18, "São Lucas", red)
            saint(10, 28, "São Simão e São Judas", red)
            saint(11, 30, "Santo André", red)
            saint(12, 12, "Nossa Senhora de Guadalupe", white)
            saint(12, 26, "Santo Estêvão", red)
            saint(12, 27, "São João Evangelista", white)
            saint(12, 28, "Santos Inocentes", red)
        }

        /** Tempo litúrgico de um dia sem celebração própria. */
        fun season(date: LocalDate): Pair<String, LiturgicalColor> {
            fun week(from: LocalDate) = ChronoUnit.DAYS.between(from, date).toInt() / 7 + 1
            fun named(n: Int, season: String) = if (date.isSunday) "${n}º Domingo $season" else "${n}ª semana $season"
            return when {
                date > day(12, 25) || date < baptism -> "Tempo do Natal" to LiturgicalColor.WHITE
                date >= advent -> week(advent).let { n ->
                    named(n, "do Advento") to if (n == 3 && date.isSunday) LiturgicalColor.ROSE else LiturgicalColor.PURPLE
                }
                date in ash..easter -> when {
                    date > palm -> "Semana Santa" to LiturgicalColor.PURPLE
                    date < ash.plusDays(4) -> "Depois das Cinzas" to LiturgicalColor.PURPLE
                    else -> week(ash.plusDays(4)).let { n ->
                        named(n, "da Quaresma") to if (n == 4 && date.isSunday) LiturgicalColor.ROSE else LiturgicalColor.PURPLE
                    }
                }
                date in easter..pentecost ->
                    (if (date < easter.plusDays(7)) "Oitava da Páscoa" else named(week(easter), "da Páscoa")) to LiturgicalColor.WHITE
                date < ash -> named(week(baptism.with(previousOrSame(DayOfWeek.SUNDAY))), "do Tempo Comum") to LiturgicalColor.GREEN
                // Depois de Pentecostes, conta-se para trás: Cristo Rei é o 34º domingo.
                else -> (34 - ChronoUnit.DAYS.between(date.with(previousOrSame(DayOfWeek.SUNDAY)), kingship).toInt() / 7)
                    .let { named(it, "do Tempo Comum") } to LiturgicalColor.GREEN
            }
        }
    }
}
