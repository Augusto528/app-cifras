package com.augusto.cifras.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.augusto.cifras.presentation.editor.SongEditorScreen
import com.augusto.cifras.presentation.library.LibraryScreen
import com.augusto.cifras.presentation.setlists.SetlistDetailScreen
import com.augusto.cifras.presentation.setlists.SetlistsScreen
import com.augusto.cifras.presentation.settings.SettingsScreen
import com.augusto.cifras.presentation.viewer.SongViewerScreen

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = LibraryRoute) {
        composable<LibraryRoute> {
            LibraryScreen(
                onAddSong = { navController.navigate(SongEditorRoute()) },
                onOpenSong = { id -> navController.navigate(SongViewerRoute(id)) },
                onEditSong = { id -> navController.navigate(SongEditorRoute(id)) },
                onOpenSetlists = { navController.navigate(SetlistsRoute) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
        }
        composable<SongViewerRoute> { entry ->
            val route = entry.toRoute<SongViewerRoute>()
            SongViewerScreen(
                songId = route.songId,
                setlistId = route.setlistId,
                startIndex = route.startIndex,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(SongEditorRoute(id)) },
            )
        }
        composable<SongEditorRoute> { entry ->
            val route = entry.toRoute<SongEditorRoute>()
            SongEditorScreen(
                songId = route.songId,
                onClose = { navController.popBackStack() },
                onSaved = { id ->
                    if (route.songId == null) {
                        // Música nova: abre a visualização no lugar do editor.
                        navController.navigate(SongViewerRoute(id)) {
                            popUpTo<SongEditorRoute> { inclusive = true }
                        }
                    } else {
                        navController.popBackStack()
                    }
                },
                onDeleted = { navController.popBackStack(LibraryRoute, inclusive = false) },
            )
        }
        composable<SetlistsRoute> {
            SetlistsScreen(
                onBack = { navController.popBackStack() },
                onOpenSetlist = { id -> navController.navigate(SetlistDetailRoute(id)) },
            )
        }
        composable<SetlistDetailRoute> { entry ->
            val route = entry.toRoute<SetlistDetailRoute>()
            SetlistDetailScreen(
                setlistId = route.setlistId,
                onBack = { navController.popBackStack() },
                onPlay = { songId, index ->
                    navController.navigate(SongViewerRoute(songId, route.setlistId, index))
                },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
