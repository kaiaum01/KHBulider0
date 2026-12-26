package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.data.model.DimensionLine
import com.example.export.DimensionRenderer
import androidx.compose.ui.platform.LocalDensity
import com.example.data.model.OpeningType
import com.example.data.model.RoomProject
import com.example.data.model.WallSegment
import com.example.ui.PlanTool
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private enum class InferenceAxis { NONE, X_RED, Z_GREEN }

private data class SnapResult(
    val point: Offset,
    val isEndpoint: Boolean = false,
    val axis: InferenceAxis = InferenceAxis.NONE,
)

@Composable
fun FloorplanEditor2D(
    project: RoomProject,
    catalogMap: Map<String, CatalogItem>,
    activeTool: PlanTool,
    selectedInstanceId: String?,
    selectedWallId: String?,
    selectedOpeningId: String?,
    selectedLabelId: String?,
    selectedDimensionId: String?,
    snapToGrid: Boolean,
    onSelectFurniture: (String?) -> Unit,
    onSelectWall: (String?) -> Unit,
    onSelectOpening: (String?) -> Unit,
    onSelectLabel: (String?) -> Unit,
    onSelectDimension: (String?) -> Unit,
    onMoveItem: (instanceId: String, x: Float, z: Float) -> Unit,
    onMoveEnd: () -> Unit,
    onAddWall: (Float, Float, Float, Float) -> Unit,
    onAddRoomBox: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onAddOpening: (wallId: String, t: Float, type: OpeningType) -> Unit,
    onAddDimension: (Float, Float, Float, Float) -> Unit,
    onEditDimension: (DimensionLine) -> Unit,
    onRequestLabel: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val primaryColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.secondary
    val floorColor = Color(project.floorStyle.baseHex)
    val gridColor = Color(project.floorStyle.gridHex)
    val inkColor = MaterialTheme.colorScheme.onSurface

    val axisRed = Color(0xFFD94A4A)
    val axisGreen = Color(0xFF4CA86B)
    val inferenceBlue = Color(0xFF3E95D3)

    val density = LocalDensity.current.density
    val rulers = remember(density) { DimensionRenderer(11.5f * density) }
    var movingDimension by remember(project.id, project.activeLevelId) { mutableStateOf<DimensionLine?>(null) }
    var grabOffset by remember { mutableStateOf(0f) }
    fun hitDimension(room: RoomProject, x: Float, z: Float, ppm: Float): DimensionLine? {
        var best: DimensionLine? = null
        var distance = 9 * density
        for (dim in room.activeLevel().dimensions.asReversed()) {
            val hit = rulers.hitDistancePx(dim, x, z, ppm)
            if (hit < distance) {
                best = dim
                distance = hit
            }
        }
        return best
    }

    val currentProject by rememberUpdatedState(project)
    val currentCatalog by rememberUpdatedState(catalogMap)
    val currentTool by rememberUpdatedState(activeTool)
    val currentSnap by rememberUpdatedState(snapToGrid)

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableStateOf(0f) }
    var dragOffsetZ by remember { mutableStateOf(0f) }

    // SketchUp-style drag/tap preview state
    var pendingStart by remember(project.id, project.activeLevelId, activeTool) { mutableStateOf<Offset?>(null) }
    var dragStartWorld by remember(project.id, project.activeLevelId, activeTool) { mutableStateOf<Offset?>(null) }
    var dragCurrentWorld by remember(project.id, project.activeLevelId, activeTool) { mutableStateOf<SnapResult?>(null) }

    if (
        activeTool != PlanTool.WALL &&
        activeTool != PlanTool.DIMENSION &&
        activeTool != PlanTool.ROOM_BOX
    ) {
        if (pendingStart != null) pendingStart = null
        if (dragStartWorld != null) {
            dragStartWorld = null
            dragCurrentWorld = null
        }
    }

    fun computeMetrics(size: IntSize, room: RoomProject): Triple<Float, Float, Float> {
        val padPx = 36f * density
        val availW = (size.width - padPx * 2f).coerceAtLeast(100f)
        val availH = (size.height - padPx * 2f).coerceAtLeast(100f)
        val ppm = min(availW / room.widthM, availH / room.depthM)
        return Triple(ppm, size.width * 0.5f, size.height * 0.5f)
    }

    fun snapWorld(wx: Float, wz: Float, room: RoomProject, anchor: Offset? = null): SnapResult {
        val lvl = room.activeLevel()
        var bestEndpoint: Offset? = null
        var bestDist = 0.34f
        for (w in lvl.walls) {
            val d1 = hypot(wx - w.x1, wz - w.z1)
            if (d1 < bestDist) {
                bestDist = d1
                bestEndpoint = Offset(w.x1, w.z1)
            }
            val d2 = hypot(wx - w.x2, wz - w.z2)
            if (d2 < bestDist) {
                bestDist = d2
                bestEndpoint = Offset(w.x2, w.z2)
            }
        }
        if (bestEndpoint != null) {
            val axis = if (anchor != null) {
                when {
                    abs(bestEndpoint.y - anchor.y) < 0.08f -> InferenceAxis.X_RED
                    abs(bestEndpoint.x - anchor.x) < 0.08f -> InferenceAxis.Z_GREEN
                    else -> InferenceAxis.NONE
                }
            } else InferenceAxis.NONE
            return SnapResult(bestEndpoint, isEndpoint = true, axis = axis)
        }

        var sx = if (currentSnap) Math.round(wx * 4f) / 4f else wx
        var sz = if (currentSnap) Math.round(wz * 4f) / 4f else wz
        var axis = InferenceAxis.NONE
        if (anchor != null && currentTool != PlanTool.ROOM_BOX) {
            if (abs(sz - anchor.y) < 0.22f) {
                sz = anchor.y
                axis = InferenceAxis.X_RED
            } else if (abs(sx - anchor.x) < 0.22f) {
                sx = anchor.x
                axis = InferenceAxis.Z_GREEN
            }
        }
        return SnapResult(Offset(sx, sz), isEndpoint = false, axis = axis)
    }

    fun projectPointToWall(wx: Float, wz: Float, wall: WallSegment): Pair<Float, Float> {
        val dx = wall.x2 - wall.x1
        val dz = wall.z2 - wall.z1
        val lenSq = dx * dx + dz * dz
        if (lenSq < 1e-5f) return 0.5f to Float.MAX_VALUE
        val t = (((wx - wall.x1) * dx + (wz - wall.z1) * dz) / lenSq).coerceIn(0f, 1f)
        val px = wall.x1 + dx * t
        val pz = wall.z1 + dz * t
        return t to hypot(wx - px, wz - pz)
    }

    fun hitFurniture(wx: Float, wz: Float, room: RoomProject): String? {
        val lvl = room.activeLevel()
        for (item in lvl.items.asReversed()) {
            val cat = currentCatalog[item.modelId]
            val halfW = ((cat?.widthM ?: 0.6f) * item.scale * 0.5f).coerceAtLeast(0.28f)
            val halfD = ((cat?.depthM ?: 0.6f) * item.scale * 0.5f).coerceAtLeast(0.28f)
            val rad = Math.toRadians(-item.rotationDeg.toDouble())
            val dx = wx - item.x
            val dz = wz - item.z
            val lx = (dx * cos(rad) - dz * sin(rad)).toFloat()
            val lz = (dx * sin(rad) + dz * cos(rad)).toFloat()
            if (abs(lx) <= halfW && abs(lz) <= halfD) return item.instanceId
        }
        return null
    }

    fun hitWall(wx: Float, wz: Float, room: RoomProject): Pair<WallSegment, Float>? {
        val lvl = room.activeLevel()
        var best: Pair<WallSegment, Float>? = null
        var bestDist = 0.44f
        for (w in lvl.walls) {
            val (t, dist) = projectPointToWall(wx, wz, w)
            if (dist < bestDist) {
                bestDist = dist
                best = w to t
            }
        }
        return best
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(project.id, project.activeLevelId, activeTool) {
                    detectTapGestures { tap ->
                        if (canvasSize.width == 0) return@detectTapGestures
                        val room = currentProject
                        val lvl = room.activeLevel()
                        val (ppm, cx, cy) = computeMetrics(canvasSize, room)
                        val rawX = (tap.x - cx) / ppm
                        val rawZ = (tap.y - cy) / ppm

                        when (currentTool) {
                            PlanTool.WALL -> {
                                val start = pendingStart
                                val snap = snapWorld(rawX, rawZ, room, anchor = start)
                                if (start == null) {
                                    pendingStart = snap.point
                                } else {
                                    onAddWall(start.x, start.y, snap.point.x, snap.point.y)
                                    pendingStart = null
                                }
                            }
                            PlanTool.ROOM_BOX -> {
                                val start = pendingStart
                                val snap = snapWorld(rawX, rawZ, room, anchor = start)
                                if (start == null) {
                                    pendingStart = snap.point
                                } else {
                                    onAddRoomBox(start.x, start.y, snap.point.x, snap.point.y)
                                    pendingStart = null
                                }
                            }
                            PlanTool.PUSH_PULL -> {
                                hitWall(rawX, rawZ, room)?.let { (wall, _) ->
                                    onSelectWall(wall.id)
                                } ?: onSelectWall(null)
                            }
                            PlanTool.DOOR -> {
                                hitWall(rawX, rawZ, room)?.let { (wall, t) ->
                                    onAddOpening(wall.id, t, OpeningType.DOOR)
                                }
                            }
                            PlanTool.WINDOW -> {
                                hitWall(rawX, rawZ, room)?.let { (wall, t) ->
                                    onAddOpening(wall.id, t, OpeningType.WINDOW)
                                }
                            }
                            PlanTool.DIMENSION -> {
                                val start = pendingStart
                                val snap = snapWorld(rawX, rawZ, room, anchor = start)
                                if (start == null) {
                                    pendingStart = snap.point
                                } else {
                                    onAddDimension(start.x, start.y, snap.point.x, snap.point.y)
                                    pendingStart = null
                                }
                            }
                            PlanTool.LABEL -> {
                                val snap = snapWorld(rawX, rawZ, room)
                                onRequestLabel(snap.point.x, snap.point.y)
                            }
                            PlanTool.SELECT -> {
                                val dimension = hitDimension(room, rawX, rawZ, ppm)
                                if (dimension != null) {
                                    onSelectDimension(dimension.id)
                                    return@detectTapGestures
                                }
                                val fHit = hitFurniture(rawX, rawZ, room)
                                if (fHit != null) {
                                    onSelectFurniture(fHit)
                                    return@detectTapGestures
                                }
                                val lHit = lvl.labels.firstOrNull { hypot(rawX - it.x, rawZ - it.z) < 0.45f }
                                if (lHit != null) {
                                    onSelectLabel(lHit.id)
                                    return@detectTapGestures
                                }
                                val oHit = lvl.openings.firstOrNull { op ->
                                    val w = lvl.walls.firstOrNull { it.id == op.wallId } ?: return@firstOrNull false
                                    val ox = w.x1 + (w.x2 - w.x1) * op.t
                                    val oz = w.z1 + (w.z2 - w.z1) * op.t
                                    hypot(rawX - ox, rawZ - oz) < op.widthM * 0.6f
                                }
                                if (oHit != null) {
                                    onSelectOpening(oHit.id)
                                    return@detectTapGestures
                                }
                                val wHit = hitWall(rawX, rawZ, room)
                                if (wHit != null) {
                                    onSelectWall(wHit.first.id)
                                    return@detectTapGestures
                                }
                                onSelectFurniture(null)
                            }
                        }
                    }
                }
                .pointerInput(project.id, project.activeLevelId, activeTool) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val room = currentProject
                            val (ppm, cx, cy) = computeMetrics(canvasSize, room)
                            val wx = (start.x - cx) / ppm
                            val wz = (start.y - cy) / ppm

                            when (currentTool) {
                                PlanTool.ROOM_BOX, PlanTool.WALL, PlanTool.DIMENSION -> {
                                    val s = snapWorld(wx, wz, room)
                                    dragStartWorld = s.point
                                    dragCurrentWorld = s
                                    pendingStart = null
                                }
                                PlanTool.SELECT -> {
                                    val dim = hitDimension(room, wx, wz, ppm)
                                    if (dim != null) {
                                        movingDimension = dim
                                        grabOffset = dim.offsetM - dim.perpendicular(wx, wz)
                                        onSelectDimension(dim.id)
                                    }
                                    val hit = if (dim != null) null else hitFurniture(wx, wz, room) ?: selectedInstanceId
                                    if (hit != null) {
                                        val item = room.activeLevel().items.firstOrNull { it.instanceId == hit }
                                        if (item != null && hypot(wx - item.x, wz - item.z) < 2.2f) {
                                            draggingId = hit
                                            onSelectFurniture(hit)
                                            dragOffsetX = item.x - wx
                                            dragOffsetZ = item.z - wz
                                        }
                                    }
                                }
                                else -> Unit
                            }
                        },
                        onDrag = { change, _ ->
                            val room = currentProject
                            val (ppm, cx, cy) = computeMetrics(canvasSize, room)
                            val ds = dragStartWorld
                            if (ds != null) {
                                change.consume()
                                val wx = (change.position.x - cx) / ppm
                                val wz = (change.position.y - cy) / ppm
                                dragCurrentWorld = snapWorld(wx, wz, room, anchor = ds)
                                return@detectDragGestures
                            }
                            val dim = movingDimension
                            if (dim != null) {
                                change.consume()
                                val x = (change.position.x - cx) / ppm
                                val z = (change.position.y - cy) / ppm
                                val distance = dim.perpendicular(x, z) + grabOffset
                                movingDimension = dim.copy(offsetM = distance).fitTo(room)
                                return@detectDragGestures
                            }
                            val id = draggingId ?: return@detectDragGestures
                            change.consume()
                            val wx = (change.position.x - cx) / ppm + dragOffsetX
                            val wz = (change.position.y - cy) / ppm + dragOffsetZ
                            onMoveItem(id, wx, wz)
                        },
                        onDragEnd = {
                            movingDimension?.let(onEditDimension)
                            movingDimension = null
                            val ds = dragStartWorld
                            val de = dragCurrentWorld
                            if (ds != null && de != null) {
                                when (currentTool) {
                                    PlanTool.ROOM_BOX -> onAddRoomBox(ds.x, ds.y, de.point.x, de.point.y)
                                    PlanTool.WALL -> onAddWall(ds.x, ds.y, de.point.x, de.point.y)
                                    PlanTool.DIMENSION -> onAddDimension(ds.x, ds.y, de.point.x, de.point.y)
                                    else -> Unit
                                }
                                dragStartWorld = null
                                dragCurrentWorld = null
                            }
                            if (draggingId != null) {
                                draggingId = null
                                onMoveEnd()
                            }
                        },
                        onDragCancel = {
                            movingDimension = null
                            dragStartWorld = null
                            dragCurrentWorld = null
                            if (draggingId != null) {
                                draggingId = null
                                onMoveEnd()
                            }
                        },
                    )
                },
        ) {
            val room = currentProject
            val lvl = room.activeLevel()
            val (ppm, cx, cy) = computeMetrics(IntSize(size.width.toInt(), size.height.toInt()), room)
            val rw = room.widthM * ppm
            val rd = room.depthM * ppm
            val left = cx - rw * 0.5f
            val top = cy - rd * 0.5f

            if (room.outline.size >= 3) {
                drawContext.canvas.save()
                drawContext.canvas.clipPath(outlinePath(room, cx, cy, ppm))
            }
            // Floor slab fill
            drawRect(
                color = floorColor.copy(alpha = 0.85f),
                topLeft = Offset(left, top),
                size = Size(rw, rd),
            )

            // SketchUp-style architectural grid (1.0m major, 0.5m minor)
            var mx = 0.5f
            while (mx < room.widthM) {
                val gx = left + mx * ppm
                val isMajor = (mx % 1.0f) < 0.01f
                drawLine(
                    color = gridColor.copy(alpha = if (isMajor) 0.52f else 0.22f),
                    start = Offset(gx, top),
                    end = Offset(gx, top + rd),
                    strokeWidth = if (isMajor) 1.5f else 0.9f,
                )
                mx += 0.5f
            }
            var mz = 0.5f
            while (mz < room.depthM) {
                val gz = top + mz * ppm
                val isMajor = (mz % 1.0f) < 0.01f
                drawLine(
                    color = gridColor.copy(alpha = if (isMajor) 0.52f else 0.22f),
                    start = Offset(left, gz),
                    end = Offset(left + rw, gz),
                    strokeWidth = if (isMajor) 1.5f else 0.9f,
                )
                mz += 0.5f
            }

            // SketchUp Red (X) / Green (Z) drafting origin axes
            drawLine(
                color = axisRed.copy(alpha = 0.34f),
                start = Offset(left - 18f, cy),
                end = Offset(left + rw + 18f, cy),
                strokeWidth = 1.6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
            drawLine(
                color = axisGreen.copy(alpha = 0.34f),
                start = Offset(cx, top - 18f),
                end = Offset(cx, top + rd + 18f),
                strokeWidth = 1.6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )

            if (room.outline.size >= 3) drawContext.canvas.restore()

            // Furniture footprints
            val itemTextPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 21f
                textAlign = android.graphics.Paint.Align.CENTER
                color = android.graphics.Color.WHITE
                isFakeBoldText = true
            }
            for (item in lvl.items) {
                val cat = currentCatalog[item.modelId]
                val isSelected = item.instanceId == selectedInstanceId
                val wPx = ((cat?.widthM ?: 0.6f) * item.scale * ppm).coerceAtLeast(24f)
                val dPx = ((cat?.depthM ?: 0.6f) * item.scale * ppm).coerceAtLeast(24f)
                val ix = cx + item.x * ppm
                val iz = cy + item.z * ppm
                rotate(degrees = -item.rotationDeg, pivot = Offset(ix, iz)) {
                    drawRoundRect(
                        color = if (isSelected) accentColor.copy(alpha = 0.9f) else primaryColor.copy(alpha = 0.8f),
                        topLeft = Offset(ix - wPx * 0.5f, iz - dPx * 0.5f),
                        size = Size(wPx, dPx),
                        cornerRadius = CornerRadius(8f, 8f),
                    )
                    drawRoundRect(
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.65f),
                        topLeft = Offset(ix - wPx * 0.5f, iz - dPx * 0.5f),
                        size = Size(wPx, dPx),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = if (isSelected) 4.5f else 2f),
                    )
                }
                if (wPx > 52f) {
                    drawContext.canvas.nativeCanvas.drawText((cat?.namePt ?: "Item").take(10), ix, iz + 7f, itemTextPaint)
                }
            }

            // Walls + Push/Pull or selected length/height label
            val wallBadgePaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 20f
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.MONOSPACE
                isFakeBoldText = true
                color = android.graphics.Color.WHITE
            }
            for (wall in lvl.walls) {
                val isSel = wall.id == selectedWallId
                val sx1 = cx + wall.x1 * ppm
                val sy1 = cy + wall.z1 * ppm
                val sx2 = cx + wall.x2 * ppm
                val sy2 = cy + wall.z2 * ppm
                drawLine(
                    color = when {
                        isSel && currentTool == PlanTool.PUSH_PULL -> inferenceBlue
                        isSel -> accentColor
                        else -> Color(0xFF1F2830)
                    },
                    start = Offset(sx1, sy1),
                    end = Offset(sx2, sy2),
                    strokeWidth = (wall.thickness * ppm).coerceAtLeast(10f),
                    cap = StrokeCap.Square,
                )
                // Draw corner anchor dots during drawing tools
                if (currentTool == PlanTool.WALL || currentTool == PlanTool.ROOM_BOX) {
                    drawCircle(Color(0xFF8FB89B), radius = 4.5f, center = Offset(sx1, sy1))
                    drawCircle(Color(0xFF8FB89B), radius = 4.5f, center = Offset(sx2, sy2))
                }
                if (isSel || currentTool == PlanTool.PUSH_PULL) {
                    val mxW = (sx1 + sx2) * 0.5f
                    val myW = (sy1 + sy2) * 0.5f
                    val txt = if (currentTool == PlanTool.PUSH_PULL) {
                        String.format(Locale.US, "h=%.2fm", wall.height)
                    } else {
                        String.format(Locale.US, "%.2fm", wall.length)
                    }
                    drawRoundRect(
                        color = Color(0xCC111613),
                        topLeft = Offset(mxW - 44f, myW - 14f),
                        size = Size(88f, 26f),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    drawContext.canvas.nativeCanvas.drawText(txt, mxW, myW + 6f, wallBadgePaint)
                }
            }

            // Openings (doors with swing arcs & glass windows)
            for (op in lvl.openings) {
                val wall = lvl.walls.firstOrNull { it.id == op.wallId } ?: continue
                val isSel = op.id == selectedOpeningId
                val px = cx + (wall.x1 + (wall.x2 - wall.x1) * op.t) * ppm
                val py = cy + (wall.z1 + (wall.z2 - wall.z1) * op.t) * ppm
                val angleDeg = Math.toDegrees(wall.angleRad.toDouble()).toFloat()
                val ow = op.widthM * ppm
                val ot = (wall.thickness * ppm + 4f).coerceAtLeast(14f)

                rotate(degrees = angleDeg, pivot = Offset(px, py)) {
                    drawRect(
                        color = bgColor,
                        topLeft = Offset(px - ow * 0.5f, py - ot * 0.5f),
                        size = Size(ow, ot),
                    )
                    if (op.type.isDoor) {
                        val dc = if (isSel) Color(0xFFE53935) else accentColor
                        drawLine(dc, Offset(px - ow * 0.5f, py), Offset(px - ow * 0.5f, py + ow * 0.85f), strokeWidth = 4f)
                        drawArc(
                            color = dc,
                            startAngle = 0f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(px - ow * 1.35f, py - ow * 0.85f),
                            size = Size(ow * 1.7f, ow * 1.7f),
                            style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                        )
                    } else {
                        val wc = if (isSel) accentColor else Color(0xFF2889A8)
                        drawLine(wc, Offset(px - ow * 0.5f, py - 4f), Offset(px + ow * 0.5f, py - 4f), strokeWidth = 5f)
                        drawLine(wc, Offset(px - ow * 0.5f, py + 4f), Offset(px + ow * 0.5f, py + 4f), strokeWidth = 5f)
                    }
                }
            }

            // Live SketchUp Ghost Preview while dragging Wall / Room Box / Dimension
            val ds = dragStartWorld
            val de = dragCurrentWorld
            if (ds != null && de != null) {
                val sx1 = cx + ds.x * ppm
                val sy1 = cy + ds.y * ppm
                val sx2 = cx + de.point.x * ppm
                val sy2 = cy + de.point.y * ppm

                if (currentTool == PlanTool.ROOM_BOX) {
                    val leftB = min(sx1, sx2)
                    val topB = min(sy1, sy2)
                    val wB = abs(sx2 - sx1)
                    val hB = abs(sy2 - sy1)
                    drawRect(
                        color = inferenceBlue.copy(alpha = 0.22f),
                        topLeft = Offset(leftB, topB),
                        size = Size(wB, hB),
                    )
                    drawRect(
                        color = inferenceBlue,
                        topLeft = Offset(leftB, topB),
                        size = Size(wB, hB),
                        style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f))),
                    )
                } else {
                    val lineCol = when (de.axis) {
                        InferenceAxis.X_RED -> axisRed
                        InferenceAxis.Z_GREEN -> axisGreen
                        InferenceAxis.NONE -> inferenceBlue
                    }
                    drawLine(
                        color = lineCol,
                        start = Offset(sx1, sy1),
                        end = Offset(sx2, sy2),
                        strokeWidth = 5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    )
                }
                drawCircle(inferenceBlue, radius = 9f, center = Offset(sx1, sy1))
                if (de.isEndpoint) {
                    drawCircle(axisGreen, radius = 14f, center = Offset(sx2, sy2), style = Stroke(width = 4f))
                } else {
                    drawCircle(inferenceBlue, radius = 9f, center = Offset(sx2, sy2))
                }
            }

            // Pending start marker for two-tap Wall / Box / Dimension
            pendingStart?.let { ps ->
                val sx = cx + ps.x * ppm
                val sy = cy + ps.y * ppm
                drawCircle(accentColor, radius = 15f, center = Offset(sx, sy), style = Stroke(width = 3.5f))
                drawCircle(accentColor, radius = 6f, center = Offset(sx, sy))
            }

            // Room Labels
            val lblPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 26f
                textAlign = android.graphics.Paint.Align.CENTER
                isFakeBoldText = true
            }
            for (lbl in lvl.labels) {
                val isSel = lbl.id == selectedLabelId
                lblPaint.color = if (isSel) android.graphics.Color.parseColor("#E39162") else android.graphics.Color.argb(
                    235, (inkColor.red * 255).toInt(), (inkColor.green * 255).toInt(), (inkColor.blue * 255).toInt()
                )
                drawContext.canvas.nativeCanvas.drawText(lbl.text, cx + lbl.x * ppm, cy + lbl.z * ppm, lblPaint)
            }

            val native = drawContext.canvas.nativeCanvas
            rulers.outer(native, room, cx, cy, ppm, 20.dp.toPx())
            for (dim in lvl.dimensions) {
                if (dim.id != selectedDimensionId) rulers.draw(native, dim, cx, cy, ppm)
            }
            lvl.dimensions.find { it.id == selectedDimensionId }?.let {
                rulers.draw(native, movingDimension?.takeIf { d -> d.id == it.id } ?: it, cx, cy, ppm, selected = true)
            }
            if (currentTool == PlanTool.DIMENSION && ds != null && de != null) {
                val preview = DimensionLine("preview", ds.x, ds.y, de.point.x, de.point.y, 0.30f)
                rulers.draw(native, preview, cx, cy, ppm, selected = true)
            }

            // Compact Compass Rose (top-right)
            val compX = size.width - 54f
            val compY = 58f
            drawCircle(primaryColor.copy(alpha = 0.7f), radius = 24f, center = Offset(compX, compY), style = Stroke(width = 2.5f))
            rotate(degrees = room.compassAngleDeg, pivot = Offset(compX, compY)) {
                val needle = Path().apply {
                    moveTo(compX, compY - 19f)
                    lineTo(compX - 6f, compY + 5f)
                    lineTo(compX, compY)
                    lineTo(compX + 6f, compY + 5f)
                    close()
                }
                drawPath(needle, color = accentColor)
            }
            val nPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 18f
                textAlign = android.graphics.Paint.Align.CENTER
                isFakeBoldText = true
                color = android.graphics.Color.parseColor("#8FB89B")
            }
            drawContext.canvas.nativeCanvas.drawText("N", compX, compY - 28f, nPaint)
        }

        // Live SketchUp-style Value Control Box (VCB) readout during drag
        val ds = dragStartWorld
        val de = dragCurrentWorld
        if (ds != null && de != null) {
            val dx = de.point.x - ds.x
            val dz = de.point.y - ds.y
            val vcbText = if (currentTool == PlanTool.ROOM_BOX) {
                val w = abs(dx)
                val d = abs(dz)
                String.format(Locale.forLanguageTag("pt-BR"), "%.2f m × %.2f m  ·  %.2f m²", w, d, w * d)
            } else {
                val len = hypot(dx, dz)
                val ang = ((Math.toDegrees(atan2(dz.toDouble(), dx.toDouble())) + 360.0) % 360.0)
                val axisTag = when (de.axis) {
                    InferenceAxis.X_RED -> " · Eixo X"
                    InferenceAxis.Z_GREEN -> " · Eixo Z"
                    InferenceAxis.NONE -> ""
                }
                String.format(Locale.forLanguageTag("pt-BR"), "L = %.2f m · %.0f°%s", len, ang, axisTag)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xEE121613),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (currentTool == PlanTool.ROOM_BOX) "RETÂNGULO" else "MEDIDA",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = inferenceBlue,
                    )
                    Text(
                        text = vcbText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White,
                    )
                }
            }
        }

        val hintText = when (activeTool) {
            PlanTool.SELECT -> if (snapToGrid) "Arraste móveis ou cotas • Toque para editar" else "Movimento livre ativo"
            PlanTool.ROOM_BOX -> if (pendingStart == null) "Arraste ou toque 2 cantos para criar um cômodo" else "Toque no canto oposto do cômodo"
            PlanTool.WALL -> if (pendingStart == null) "Arraste ou toque 2 pontos (snap em cantos e eixos X/Z)" else "Toque no ponto final da parede"
            PlanTool.PUSH_PULL -> "Toque em uma parede para ajustar altura (pé-direito) e espessura"
            PlanTool.DOOR -> "Toque em uma parede para abrir uma porta"
            PlanTool.WINDOW -> "Toque em uma parede para abrir uma janela"
            PlanTool.DIMENSION -> if (pendingStart == null) "Arraste ou toque 2 pontos para cotar" else "Toque no fim da medição"
            PlanTool.LABEL -> "Toque no local para adicionar um rótulo"
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
            tonalElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        ) {
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

private fun outlinePath(room: RoomProject, cx: Float, cy: Float, ppm: Float) = Path().apply {
    room.outline.forEachIndexed { i, p ->
        val x = cx + p.x * ppm
        val z = cy + p.z * ppm
        if (i == 0) moveTo(x, z) else lineTo(x, z)
    }
    close()
}

@Composable
fun RoomMiniPlan(
    project: RoomProject,
    catalogMap: Map<String, CatalogItem>,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val floorColor = Color(project.floorStyle.baseHex)
    val lvl = project.activeLevel()

    Canvas(modifier = modifier) {
        val pad = 8f
        val availW = (size.width - pad * 2f).coerceAtLeast(20f)
        val availH = (size.height - pad * 2f).coerceAtLeast(20f)
        val ppm = min(availW / project.widthM, availH / project.depthM)
        val rw = project.widthM * ppm
        val rd = project.depthM * ppm
        val left = (size.width - rw) * 0.5f
        val top = (size.height - rd) * 0.5f
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f

        if (project.outline.size >= 3) drawPath(outlinePath(project, cx, cy, ppm), floorColor)
        else drawRoundRect(
            color = floorColor,
            topLeft = Offset(left, top),
            size = Size(rw, rd),
            cornerRadius = CornerRadius(6f, 6f),
        )
        for (item in lvl.items) {
            val cat = catalogMap[item.modelId]
            val wPx = ((cat?.widthM ?: 0.5f) * item.scale * ppm).coerceAtLeast(6f)
            val dPx = ((cat?.depthM ?: 0.5f) * item.scale * ppm).coerceAtLeast(6f)
            val ix = cx + item.x * ppm
            val iz = cy + item.z * ppm
            rotate(degrees = -item.rotationDeg, pivot = Offset(ix, iz)) {
                drawRoundRect(
                    color = primaryColor.copy(alpha = 0.78f),
                    topLeft = Offset(ix - wPx * 0.5f, iz - dPx * 0.5f),
                    size = Size(wPx, dPx),
                    cornerRadius = CornerRadius(3f, 3f),
                )
            }
        }
        for (w in lvl.walls) {
            drawLine(
                color = Color(0xFF283440),
                start = Offset(cx + w.x1 * ppm, cy + w.z1 * ppm),
                end = Offset(cx + w.x2 * ppm, cy + w.z2 * ppm),
                strokeWidth = 3.5f,
            )
        }
    }
}
