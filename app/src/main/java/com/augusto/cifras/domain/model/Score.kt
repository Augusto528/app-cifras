package com.augusto.cifras.domain.model

/** Partitura em PDF guardada no app. Não tem acordes: é só para ler. */
data class Score(
    val id: String,
    val title: String,
    val artist: String,
    /** Nome do arquivo dentro da pasta de partituras do app. */
    val fileName: String,
    val pageCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val lastOpenedAt: Long? = null,
    /**
     * Anotações com a S Pen, por página (chave = número da página a partir de 0). As
     * coordenadas ficam em 1/40 da largura da página, então acompanham o zoom. O PDF não muda.
     */
    val ink: SongInk = SongInk.EMPTY,
    /** Última página aberta (a partir de 0). */
    val lastPage: Int? = null,
    /** Cortar as margens brancas ao mostrar. */
    val cropMargins: Boolean = false,
    /** Quantas vezes foi aberta para tocar, e quando foi a última. */
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val isFavorite: Boolean = false,
    /** Separador da tela inicial (nulo = "Outras"). */
    val groupId: String? = null,
    /** Páginas (a partir de 0) na ordem em que são tocadas, com repetições; vazia = a ordem do PDF. */
    val pageOrder: List<Int> = emptyList(),
) {
    /** Páginas a mostrar, num PDF com [pages] páginas. */
    fun playOrder(pages: Int): List<Int> = pageOrder.filter { it in 0 until pages }.ifEmpty { (0 until pages).toList() }
}
