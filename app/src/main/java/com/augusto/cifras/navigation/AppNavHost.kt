package com.augusto.cifras.navigation

import com.augusto.cifras.presentation.components.isShort
import androidx.compose.ui.graphics.vector.ImageVector
import com.augusto.cifras.presentation.importflow.CIFRA_CLUB_HOME
import com.augusto.cifras.presentation.components.isPresenter
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRail
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.appContainer
import androidx.compose.ui.platform.LocalContext
import com.augusto.cifras.presentation.theme.AccentTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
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
    val appSettings by LocalContext.current.appContainer.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
    // Cor de cada área; nulo (ainda carregando) mantém a do sistema.
    val songColor = appSettings?.accentColor
    val setlistColor = appSettings?.setlistAccentColor
    // Aba da tela inicial (cifras ou partituras), escolhida na barra de baixo.
    var showScores by rememberSaveable { mutableStateOf(false) }
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val tab = when {
        destination?.hasRoute<SetlistsRoute>() == true -> 2
        destination?.hasRoute<ChordDictionaryRoute>() == true -> 3
        destination?.hasRoute<LibraryRoute>() == true -> if (showScores) 1 else 0
        else -> null
    }
    val goTab: (Int) -> Unit = { t ->
        when (t) {
            0, 1 -> {
                showScores = t == 1
                navController.popBackStack(LibraryRoute, inclusive = false)
            }
            2 -> navController.navigate(SetlistsRoute()) { popUpTo<LibraryRoute>(); launchSingleTop = true }
            3 -> navController.navigate(ChordDictionaryRoute) { popUpTo<LibraryRoute>(); launchSingleTop = true }
        }
    }
    // Conteúdo compartilhado por outro app (por exemplo, o navegador) abre a importação.
    LaunchedEffect(sharedText) {
        if (!sharedText.isNullOrBlank()) {
            navController.navigate(ImportRoute(sharedText))
            onSharedTextConsumed()
        }
    }
    // Versão nova encontrada ao abrir: espera a tela inicial, para não interromper uma música.
    val updater = LocalContext.current.appContainer.updater
    val updateState by updater.state.collectAsStateWithLifecycle()
    val onLibrary = destination?.hasRoute<LibraryRoute>() == true
    LaunchedEffect(updateState.prompt, onLibrary) {
        if (updateState.prompt && onLibrary && sharedText.isNullOrBlank()) {
            navController.navigate(UpdateRoute) { launchSingleTop = true }
        }
    }
    // Tablet ou celular deitado: o menu vai para a lateral, e a lista ganha a altura toda.
    val screen = LocalConfiguration.current
    val sideMenu = (screen.screenWidthDp >= 840 || isShort()) && screen.screenWidthDp > screen.screenHeightDp
    // O dicionário de acordes fica só no apresentador; nas cifras, tocar num acorde continua mostrando o desenho.
    val tabs = if (isPresenter()) mainTabs else mainTabs.dropLast(1)
    val tabColor = when (tab) {
        0 -> songColor
        1 -> appSettings?.scoreAccentColor
        2 -> setlistColor
        else -> null
    }
    Scaffold(
        bottomBar = {
            if (tab != null && !sideMenu) AccentTheme(tabColor) { MainNavigationBar(tabs, tab, goTab) }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { outer ->
    Row(Modifier.padding(outer).consumeWindowInsets(outer)) {
    val railShown = tab != null && sideMenu
    if (tab != null && sideMenu) AccentTheme(tabColor) { MainNavigationRail(tabs, tab, goTab) }
    NavHost(
        navController = navController,
        startDestination = LibraryRoute,
        // O menu lateral já ocupa a margem do lado dele.
        modifier = Modifier.weight(1f).consumeWindowInsets(
            if (railShown) NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start) else WindowInsets(0, 0, 0, 0)
        ),
        // Mesmo esmaecer entre todas as abas (Cifras e Partituras usam o mesmo tempo).
        enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(com.augusto.cifras.presentation.library.TAB_FADE_MS)) },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(com.augusto.cifras.presentation.library.TAB_FADE_MS)) },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(com.augusto.cifras.presentation.library.TAB_FADE_MS)) },
        popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(com.augusto.cifras.presentation.library.TAB_FADE_MS)) },
    ) {
        composable<LibraryRoute> {
            LibraryScreen(
                onAddSong = { folder -> navController.navigate(SongEditorRoute(folderId = folder)) },
                onOpenSong = { id -> navController.navigate(SongViewerRoute(id)) },
                onOpenScore = { id -> navController.navigate(SongViewerRoute(scoreId = id)) },
                onEditSong = { id -> navController.navigate(SongEditorRoute(id)) },
                onCreateSetlist = { navController.navigate(SetlistsRoute(create = true)) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onImport = { folder -> navController.navigate(ImportRoute(folderId = folder)) },
                onPlayFolder = { id -> navController.navigate(SongViewerRoute(folderId = id)) },
                showScores = showScores,
                onShowScores = { showScores = it },
                onOpenSetlist = { id -> navController.navigate(SetlistDetailRoute(id)) },
                onPlaySetlist = { id -> navController.navigate(SongViewerRoute(setlistId = id)) },
                onFollowStage = { navController.navigate(FollowStageRoute) },
                onOpenCalendar = { navController.navigate(CalendarRoute) },
                onSearchWeb = { folder -> navController.navigate(WebImportRoute(CIFRA_CLUB_HOME, folder)) },
            )
        }
        composable<SongViewerRoute> { entry ->
            val route = entry.toRoute<SongViewerRoute>()
            AccentTheme(songColor) {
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
        }
        composable<SongEditorRoute> { entry ->
            val route = entry.toRoute<SongEditorRoute>()
            AccentTheme(songColor) {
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
        }
        composable<SetlistsRoute> { entry ->
            AccentTheme(setlistColor) {
            SetlistsScreen(
                startCreating = entry.toRoute<SetlistsRoute>().create,
                onBack = { navController.popBackStack() },
                onOpenSetlist = { id -> navController.navigate(SetlistDetailRoute(id)) },
                onPlaySetlist = { id -> navController.navigate(SongViewerRoute(setlistId = id)) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onOpenCalendar = { navController.navigate(CalendarRoute) },
            )
            }
        }
        composable<CalendarRoute> {
            AccentTheme(setlistColor) {
            com.augusto.cifras.presentation.calendar.CalendarScreen(
                onBack = { navController.popBackStack() },
                onOpenSetlist = { id -> navController.navigate(SetlistDetailRoute(id)) },
            )
            }
        }
        composable<SetlistDetailRoute> { entry ->
            val route = entry.toRoute<SetlistDetailRoute>()
            AccentTheme(setlistColor) {
            SetlistDetailScreen(
                setlistId = route.setlistId,
                onBack = { navController.popBackStack() },
                onPlay = { entry, index ->
                    navController.navigate(SongViewerRoute(entry.songId, route.setlistId, index, entry.scoreId))
                },
            )
            }
        }
        composable<ImportRoute> { entry ->
            val route = entry.toRoute<ImportRoute>()
            AccentTheme(songColor) {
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
        }
        composable<WebImportRoute> { entry ->
            val route = entry.toRoute<WebImportRoute>()
            AccentTheme(songColor) {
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
        }
        composable<ChordDictionaryRoute> {
            ChordDictionaryScreen(onBack = { navController.popBackStack() }, onOpenSettings = { navController.navigate(SettingsRoute) })
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
        composable<UpdateRoute> {
            com.augusto.cifras.presentation.update.UpdateScreen(onBack = { navController.popBackStack() })
        }
        composable<FollowStageRoute> {
            com.augusto.cifras.presentation.sync.FollowStageScreen(onBack = { navController.popBackStack() })
        }
    }
    }
    }
}

private val mainTabs = listOf(
    "Cifras" to Icons.Filled.LibraryMusic,
    "Partituras" to Icons.Filled.PictureAsPdf,
    "Repertórios" to Icons.AutoMirrored.Filled.QueueMusic,
    "Acordes" to Icons.Filled.MusicNote,
)

/** Os mesmos itens da barra de baixo, na lateral, para o tablet deitado. */
@Composable
private fun MainNavigationRail(tabs: List<Pair<String, ImageVector>>, selected: Int, onSelect: (Int) -> Unit) {
    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Spacer(Modifier.weight(1f))
        tabs.forEachIndexed { index, (label, icon) ->
            NavigationRailItem(
                selected = selected == index,
                onClick = { if (selected != index) onSelect(index) },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(label) },
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/** Barra fixa da parte de baixo: cifras, partituras, repertórios e acordes. */
@Composable
private fun MainNavigationBar(tabs: List<Pair<String, ImageVector>>, selected: Int, onSelect: (Int) -> Unit) {
    NavigationBar {
        tabs.forEachIndexed { index, (label, icon) ->
            NavigationBarItem(
                selected = selected == index,
                onClick = { if (selected != index) onSelect(index) },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(label) },
            )
        }
    }
}
