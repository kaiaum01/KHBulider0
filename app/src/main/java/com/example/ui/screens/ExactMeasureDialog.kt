package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import java.util.Locale
import kotlin.math.abs

private fun String.metres() = trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() } ?: Float.NaN

@Composable
internal fun ExactMeasureDialog(
    project: RoomProject,
    selectedWall: WallSegment?,
    onDismiss: () -> Unit,
    onDraw: (PlanRequest) -> Unit,
) {
    val level = project.activeLevel()
    var mode by remember { mutableStateOf(DrawingMode.ROOM) }
    var width by remember { mutableStateOf("4") }
    var depth by remember { mutableStateOf("3,5") }
    var length by remember { mutableStateOf("2") }
    var angle by remember { mutableStateOf("0") }
    var distance by remember { mutableStateOf("1") }
    var reverse by remember { mutableStateOf(false) }
    var x by remember(mode) { mutableStateOf("0") }
    var z by remember(mode) { mutableStateOf("0") }
    var height by remember { mutableStateOf(level.heightM.toString().replace('.', ',')) }
    var thickness by remember { mutableStateOf("14") }
    var name by remember { mutableStateOf("") }
    var dimensions by remember { mutableStateOf(true) }
    val room = mode == DrawingMode.ROOM
    val parallel = mode == DrawingMode.PARALLEL
    val request = PlanRequest(
        mode = mode, x = x.metres(), z = z.metres(),
        length = when (mode) {
            DrawingMode.ROOM -> width.metres()
            DrawingMode.WALL -> length.metres()
            DrawingMode.PARALLEL -> abs(distance.metres()) * (if (reverse) -1f else 1f)
        },
        depth = if (room) depth.metres() else 0f,
        angle = if (mode == DrawingMode.WALL) angle.metres() else 0f,
        thickness = thickness.metres() / 100f, height = height.metres(),
        dimensions = dimensions, referenceId = selectedWall?.id, roomName = name,
    )
    val preview = remember(project, request) {
        runCatching { request.draft(project, "preview") }
    }
    val draft = preview.getOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Desenho por medidas") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    DrawingMode.entries.forEachIndexed { i, option ->
                        SegmentedButton(
                            selected = mode == option,
                            onClick = { mode = option },
                            shape = SegmentedButtonDefaults.itemShape(i, DrawingMode.entries.size),
                            icon = {},
                        ) { Text(option.title, style = MaterialTheme.typography.labelSmall) }
                    }
                }
                PlanPreview(project, selectedWall, draft)
                Text(
                    when {
                        draft == null -> preview.exceptionOrNull()?.message ?: "Confira as medidas."
                        room -> String.format(Locale("pt", "BR"), "%.2f m² entre eixos · %.2f m de perímetro",
                            request.length * request.depth, 2 * (request.length + request.depth))
                        else -> String.format(Locale("pt", "BR"), "Parede de %.2f m", draft.walls.first().length)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (draft == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
                if (draft != null && draft.reused > 0) {
                    Text("Paredes existentes mantidas: ${draft.reused}", style = MaterialTheme.typography.bodySmall)
                }
                when (mode) {
                    DrawingMode.ROOM -> {
                        OutlinedTextField(
                            value = name, onValueChange = { name = it.take(32) }, singleLine = true,
                            label = { Text("Nome para exibir com a área") }, modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Measure("Largura (m)", width) { width = it }
                            Measure("Profund. (m)", depth) { depth = it }
                        }
                    }
                    DrawingMode.WALL -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Measure("Extensão (m)", length) { length = it }
                            Measure("Ângulo (°)", angle) { angle = it }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            listOf("0", "90", "180", "270").forEach { a ->
                                TextButton(onClick = { angle = a }) { Text("$a°") }
                            }
                        }
                        if (selectedWall != null) {
                            TextButton(onClick = {
                                x = selectedWall.x2.toString()
                                z = selectedWall.z2.toString()
                            }) { Text("Partir do fim da parede selecionada") }
                        }
                    }
                    DrawingMode.PARALLEL -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Measure("Distância entre eixos (m)", distance) { distance = it }
                            TextButton(onClick = { reverse = !reverse }) { Text("Inverter lado") }
                        }
                    }
                }
                if (!parallel) {
                    Text(if (room) "Centro do cômodo" else "Início da parede", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Measure("X (m) →", x) { x = it }
                        Measure("Z (m) ↓", z) { z = it }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Measure("Espess. (cm)", thickness) { thickness = it }
                    Measure("Altura (m)", height) { height = it }
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = dimensions, onCheckedChange = { dimensions = it })
                    Text("Adicionar cotas", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = draft != null,
                onClick = { onDraw(request); onDismiss() },
                modifier = Modifier.testTag("studio_draw_exact"),
            ) { Text("Desenhar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun RowScope.Measure(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = change, singleLine = true,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun PlanPreview(project: RoomProject, reference: WallSegment?, draft: PlanDraft?) {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(124.dp)) {
        val scale = minOf(size.width / project.widthM, size.height / project.depthM) * 0.90f
        fun point(x: Float, z: Float) = center + Offset(x * scale, z * scale)
        drawRect(colors.outlineVariant, point(-project.widthM / 2, -project.depthM / 2),
            Size(project.widthM * scale, project.depthM * scale), style = Stroke(1.dp.toPx()))
        for (w in project.activeLevel().walls) {
            drawLine(if (w.id == reference?.id) colors.tertiary else colors.outline,
                point(w.x1, w.z1), point(w.x2, w.z2), maxOf(1.dp.toPx(), w.thickness * scale))
        }
        for (w in draft?.walls.orEmpty()) {
            drawLine(colors.primary, point(w.x1, w.z1), point(w.x2, w.z2), maxOf(2.dp.toPx(), w.thickness * scale))
            drawCircle(colors.primary, 3.dp.toPx(), point(w.x1, w.z1))
        }
    }
}
