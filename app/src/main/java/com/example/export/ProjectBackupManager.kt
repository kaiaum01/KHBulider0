package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.ProjectTakeoff
import com.example.data.model.RoomProject
import kotlinx.serialization.json.Json
import java.io.File
import java.text.NumberFormat
import java.util.Locale

object ProjectBackupManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private fun safeSlug(name: String): String =
        name.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "projeto" }

    fun shareProjectJson(context: Context, project: RoomProject): Boolean = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "khbuilder_${safeSlug(project.name)}.json")
        file.writeText(json.encodeToString(RoomProject.serializer(), project))

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Backup Projeto ${project.name} (KHBuilder)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Exportar Backup JSON").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)

    fun readProjectFromUri(context: Context, uri: Uri): RoomProject? = runCatching {
        val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: return null
        json.decodeFromString(RoomProject.serializer(), content)
    }.getOrNull()

    fun shareTakeoffReport(
        context: Context,
        project: RoomProject,
        takeoff: ProjectTakeoff,
    ): Boolean = runCatching {
        val currency = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
        val sb = StringBuilder()
        sb.appendLine("======================================")
        sb.appendLine("RELATÓRIO TÉCNICO & ORÇAMENTO")
        sb.appendLine("KHBuilder 3D")
        sb.appendLine("======================================")
        sb.appendLine("Projeto: ${project.name}")
        if (project.clientName.isNotBlank()) sb.appendLine("Cliente: ${project.clientName}")
        sb.appendLine(String.format(Locale.US, "Dimensões: %.1f × %.1f m  |  Andares: %d", project.widthM, project.depthM, takeoff.levelCount))
        sb.appendLine("Acabamentos: Piso ${project.floorStyle.labelPt} • Parede ${project.wallStyle.labelPt}")
        sb.appendLine()
        sb.appendLine("QUANTITATIVOS")
        sb.appendLine("--------------------------------------")
        sb.appendLine(String.format(Locale.US, "• Área de piso líquida: %.2f m²", takeoff.floorAreaSqM))
        sb.appendLine(String.format(Locale.US, "• Piso c/ perda (+%d%%): %.2f m²", project.budget.floorWastePercent, takeoff.floorAreaWithWasteSqM))
        sb.appendLine(String.format(Locale.US, "• Paredes (linear): %.2f m", takeoff.wallLinearM))
        sb.appendLine(String.format(Locale.US, "• Rodapé estimado: %.2f m", takeoff.baseboardLinearM))
        sb.appendLine(String.format(Locale.US, "• Área líquida de paredes: %.2f m² (desc. %.2f m² vãos)", takeoff.netWallAreaSqM, takeoff.openingsAreaSqM))
        sb.appendLine(String.format(Locale.US, "• Tinta (%d demãos): %.1f L (%d galão(ões) de 3,6 L)", project.budget.paintCoats, takeoff.paintLitersNeeded, takeoff.paintCans36L))
        sb.appendLine("• Portas: ${takeoff.doorCount}  |  Janelas: ${takeoff.windowCount}")
        sb.appendLine()
        if (takeoff.furnitureLines.isNotEmpty()) {
            sb.appendLine("MÓVEIS E ITENS (${takeoff.furnitureLines.sumOf { it.quantity }} un)")
            sb.appendLine("--------------------------------------")
            for (line in takeoff.furnitureLines) {
                val priceStr = if (line.unitPrice > 0f) " — ${currency.format(line.subtotal)}" else ""
                sb.appendLine("• ${line.quantity}× ${line.namePt} (${line.dimensionsLabel})$priceStr")
            }
            sb.appendLine()
        }
        sb.appendLine("RESUMO FINANCEIRO ESTIMADO")
        sb.appendLine("--------------------------------------")
        sb.appendLine("• Piso: ${currency.format(takeoff.floorCost)}")
        sb.appendLine("• Pintura/Paredes: ${currency.format(takeoff.wallPaintCost)}")
        sb.appendLine("• Esquadrias (Portas/Janelas): ${currency.format(takeoff.openingsCost)}")
        if (takeoff.furnitureCost > 0f) {
            sb.appendLine("• Móveis: ${currency.format(takeoff.furnitureCost)}")
        }
        sb.appendLine("TOTAL ESTIMADO: ${currency.format(takeoff.grandTotal)}")
        if (project.checklist.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("CHECKLIST DE OBRA")
            sb.appendLine("--------------------------------------")
            for (c in project.checklist) {
                sb.appendLine("${if (c.done) "[x]" else "[ ]"} ${c.text}")
            }
        }
        if (project.notes.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("OBSERVAÇÕES")
            sb.appendLine("--------------------------------------")
            sb.appendLine(project.notes)
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Orçamento — ${project.name} (KHBuilder)")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        context.startActivity(
            Intent.createChooser(intent, "Compartilhar Relatório / Orçamento")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)
}
