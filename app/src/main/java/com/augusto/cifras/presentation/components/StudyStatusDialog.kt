package com.augusto.cifras.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.model.StudyStatus

/** Escolhe em que pé está a música: aprender, ensaiando ou pronta. */
@Composable
fun StudyStatusDialog(current: StudyStatus?, onPick: (StudyStatus?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Situação da música") },
        text = {
            Column {
                (listOf(null) + StudyStatus.entries).forEach { status ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected = status == current, role = Role.RadioButton, onClick = { onPick(status) }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = status == current, onClick = null)
                        Text(status?.label ?: "Sem situação", modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}
