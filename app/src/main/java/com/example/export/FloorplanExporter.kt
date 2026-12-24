package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.model.CatalogItem
import com.example.data.model.RoomProject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object FloorplanExporter {

    fun exportAndSharePng(
        context: Context,
        project: RoomProject,
        catalogMap: Map<String, CatalogItem>,
    ): Boolean = runCatching {
        val bitmap = renderBlueprintBitmap(project, catalogMap)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = project.name.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "planta" }
        val file = File(dir, "khbuilder_${safeName}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Planta Baixa — ${project.name} (KHBuilder)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Exportar Planta Baixa")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    private fun renderBlueprintBitmap(
        project: RoomProject,
        catalogMap: Map<String, CatalogItem>,
    ): Bitmap {
        val w = 1600
        val h = 1200
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val level = project.activeLevel()
        canvas.drawColor(Color.parseColor("#F7F4EC"))

        // Architectural border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#175E74")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRect(36f, 36f, w - 36f, h - 36f, borderPaint)
        borderPaint.strokeWidth = 2f
        canvas.drawRect(48f, 48f, w - 48f, h - 48f, borderPaint)

        // Compute scale to fit room comfortably above title block
        val planTop = 100f
        val planBottom = h - 190f
        val planLeft = 120f
        val planRight = w - 120f
        val ppm = min((planRight - planLeft) / project.widthM, (planBottom - planTop) / project.depthM) * 0.88f
        val cx = (planLeft + planRight) * 0.5f
        val cy = (planTop + planBottom) * 0.5f

        val rw = project.widthM * ppm
        val rd = project.depthM * ppm
        val rLeft = cx - rw * 0.5f
        val rTop = cy - rd * 0.5f

        // Floor fill
        val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (0xFF000000L or (project.floorStyle.baseHex and 0xFFFFFFL)).toInt()
            alpha = 185
        }
        canvas.drawRect(rLeft, rTop, rLeft + rw, rTop + rd, floorPaint)

        // 0.5m Grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A7E6E")
            alpha = 70
            strokeWidth = 1.5f
        }
        var gx = -project.widthM * 0.5f
        while (gx <= project.widthM * 0.5f + 0.01f) {
            val sx = cx + gx * ppm
            canvas.drawLine(sx, rTop, sx, rTop + rd, gridPaint)
            gx += 0.5f
        }
        var gz = -project.depthM * 0.5f
        while (gz <= project.depthM * 0.5f + 0.01f) {
            val sz = cy + gz * ppm
            canvas.drawLine(rLeft, sz, rLeft + rw, sz, gridPaint)
            gz += 0.5f
        }

        // Furniture footprints
        val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#175E74")
            alpha = 190
        }
        val itemStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val itemText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        for (item in level.items) {
            val cat = catalogMap[item.modelId]
            val iw = ((cat?.widthM ?: 0.6f) * item.scale * ppm).coerceAtLeast(24f)
            val id = ((cat?.depthM ?: 0.6f) * item.scale * ppm).coerceAtLeast(24f)
            val ix = cx + item.x * ppm
            val iz = cy + item.z * ppm
            canvas.save()
            canvas.rotate(-item.rotationDeg, ix, iz)
            canvas.drawRoundRect(RectF(ix - iw * 0.5f, iz - id * 0.5f, ix + iw * 0.5f, iz + id * 0.5f), 8f, 8f, itemPaint)
            canvas.drawRoundRect(RectF(ix - iw * 0.5f, iz - id * 0.5f, ix + iw * 0.5f, iz + id * 0.5f), 8f, 8f, itemStroke)
            canvas.restore()
            if (iw > 52f) {
                canvas.drawText((cat?.namePt ?: "Item").take(12), ix, iz + 7f, itemText)
            }
        }

        // Walls
        val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E2832")
            strokeCap = Paint.Cap.SQUARE
        }
        for (wall in level.walls) {
            wallPaint.strokeWidth = (wall.thickness * ppm).coerceAtLeast(10f)
            canvas.drawLine(cx + wall.x1 * ppm, cy + wall.z1 * ppm, cx + wall.x2 * ppm, cy + wall.z2 * ppm, wallPaint)
        }

        // Openings (doors with swing arcs & glass windows)
        val openingBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F7F4EC") }
        val doorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C8643D")
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
        }
        val winPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A8AA8")
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        for (op in level.openings) {
            val wall = level.walls.firstOrNull { it.id == op.wallId } ?: continue
            val px = cx + (wall.x1 + (wall.x2 - wall.x1) * op.t) * ppm
            val py = cy + (wall.z1 + (wall.z2 - wall.z1) * op.t) * ppm
            val angleDeg = Math.toDegrees(wall.angleRad.toDouble()).toFloat()
            val ow = op.widthM * ppm
            val ot = (wall.thickness * ppm + 4f).coerceAtLeast(14f)
            canvas.save()
            canvas.translate(px, py)
            canvas.rotate(angleDeg)
            canvas.drawRect(-ow * 0.5f, -ot * 0.5f, ow * 0.5f, ot * 0.5f, openingBg)
            if (op.type.isDoor) {
                canvas.drawLine(-ow * 0.5f, 0f, -ow * 0.5f, ow * 0.85f, doorPaint)
                canvas.drawArc(RectF(-ow * 1.35f, -ow * 0.85f, ow * 0.35f, ow * 0.85f), 0f, 90f, false, doorPaint)
            } else {
                canvas.drawLine(-ow * 0.5f, -4f, ow * 0.5f, -4f, winPaint)
                canvas.drawLine(-ow * 0.5f, 4f, ow * 0.5f, 4f, winPaint)
            }
            canvas.restore()
        }

        // Dimension lines
        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C8643D")
            strokeWidth = 3f
        }
        val dimText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9A3D1B")
            textSize = 24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
        }
        for (dim in level.dimensions) {
            val sx1 = cx + dim.x1 * ppm
            val sy1 = cy + dim.z1 * ppm
            val sx2 = cx + dim.x2 * ppm
            val sy2 = cy + dim.z2 * ppm
            canvas.drawLine(sx1, sy1, sx2, sy2, dimPaint)
            canvas.drawCircle(sx1, sy1, 6f, dimPaint)
            canvas.drawCircle(sx2, sy2, 6f, dimPaint)
            canvas.drawText(String.format(Locale.US, "%.2f m", dim.lengthM), (sx1 + sx2) * 0.5f, (sy1 + sy2) * 0.5f - 12f, dimText)
        }

        // Custom text labels
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18222C")
            textSize = 28f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        for (lbl in level.labels) {
            canvas.drawText(lbl.text, cx + lbl.x * ppm, cy + lbl.z * ppm, labelPaint)
        }

        // Compass rose top-right
        val compX = w - 130f
        val compY = 140f
        val compStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#175E74")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawCircle(compX, compY, 46f, compStroke)
        canvas.save()
        canvas.translate(compX, compY)
        canvas.rotate(project.compassAngleDeg)
        val arrow = Path().apply {
            moveTo(0f, -38f)
            lineTo(-10f, 8f)
            lineTo(0f, 0f)
            lineTo(10f, 8f)
            close()
        }
        canvas.drawPath(arrow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C8643D") })
        canvas.restore()
        canvas.drawText("N", compX, compY - 56f, dimText)

        // Outer dimension labels
        canvas.drawText(String.format(Locale.US, "%.2f m", project.widthM), cx, rTop - 26f, dimText)
        canvas.save()
        canvas.rotate(-90f, rLeft - 36f, cy)
        canvas.drawText(String.format(Locale.US, "%.2f m", project.depthM), rLeft - 36f, cy + 8f, dimText)
        canvas.restore()

        // Architectural Title Block
        val tbTop = h - 150f
        canvas.drawLine(48f, tbTop, w - 48f, tbTop, borderPaint)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18222C")
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#566370")
            textSize = 24f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("${project.name} — ${level.name}", 82f, tbTop + 56f, titlePaint)
        canvas.drawText(
            String.format(
                Locale.US,
                "%.1f × %.1f m (%.1f m²)  •  Piso: %s  •  Parede: %s  •  %d móveis  •  %d aberturas",
                project.widthM, project.depthM, project.areaSqM,
                project.floorStyle.labelPt, project.wallStyle.labelPt,
                level.items.size, level.openings.size,
            ),
            82f,
            tbTop + 96f,
            subPaint,
        )
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#175E74")
            textSize = 28f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("KHBuilder 3D", w - 82f, tbTop + 72f, brandPaint)

        return bmp
    }
}
