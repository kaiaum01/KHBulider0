package com.example.data.model

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.hypot

@Serializable
data class PlanPoint(val x: Float, val z: Float) {
    fun distance(other: PlanPoint) = hypot(other.x - x, other.z - z)
}

fun List<PlanPoint>.outlineArea(): Float = abs(indices.sumOf { i ->
    val a = this[i]
    val b = this[(i + 1) % size]
    a.x.toDouble() * b.z - a.z.toDouble() * b.x
}).toFloat() / 2

fun List<PlanPoint>.outlineWalls(prefix: String, height: Float) = mapIndexed { i, p ->
    val next = this[(i + 1) % size]
    WallSegment("${prefix}_edge_$i", p.x, p.z, next.x, next.z, height = height)
}

private fun side(a: PlanPoint, b: PlanPoint, c: PlanPoint) =
    (b.x - a.x) * (c.z - a.z) - (b.z - a.z) * (c.x - a.x)

fun List<PlanPoint>.outlineError(): String? {
    if (size < 3) return "Marque pelo menos três cantos."
    if (any { !it.x.isFinite() || !it.z.isFinite() }) return "Coordenada inválida."
    for (i in indices) {
        val a = this[i]
        val b = this[(i + 1) % size]
        if (a.distance(b) < 0.25f) return "Separe os cantos por pelo menos 25 cm."
        val next = this[(i + 2) % size]
        if (side(a, b, next) == 0f && (b.x - a.x) * (next.x - b.x) + (b.z - a.z) * (next.z - b.z) < 0f)
            return "Uma parede volta sobre a anterior."
        for (j in i + 2 until size) {
            if (i == 0 && j == lastIndex) continue
            val c = this[j]
            val d = this[(j + 1) % size]
            if (minOf(a.x,b.x) > maxOf(c.x,d.x) || minOf(c.x,d.x) > maxOf(a.x,b.x) ||
                minOf(a.z,b.z) > maxOf(c.z,d.z) || minOf(c.z,d.z) > maxOf(a.z,b.z)) continue
            if (side(a,b,c) * side(a,b,d) <= 0 && side(c,d,a) * side(c,d,b) <= 0)
                return "As paredes se cruzam. Arraste um canto para corrigir."
        }
    }
    if (outlineArea() < 1f) return "A área mínima é 1 m²."
    return null
}

fun List<PlanPoint>.houseProject(id: String, name: String): RoomProject {
    require(outlineError() == null)
    val left = minOf { it.x }
    val top = minOf { it.z }
    val width = maxOf { it.x } - left
    val depth = maxOf { it.z } - top
    val points = map { PlanPoint(it.x - left - width / 2, it.z - top - depth / 2) }
    val level = FloorLevel("${id}_lvl0", "Térreo", walls = points.outlineWalls(id, 2.7f))
    return RoomProject(id, name.trim().ifBlank { "Minha casa" }, widthM = width, depthM = depth,
        outline = points, levels = listOf(level), activeLevelId = level.id)
}
