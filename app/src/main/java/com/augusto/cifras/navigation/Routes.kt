package com.augusto.cifras.navigation

import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

/** Editor de música. [songId] nulo cria uma música nova. */
@Serializable
data class SongEditorRoute(val songId: String? = null, val folderId: String? = null)

/**
 * Visualização de uma música. Com [setlistId], a tela navega pelas músicas do repertório
 * a partir da posição [startIndex].
 */
@Serializable
data class SongViewerRoute(
    val songId: String? = null,
    val setlistId: String? = null,
    val startIndex: Int = 0,
    /** Partitura em PDF, no lugar de [songId]. */
    val scoreId: String? = null,
    /** Toca a pasta inteira em sequência. */
    val folderId: String? = null,
)

/** Lista de repertórios. [create] abre direto a criação de um repertório novo. */
@Serializable
data class SetlistsRoute(val create: Boolean = false)

@Serializable
data class SetlistDetailRoute(val setlistId: String)

@Serializable
data object SettingsRoute

@Serializable
data object ChordDictionaryRoute

/** Importação de cifra. [sharedText] vem do compartilhamento do Android (link ou texto). */
@Serializable
data class ImportRoute(val sharedText: String? = null, val folderId: String? = null)

/** Navegador do app para buscar uma música no site e importá-la. */
@Serializable
data class WebImportRoute(val url: String, val folderId: String? = null)

/** Segue o palco de outro aparelho pela rede Wi-Fi. */
@Serializable
data object FollowStageRoute

/** Versão nova do app: baixar e instalar. */
@Serializable
data object UpdateRoute

/** Calendário com as tocadas e os ensaios. */
@Serializable
data object CalendarRoute
