package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.KHBuilderUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun StudioHistoryDialog(
    state: KHBuilderUiState,
    onMove: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val current = state.activeProject ?: return
    val history = state.history
    val date = remember { SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()) }
    val versions = history.future + current + history.past.asReversed()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Histórico do projeto") },
        text = {
            Column {
                Text(
                    if (versions.size == 1) "As próximas edições aparecerão aqui."
                    else "Toque em uma etapa para voltar ou avançar. Uma nova edição substitui as etapas seguintes.",
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(versions.size) { index ->
                        val version = versions[index]
                        val steps = history.future.size - index
                        val level = version.activeLevel()
                        TextButton(
                            enabled = steps != 0,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onMove(steps); onDismiss() },
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                val label = when {
                                    steps == 0 -> "Atual"
                                    steps > 0 -> "Refazer +$steps"
                                    else -> "Voltar $steps"
                                }
                                Text("$label · ${date.format(Date(version.updatedAtMillis))}")
                                Text(
                                    "${level.name} · ${level.walls.size} paredes · ${level.items.size} móveis",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}
