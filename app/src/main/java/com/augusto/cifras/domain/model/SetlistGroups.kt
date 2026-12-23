package com.augusto.cifras.domain.model

import java.text.Normalizer

/** Qual parte da lista de repertórios mostrar. */
enum class SetlistWhen { ALL, UPCOMING, ARCHIVED }

/** Repertórios separados para a tela: próximos (por data), sem data e arquivados (já passaram). */
data class SetlistGroups(
    val upcoming: List<Setlist>,
    val undated: List<Setlist>,
    val archived: List<Setlist>,
) {
    val isEmpty: Boolean get() = upcoming.isEmpty() && undated.isEmpty() && archived.isEmpty()

    companion object {
        /**
         * [today] em dias desde 1970-01-01. Um repertório do dia de hoje ainda é "próximo".
         * A pesquisa procura no nome, sem ligar para acentos e maiúsculas.
         */
        fun of(setlists: List<Setlist>, today: Long, query: String = "", show: SetlistWhen = SetlistWhen.ALL): SetlistGroups {
            val words = normalize(query).split(' ').filter { it.isNotEmpty() }
            val found = setlists.filter { s -> words.all { normalize(s.name).contains(it) } }
            val upcoming = found.filter { it.eventDate != null && it.eventDate >= today }
                .sortedWith(compareBy<Setlist> { it.eventDate }.thenBy { normalize(it.name) })
            val undated = found.filter { it.eventDate == null }.sortedBy { normalize(it.name) }
            val archived = found.filter { it.eventDate != null && it.eventDate < today }
                .sortedWith(compareByDescending<Setlist> { it.eventDate }.thenBy { normalize(it.name) })
            return when (show) {
                SetlistWhen.ALL -> SetlistGroups(upcoming, undated, archived)
                SetlistWhen.UPCOMING -> SetlistGroups(upcoming, emptyList(), emptyList())
                SetlistWhen.ARCHIVED -> SetlistGroups(emptyList(), emptyList(), archived)
            }
        }

        /** "Faltam 9 dias"; nulo para hoje, amanhã (a data já diz) e dias que passaram. */
        fun countdown(day: Long, today: Long): String? = (day - today).takeIf { it >= 2 }?.let { "Faltam $it dias" }

        /** "1h 05min", "45 min"; nulo quando nenhuma música tem duração salva. */
        fun duration(totalSeconds: Int): String? {
            if (totalSeconds <= 0) return null
            val minutes = (totalSeconds + 30) / 60
            return if (minutes >= 60) "%dh %02dmin".format(minutes / 60, minutes % 60) else "$minutes min"
        }

        private fun normalize(text: String): String =
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").trim()
    }
}
