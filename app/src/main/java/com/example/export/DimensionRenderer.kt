package com.example.export

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import com.example.data.model.DimensionLine
import com.example.data.model.RoomProject
import kotlin.math.abs
import kotlin.math.atan2

/** Same drafting marks for the editor and the exported plan. Sizes are in pixels. */
internal class DimensionRenderer(private val fontSize: Float) {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textSize = fontSize
    }

    private fun reversed(dim: DimensionLine): Boolean {
        val angle = Math.toDegrees(atan2(-dim.nx, dim.nz).toDouble())
        return angle >= 89.99 || angle < -90.01
    }

    private fun halfLabel(dim: DimensionLine) = text.measureText(dim.text) / 2 + fontSize * 0.38f

    private fun outside(dim: DimensionLine, ppm: Float) =
        dim.lengthM * ppm < 2 * halfLabel(dim) + fontSize * 1.04f

    fun hitDistancePx(dim: DimensionLine, x: Float, z: Float, ppm: Float): Float {
        val along = ((x - dim.x1) * dim.nz - (z - dim.z1) * dim.nx - dim.lengthM / 2) * ppm
        val across = (dim.perpendicular(x, z) - dim.offsetM) * ppm
        val shift = if (!outside(dim, ppm)) 0f else if (reversed(dim)) fontSize * 1.1f else -fontSize * 1.1f
        if (abs(along) <= halfLabel(dim) && abs(across - shift) <= fontSize * 0.64f) return 0f
        return dim.distanceTo(x, z) * ppm
    }

    fun draw(canvas: Canvas, dim: DimensionLine, cx: Float, cy: Float, ppm: Float, selected: Boolean = false) {
        if (dim.lengthM < 0.001f) return
        val ink = if (selected) 0xFFAA400C.toInt() else 0xFF105967.toInt()
        val paper = if (selected) 0xFFFFE4CC.toInt() else 0xFFF7FCFB.toInt()
        val length = dim.lengthM * ppm
        val offset = dim.offsetM * ppm
        val angle = Math.toDegrees(atan2(-dim.nx, dim.nz).toDouble()).toFloat()
        val s = fontSize
        val tick = s * 0.26f
        val half = halfLabel(dim)
        canvas.save()
        canvas.translate(cx + dim.x1 * ppm, cy + dim.z1 * ppm)
        canvas.rotate(angle)
        stroke.color = ink
        stroke.strokeWidth = s * 0.065f
        if (abs(offset) > tick) {
            val sign = if (offset > 0) 1f else -1f
            stroke.alpha = 175
            canvas.drawLine(0f, sign * tick, 0f, offset + sign * 1.6f * tick, stroke)
            canvas.drawLine(length, sign * tick, length, offset + sign * 1.6f * tick, stroke)
        }
        canvas.translate(0f, offset)
        stroke.alpha = 255
        stroke.strokeWidth = s * (if (selected) 0.14f else 0.095f)
        canvas.drawLine(-tick, 0f, length + tick, 0f, stroke)
        stroke.strokeWidth = s * 0.16f
        canvas.drawLine(-tick, tick, tick, -tick, stroke)
        canvas.drawLine(length - tick, tick, length + tick, -tick, stroke)
        canvas.translate(length / 2, 0f)
        // Keep vertical dimensions readable from the right side of the sheet.
        if (reversed(dim)) canvas.rotate(180f)
        if (outside(dim, ppm)) {
            stroke.strokeWidth = s * 0.08f
            canvas.drawLine(0f, 0f, 0f, -s * 0.6f, stroke)
            canvas.translate(0f, -s * 1.1f)
        }
        stroke.color = if (selected) ink else paper
        canvas.drawRoundRect(-half, -s * 0.64f, half, s * 0.64f, tick, tick, stroke)
        text.color = if (selected) paper else ink
        canvas.drawText(dim.text, 0f, -(text.ascent() + text.descent()) / 2, text)
        canvas.restore()
    }

    fun outer(canvas: Canvas, project: RoomProject, cx: Float, cy: Float, ppm: Float, gapPx: Float) {
        val x = project.widthM / 2
        val z = project.depthM / 2
        draw(canvas, DimensionLine("width", -x, -z, x, -z, -gapPx / ppm), cx, cy, ppm)
        draw(canvas, DimensionLine("depth", -x, -z, -x, z, gapPx / ppm), cx, cy, ppm)
    }
}
