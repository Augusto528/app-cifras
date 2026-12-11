package com.augusto.cifras.importer

/** Rascunho de uma música importada, sempre revisado pelo usuário antes de salvar. */
data class ImportDraft(
    val title: String = "",
    val artist: String = "",
    val key: String = "",
    val capo: Int = 0,
    val tuning: String = "",
    /** Cifra em texto "acordes sobre a letra", pronta para editar. */
    val body: String = "",
    val sourceUrl: String? = null,
    /** Link para ouvir a música (vídeo que a página mostra), editável antes de salvar. */
    val listenUrl: String? = null,
)
