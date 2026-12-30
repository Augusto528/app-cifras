package com.augusto.cifras.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.augusto.cifras.appContainer
import kotlinx.coroutines.launch

/** Envolve o app e mostra "Excluída · Desfazer" depois de qualquer exclusão. */
@Composable
fun UndoHost(content: @Composable () -> Unit) {
    val container = LocalContext.current.appContainer
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        container.deletions.events.collect { event ->
            // Um aviso novo substitui o anterior; a exclusão anterior fica valendo.
            snackbar.currentSnackbarData?.dismiss()
            launch {
                val result = snackbar.showSnackbar(
                    message = event.message,
                    actionLabel = if (event.undo != null) "Desfazer" else null,
                    withDismissAction = true,
                    duration = if (event.undo != null) SnackbarDuration.Long else SnackbarDuration.Short,
                )
                val undo = event.undo
                if (result == SnackbarResult.ActionPerformed && undo != null) {
                    container.applicationScope.launch {
                        runCatching { undo() }.onFailure { container.deletions.notice("Não foi possível desfazer.") }
                    }
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        content()
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp),
        )
    }
}
