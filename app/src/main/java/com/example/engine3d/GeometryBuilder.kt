package com.example.engine3d

import com.example.data.model.PlanPoint

import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class SimpleMeshBuffers(
    val vertexCount: Int,
    val positions: FloatBuffer,
    val normals: FloatBuffer,
    val texCoords: FloatBuffer? = null,
)

class LineBuffers(
    val vertexCount: Int,
    val positions: FloatBuffer,
)

object GeometryBuilder {

    // Horizontal strips between consecutive corner heights. Pair intersections
    // left-to-right so a concave outline can have several spans in one strip.
    fun createFloor(points: List<PlanPoint>, tile: Float): SimpleMeshBuffers {
        val positions = ArrayList<Float>()
        val normals = ArrayList<Float>()
        val uv = ArrayList<Float>()
        fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
            positions.add(x); positions.add(y); positions.add(z)
            normals.add(nx); normals.add(ny); normals.add(nz)
            uv.add((if (ny != 0f) x else x * nz - z * nx) / tile)
            uv.add((if (ny != 0f) z else y) / tile)
        }
        val edges = points.zipWithNext() + (points.last() to points.first())
        for ((top, bottom) in points.map { it.z }.distinct().sorted().zipWithNext()) {
            val mid = (top + bottom) / 2
            val spans = edges.filter { (a,b) -> (a.z < mid) != (b.z < mid) }.map { (a,b) ->
                fun at(z: Float) = a.x + (b.x - a.x) * (z - a.z) / (b.z - a.z)
                at(top) to at(bottom)
            }.sortedBy { it.first + it.second }
            for (i in 0 until spans.lastIndex step 2) {
                val (a,b) = spans[i]
                val (d,c) = spans[i+1]
                val face = listOf(a to top, b to bottom, c to bottom, a to top, c to bottom, d to top)
                for ((x,z) in face) vertex(x, 0f, z, 0f, 1f, 0f)
                for ((x,z) in face.asReversed()) vertex(x, -0.14f, z, 0f, -1f, 0f)
            }
        }
        val clockwise = edges.sumOf { (a,b) -> (a.x * b.z - b.x * a.z).toDouble() } > 0
        for (edge in edges) {
            val a = if (clockwise) edge.first else edge.second
            val b = if (clockwise) edge.second else edge.first
            val len = a.distance(b).coerceAtLeast(0.0001f)
            fun side(p: PlanPoint, y: Float) = vertex(p.x, y, p.z, (b.z-a.z)/len, 0f, (a.x-b.x)/len)
            side(a, 0f); side(b, 0f); side(b, -0.14f)
            side(a, 0f); side(b, -0.14f); side(a, -0.14f)
        }
        fun buffer(values: List<Float>) = ObjMtlLoader.allocateFloatBuffer(values.size).apply {
            put(values.toFloatArray())
            position(0)
        }
        return SimpleMeshBuffers(positions.size / 3, buffer(positions), buffer(normals), buffer(uv))
    }

    fun createBox(
        w: Float,
        h: Float,
        d: Float,
        yBase: Float = 0f,
        tileSizeM: Float = 1.2f,
    ): SimpleMeshBuffers {
        val x0 = -w * 0.5f; val x1 = w * 0.5f
        val y0 = yBase; val y1 = yBase + h
        val z0 = -d * 0.5f; val z1 = d * 0.5f

        val p = ArrayList<Float>(36 * 3)
        val n = ArrayList<Float>(36 * 3)
        val uv = ArrayList<Float>(36 * 2)

        val tile = tileSizeM.coerceAtLeast(0.2f)
        val uW = w / tile
        val uH = h / tile
        val uD = d / tile

        fun quad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float,
            uSpan: Float, vSpan: Float,
        ) {
            val pts = floatArrayOf(ax, ay, az, bx, by, bz, cx, cy, cz, ax, ay, az, cx, cy, cz, dx, dy, dz)
            p.addAll(pts.toList())
            repeat(6) { n.add(nx); n.add(ny); n.add(nz) }
            val uvs = floatArrayOf(0f, 0f, 0f, vSpan, uSpan, vSpan, 0f, 0f, uSpan, vSpan, uSpan, 0f)
            uv.addAll(uvs.toList())
        }

        // Top
        quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 1f, 0f, uW, uD)
        // Bottom
        quad(x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0f, -1f, 0f, uW, uD)
        // Front (+Z)
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, uW, uH)
        // Back (-Z)
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, uW, uH)
        // Right (+X)
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, uD, uH)
        // Left (-X)
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, uD, uH)

        return SimpleMeshBuffers(
            vertexCount = 36,
            positions = ObjMtlLoader.allocateFloatBuffer(p.size).apply { put(p.toFloatArray()); position(0) },
            normals = ObjMtlLoader.allocateFloatBuffer(n.size).apply { put(n.toFloatArray()); position(0) },
            texCoords = ObjMtlLoader.allocateFloatBuffer(uv.size).apply { put(uv.toFloatArray()); position(0) },
        )
    }

    fun createGrid(width: Float, depth: Float, step: Float, y: Float = 0.002f): LineBuffers {
        val pts = ArrayList<Float>()
        val halfW = width * 0.5f
        val halfD = depth * 0.5f

        var x = -halfW
        while (x <= halfW + 0.001f) {
            pts.add(x); pts.add(y); pts.add(-halfD)
            pts.add(x); pts.add(y); pts.add(halfD)
            x += step
        }
        var z = -halfD
        while (z <= halfD + 0.001f) {
            pts.add(-halfW); pts.add(y); pts.add(z)
            pts.add(halfW); pts.add(y); pts.add(z)
            z += step
        }

        return LineBuffers(
            vertexCount = pts.size / 3,
            positions = ObjMtlLoader.allocateFloatBuffer(pts.size).apply { put(pts.toFloatArray()); position(0) },
        )
    }

    fun createCircleDisc(radius: Float, segments: Int = 48, y: Float = 0f): SimpleMeshBuffers {
        val p = FloatArray(segments * 9)
        val n = FloatArray(segments * 9)
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val base = i * 9
            p[base] = 0f; p[base + 1] = y; p[base + 2] = 0f
            p[base + 3] = cos(a0) * radius; p[base + 4] = y; p[base + 5] = sin(a0) * radius
            p[base + 6] = cos(a1) * radius; p[base + 7] = y; p[base + 8] = sin(a1) * radius
            for (k in 0 until 3) {
                n[base + k * 3] = 0f
                n[base + k * 3 + 1] = 1f
                n[base + k * 3 + 2] = 0f
            }
        }
        return SimpleMeshBuffers(
            vertexCount = segments * 3,
            positions = ObjMtlLoader.allocateFloatBuffer(p.size).apply { put(p); position(0) },
            normals = ObjMtlLoader.allocateFloatBuffer(n.size).apply { put(n); position(0) },
        )
    }

    fun createSelectionBrackets(w: Float, d: Float, y: Float = 0.015f): LineBuffers {
        val pad = 0.08f
        val hw = w * 0.5f + pad
        val hd = d * 0.5f + pad
        val pts = floatArrayOf(
            -hw, y, -hd,  hw, y, -hd,
             hw, y, -hd,  hw, y,  hd,
             hw, y,  hd, -hw, y,  hd,
            -hw, y,  hd, -hw, y, -hd,
            -0.1f, y, hd, 0f, y, hd + 0.16f,
             0.1f, y, hd, 0f, y, hd + 0.16f,
        )
        return LineBuffers(
            vertexCount = pts.size / 3,
            positions = ObjMtlLoader.allocateFloatBuffer(pts.size).apply { put(pts); position(0) },
        )
    }

    fun createBoundingBoxLines(w: Float, h: Float, d: Float, yBase: Float = 0f): LineBuffers {
        val hw = w * 0.5f
        val hd = d * 0.5f
        val y0 = yBase
        val y1 = yBase + h
        val pts = floatArrayOf(
            -hw, y0, -hd,  hw, y0, -hd,
             hw, y0, -hd,  hw, y0,  hd,
             hw, y0,  hd, -hw, y0,  hd,
            -hw, y0,  hd, -hw, y0, -hd,
            -hw, y1, -hd,  hw, y1, -hd,
             hw, y1, -hd,  hw, y1,  hd,
             hw, y1,  hd, -hw, y1,  hd,
            -hw, y1,  hd, -hw, y1, -hd,
            -hw, y0, -hd, -hw, y1, -hd,
             hw, y0, -hd,  hw, y1, -hd,
             hw, y0,  hd,  hw, y1,  hd,
            -hw, y0,  hd, -hw, y1,  hd,
        )
        return LineBuffers(
            vertexCount = pts.size / 3,
            positions = ObjMtlLoader.allocateFloatBuffer(pts.size).apply { put(pts); position(0) },
        )
    }

    fun createCircleRing(radius: Float, segments: Int = 64, y: Float = 0.004f): LineBuffers {
        val pts = FloatArray(segments * 6)
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val base = i * 6
            pts[base] = cos(a0) * radius; pts[base + 1] = y; pts[base + 2] = sin(a0) * radius
            pts[base + 3] = cos(a1) * radius; pts[base + 4] = y; pts[base + 5] = sin(a1) * radius
        }
        return LineBuffers(
            vertexCount = segments * 2,
            positions = ObjMtlLoader.allocateFloatBuffer(pts.size).apply { put(pts); position(0) },
        )
    }
}
