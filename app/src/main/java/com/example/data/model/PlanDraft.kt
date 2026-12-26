package com.example.data.model

import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class DrawingMode(val title: String) {
    ROOM("Cômodo"), WALL("Parede"), PARALLEL("Paralela")
}

// Coordinates and distances are in metres, measured between wall axes.
data class PlanRequest(
    val mode: DrawingMode,
    val x: Float = 0f,
    val z: Float = 0f,
    val length: Float,
    val depth: Float = 0f,
    val angle: Float = 0f,
    val thickness: Float = 0.14f,
    val height: Float = 2.7f,
    val referenceId: String? = null,
    val dimensions: Boolean = false,
    val roomName: String = "",
) {
    fun draft(project: RoomProject, prefix: String = UUID.randomUUID().toString()): PlanDraft {
        val level = project.activeLevel()
        require(thickness in 0.08f..0.35f) { "Use espessura de 8 a 35 cm." }
        require(height in 1.2f..4.2f) { "Use altura de 1,20 a 4,20 m." }
        fun wall(i: Int, x1: Float, z1: Float, x2: Float, z2: Float) =
            WallSegment("w_${prefix}_$i", x1, z1, x2, z2, thickness, height)

        val outline = when (mode) {
            DrawingMode.ROOM -> {
                require(length >= 0.8f && depth >= 0.8f) { "Use pelo menos 0,80 m em cada lado." }
                val left = x - length / 2
                val right = x + length / 2
                val top = z - depth / 2
                val bottom = z + depth / 2
                listOf(wall(0, left, top, right, top), wall(1, right, top, right, bottom),
                    wall(2, right, bottom, left, bottom), wall(3, left, bottom, left, top))
            }
            DrawingMode.WALL -> {
                require(length >= 0.25f && angle.isFinite()) { "Informe comprimento a partir de 0,25 m e ângulo válido." }
                val radians = Math.toRadians(angle.toDouble())
                listOf(wall(0, x, z, x + length * cos(radians).toFloat(), z + length * sin(radians).toFloat()))
            }
            DrawingMode.PARALLEL -> {
                val source = requireNotNull(level.walls.find { it.id == referenceId }) {
                    "Selecione uma parede na planta antes de criar uma paralela."
                }
                require(source.length > 0f && abs(length) >= (source.thickness + thickness) / 2) {
                    "A distância precisa separar as duas paredes."
                }
                val dx = (source.z1 - source.z2) * length / source.length
                val dz = (source.x2 - source.x1) * length / source.length
                listOf(wall(0, source.x1 + dx, source.z1 + dz, source.x2 + dx, source.z2 + dz))
            }
        }
        val sources = mutableListOf<String>()
        val walls = outline.filter { candidate ->
            require(maxOf(abs(candidate.x1), abs(candidate.x2)) <= project.widthM / 2 + EPS &&
                maxOf(abs(candidate.z1), abs(candidate.z2)) <= project.depthM / 2 + EPS) {
                "O desenho ultrapassa a planta. Ajuste as medidas ou a posição."
            }
            val matches = level.walls.filter { candidate.overlaps(it) }
            require(matches.all { it.covers(candidate) }) {
                "Uma parede se sobrepõe parcialmente a outra. Ajuste a posição."
            }
            sources += matches.firstOrNull()?.id ?: candidate.id
            matches.isEmpty()
        }
        require(walls.isNotEmpty()) { "O desenho já existe neste andar." }
        val lines = if (!dimensions) emptyList() else outline.take(2).mapIndexed { index, w ->
            val dim = DimensionLine("dim_${w.id}", w.x1, w.z1, w.x2, w.z2, 0.30f, wallId = sources[index])
            val fitted = dim.fitTo(project)
            if (fitted.offsetM < 0.15f) dim.copy(offsetM = -0.30f).fitTo(project) else fitted
        }
        val label = if (mode == DrawingMode.ROOM && roomName.isNotBlank()) {
            val area = String.format(Locale("pt", "BR"), "%.2f", length * depth)
            PlanLabel("lbl_$prefix", "${roomName.trim()} · $area m²", x, z, sources)
        } else null
        return PlanDraft(walls, lines, label, outline.size - walls.size)
    }
}

data class PlanDraft(
    val walls: List<WallSegment>,
    val dimensions: List<DimensionLine>,
    val label: PlanLabel?,
    val reused: Int,
) {
    fun applyTo(level: FloorLevel) = level.copy(
        walls = level.walls + walls,
        dimensions = level.dimensions + dimensions,
        labels = level.labels + listOfNotNull(label),
    )
}

private const val EPS = 0.0001f

fun FloorLevel.openingError(candidate: WallOpening): String? {
    val wall = walls.find { it.id == candidate.wallId } ?: return "Selecione uma parede."
    val halfWidth = candidate.widthM / 2
    val center = candidate.t * wall.length
    val top = candidate.elevationM + candidate.heightM
    if (center - halfWidth < -EPS || center + halfWidth > wall.length + EPS) {
        return "O vão ultrapassa a parede. Aproxime-o do centro ou escolha um vão menor."
    }
    if (top > wall.height + EPS) return "O vão ultrapassa a altura da parede."
    val collision = openings.any { other ->
        other.wallId == wall.id && other.id != candidate.id &&
            abs(center - other.t * wall.length) < halfWidth + other.widthM / 2 - EPS &&
            top > other.elevationM + EPS && other.elevationM + other.heightM > candidate.elevationM + EPS
    }
    return if (collision) "Já existe uma porta ou janela nessa posição." else null
}

private fun WallSegment.covers(w: WallSegment): Boolean {
    // Collinearity has already been checked by overlaps().
    fun contains(x: Float, z: Float) =
        x in (minOf(x1, x2) - EPS)..(maxOf(x1, x2) + EPS) &&
            z in (minOf(z1, z2) - EPS)..(maxOf(z1, z2) + EPS)
    return contains(w.x1, w.z1) && contains(w.x2, w.z2)
}

private fun WallSegment.overlaps(w: WallSegment): Boolean {
    val dx = (x2 - x1) / length
    val dz = (z2 - z1) / length
    fun distance(x: Float, z: Float) = abs((x - x1) * dz - (z - z1) * dx)
    if (distance(w.x1, w.z1) > EPS || distance(w.x2, w.z2) > EPS) return false
    fun along(x: Float, z: Float) = (x - x1) * dx + (z - z1) * dz
    val a = along(w.x1, w.z1)
    val b = along(w.x2, w.z2)
    return minOf(length, maxOf(a, b)) - maxOf(0f, minOf(a, b)) > EPS
}
