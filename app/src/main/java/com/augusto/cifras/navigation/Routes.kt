package com.augusto.cifras.navigation

import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

/** Editor de música. [songId] nulo cria uma música nova. */
@Serializable
data class SongEditorRoute(val songId: String? = null)

@Serializable
data class SongViewerRoute(val songId: String)
