package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.*
import com.example.export.DimensionRenderer
import java.util.Locale
import kotlin.math.floor
import kotlin.math.round

@Composable
internal fun HouseSketch(onCancel: () -> Unit, onCreate: (String, List<PlanPoint>) -> Unit) {
    var name by rememberSaveable { mutableStateOf("Minha casa") }
    var coordinates by rememberSaveable { mutableStateOf(floatArrayOf()) }
    val points = remember(coordinates) { coordinates.asList().chunked(2).map { PlanPoint(it[0], it[1]) } }
    val current by rememberUpdatedState(points)
    var closed by rememberSaveable { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    val error = remember(points) { points.outlineError() }
    val density = LocalDensity.current.density
    val rulers = remember(density) { DimensionRenderer(11f * density) }
    var scale by remember { mutableStateOf(22f * density) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val cancel = { if (points.isEmpty()) onCancel() else discard = true }
    Dialog(onDismissRequest = cancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = cancel) { Text("Sair") }
                OutlinedTextField(name, { name = it.take(60) }, singleLine = true,
                    modifier = Modifier.weight(1f), label = { Text("Nova planta") })
                TextButton(onClick = { scale = 22f * density; pan = Offset.Zero }) { Text("Centralizar") }
            }
            Text(
                when {
                    closed && error == null -> String.format(Locale.forLanguageTag("pt-BR"),
                        "%.2f m²  ·  %d paredes  ·  Arraste os cantos para ajustar", points.outlineArea(), points.size)
                    points.size < 3 -> "Toque para marcar os cantos. Use dois dedos para ampliar."
                    error != null -> error
                    else -> "Toque no primeiro ponto para fechar ou continue desenhando."
                }, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall,
                color = if (points.size >= 3 && error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Canvas(Modifier.weight(1f).fillMaxWidth().background(Color(0xFFF7FAF9))
                .pointerInput(density) {
                    fun origin() = Offset(size.width / 2f, size.height / 2f) + pan
                    detectTapGestures { tap ->
                        if (closed) return@detectTapGestures
                        val local = (tap - origin()) / scale
                        val point = PlanPoint(round(local.x * 4) / 4, round(local.y * 4) / 4)
                        if (current.size >= 3 && current.first().distance(point) * scale <= 12 * density) {
                            if (current.outlineError() == null) closed = true
                        } else if (point !in current) coordinates += floatArrayOf(point.x, point.z)
                    }
                }.pointerInput(density) {
                    awaitEachGesture {
                        val first = awaitFirstDown(requireUnconsumed = false)
                        var corner: Int? = null
                        var started = false
                        var remainder = Offset.Zero
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            val multiple = event.changes.count { it.pressed } > 1
                            if (!started && !multiple && (event.changes.first().position - first.position).getDistance() < viewConfiguration.touchSlop) continue
                            val centroid = event.calculateCentroid(useCurrent = false)
                            if (centroid == Offset.Unspecified) continue
                            val shift = event.calculatePan()
                            val zoom = event.calculateZoom()
                            event.changes.forEach { it.consume() }
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val local = (centroid - center - pan) / scale
                            if (!started) {
                                val down = (first.position - center - pan) / scale
                                val p = PlanPoint(down.x, down.y)
                                corner = current.indices.minByOrNull { current[it].distance(p) }
                                    ?.takeIf { current[it].distance(p) * scale <= 20 * density }
                                started = true
                            }
                            if (multiple) corner = null
                            val index = corner
                            if (index != null && index in current.indices) {
                                remainder += shift / scale
                                val dx = round(remainder.x * 4) / 4
                                val dz = round(remainder.y * 4) / 4
                                if (dx != 0f || dz != 0f) {
                                    coordinates = coordinates.copyOf().also {
                                        it[index * 2] += dx
                                        it[index * 2 + 1] += dz
                                    }
                                    remainder -= Offset(dx, dz)
                                }
                            } else {
                                val next = (scale * zoom).coerceIn(8 * density, 100 * density)
                                pan += shift + local * (scale - next)
                                scale = next
                            }
                        }
                    }
                }) {
                val origin = center + pan
                fun screen(p: PlanPoint) = origin + Offset(p.x, p.z) * scale
                val step = if (scale > 38 * density) scale / 4 else scale / 2
                fun grid(span: Float, start: Float, vertical: Boolean) {
                    var i = floor(-start / step).toInt()
                    while (start + i * step < span) {
                        val v = start + i * step
                        val color = if (i % (scale / step).toInt() == 0) Color(0xFFCDDCD9) else Color(0xFFE5ECEA)
                        if (vertical) drawLine(color, Offset(v, 0f), Offset(v, size.height))
                        else drawLine(color, Offset(0f, v), Offset(size.width, v))
                        i++
                    }
                }
                grid(size.width, origin.x, true)
                grid(size.height, origin.y, false)
                if (points.size >= 3 && error == null) {
                    drawPath(Path().apply {
                        points.forEachIndexed { i, p ->
                            val pos = screen(p)
                            if (i == 0) moveTo(pos.x, pos.y) else lineTo(pos.x, pos.y)
                        }
                        close()
                    }, Color(if (closed) 0x442B9E81 else 0x182B9E81))
                }
                points.forEachIndexed { i, p ->
                    val q = points[(i + 1) % points.size]
                    val ghost = !closed && i == points.lastIndex
                    if (!ghost || points.size >= 3) {
                        drawLine(if (ghost) Color(0xFF16856F) else Color(0xFF243F47), screen(p), screen(q),
                            if (ghost) 2.dp.toPx() else 5.dp.toPx(),
                            pathEffect = if (ghost) PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) else null)
                        rulers.draw(drawContext.canvas.nativeCanvas,
                            DimensionLine("edge", p.x, p.z, q.x, q.z, -16.dp.toPx() / scale),
                            origin.x, origin.y, scale)
                    }
                }
                points.forEachIndexed { i, p ->
                    drawCircle(Color(0xFF147864), if (i == 0) 9.dp.toPx() else 6.dp.toPx(), screen(p))
                    drawCircle(Color.White, 3.dp.toPx(), screen(p))
                }
            }
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(enabled = points.isNotEmpty(), onClick = {
                    if (closed) closed = false else coordinates = coordinates.copyOf(coordinates.size - 2)
                }) { Text(if (closed) "Reabrir" else "Voltar ponto") }
                Button(enabled = error == null, onClick = {
                    if (closed) onCreate(name, points) else closed = true
                }) { Text(if (closed) "Criar projeto" else "Fechar contorno") }
            }
        }
        if (discard) AlertDialog(
            onDismissRequest = { discard = false }, title = { Text("Descartar o desenho?") },
            confirmButton = { TextButton(onClick = onCancel) { Text("Descartar") } },
            dismissButton = { TextButton(onClick = { discard = false }) { Text("Continuar") } },
        )
    }
}
