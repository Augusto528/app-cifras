package com.augusto.cifras.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.augusto.cifras.presentation.chords.ChordDictionaryScreen
import com.augusto.cifras.presentation.editor.SongEditorScreen
import com.augusto.cifras.presentation.importflow.ImportScreen
import com.augusto.cifras.presentation.importflow.WebImportScreen
import com.augusto.cifras.presentation.library.LibraryScreen
import com.augusto.cifras.presentation.setlists.SetlistDetailScreen
import com.augusto.cifras.presentation.setlists.SetlistsScreen
import com.augusto.cifras.presentation.settings.SettingsScreen
import com.augusto.cifras.presentation.viewer.SongViewerScreen

@Composable
fun AppNavHost(
    sharedText: String? = null,
    onSharedTextConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    // Conteúdo compartilhado por outro app (por exemplo, o navegador) abre a importação.
    LaunchedEffect(sharedText) {
        if (!sharedText.isNullOrBlank()) {
            navController.navigate(ImportRoute(sharedText))
            onSharedTextConsumed()
        }
    }
    NavHost(navController = navController, startDestination = LibraryRoute) {
        composable<LibraryRoute> {
            LibraryScreen(
                onAddSong = { folder -> navController.navigate(SongEditorRoute(folderId = folder)) },
                onOpenSong = { id -> navController.navigate(SongViewerRoute(id)) },
                onOpenScore = { id -> navController.navigate(SongViewerRoute(scoreId = id)) },
                onEditSong = { id -> navController.navigate(SongEditorRoute(id)) },
                onOpenSetlists = { navController.navigate(SetlistsRoute()) },
                onCreateSetlist = { navController.navigate(SetlistsRoute(create = true)) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onImport = { folder -> navController.navigate(ImportRoute(folderId = folder)) },
                onOpenChords = { navController.navigate(ChordDictionaryRoute) },
                onPlayFolder = { id -> navController.navigate(SongViewerRoute(folderId = id)) },
            )
        }
        composable<SongViewerRoute> { entry ->
            val route = entry.toRoute<SongViewerRoute>()
            SongViewerScreen(
                songId = route.songId,
                scoreId = route.scoreId,
                setlistId = route.setlistId,
                startIndex = route.startIndex,
                folderId = route.folderId,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(SongEditorRoute(id)) },
            )
        }
        composable<SongEditorRoute> { entry ->
            val route = entry.toRoute<SongEditorRoute>()
            SongEditorScreen(
                songId = route.songId,
                folderId = route.folderId,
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
        composable<SetlistsRoute> { entry ->
            SetlistsScreen(
                startCreating = entry.toRoute<SetlistsRoute>().create,
                onBack = { navController.popBackStack() },
                onOpenSetlist = { id -> navController.navigate(SetlistDetailRoute(id)) },
            )
        }
        composable<SetlistDetailRoute> { entry ->
            val route = entry.toRoute<SetlistDetailRoute>()
            SetlistDetailScreen(
                setlistId = route.setlistId,
                onBack = { navController.popBackStack() },
                onPlay = { entry, index ->
                    navController.navigate(SongViewerRoute(entry.songId, route.setlistId, index, entry.scoreId))
                },
            )
        }
        composable<ImportRoute> { entry ->
            val route = entry.toRoute<ImportRoute>()
            ImportScreen(
                sharedText = route.sharedText,
                folderId = route.folderId,
                onBack = { navController.popBackStack() },
                onBrowse = { url -> navController.navigate(WebImportRoute(url, route.folderId)) },
                onSaved = { id ->
                    navController.navigate(SongViewerRoute(id)) {
                        popUpTo<ImportRoute> { inclusive = true }
                    }
                },
            )
        }
        composable<WebImportRoute> { entry ->
            val route = entry.toRoute<WebImportRoute>()
            WebImportScreen(
                startUrl = route.url,
                onClose = { navController.popBackStack() },
                onImported = { text ->
                    // Abre a prévia com o texto da página, no lugar do navegador e da tela anterior.
                    navController.navigate(ImportRoute(text, route.folderId)) {
                        popUpTo<WebImportRoute> { inclusive = true }
                    }
                },
            )
        }
        composable<ChordDictionaryRoute> {
            ChordDictionaryScreen(onBack = { navController.popBackStack() })
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
