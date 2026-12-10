package com.augusto.cifras.domain.music

/** Primeira letra maiúscula, sem mexer no resto ("am" vira "Am", "o pato" vira "O pato"). */
fun String.capitalizeFirst(): String = replaceFirstChar { if (it.isLowerCase()) it.titlecaseChar() else it }
