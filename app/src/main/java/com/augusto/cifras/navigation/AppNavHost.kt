package com.augusto.cifras.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.augusto.cifras.presentation.editor.SongEditorScreen
import com.augusto.cifras.presentation.library.LibraryScreen

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = LibraryRoute) {
        composable<LibraryRoute> {
            LibraryScreen(
                onAddSong = { navController.navigate(SongEditorRoute()) },
                onOpenSong = { id -> navController.navigate(SongEditorRoute(id)) },
            )
        }
        composable<SongEditorRoute> { entry ->
            val route = entry.toRoute<SongEditorRoute>()
            SongEditorScreen(
                songId = route.songId,
                onClose = { navController.popBackStack() },
            )
        }
    }
}
