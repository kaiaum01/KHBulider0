package com.example.bim

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class IfcParsedSummary(
    val fileName: String,
    val schema: String,
    val projectName: String,
    val author: String,
    val originatingSystem: String,
    val totalEntities: Int,
    val storeyNames: List<String>,
    val countsByType: Map<String, Int>,
    val sampleElements: List<String>,
)

/**
 * Lightweight zero-dependency STEP Physical File (.ifc) reader & inspector.
 * Supports IFC2X3, IFC4, and IFC4X3 files from Revit, ArchiCAD, TQS, Eberick, FreeCAD, and KH Engenharia.
 */
object IfcImporter {

    private val schemaRegex = Regex("""FILE_SCHEMA\s*\(\s*\(\s*'([^']+)'""", RegexOption.IGNORE_CASE)
    private val fileNameRegex = Regex("""FILE_NAME\s*\(\s*'([^']*)'\s*,\s*'[^']*'\s*,\s*\(\s*'([^']*)'\s*\)\s*,\s*\(\s*'([^']*)'""", RegexOption.IGNORE_CASE)
    private val entityRegex = Regex("""^#\d+\s*=\s*([A-Z0-9_]+)\s*\((.*)\)\s*;?\s*$""", RegexOption.IGNORE_CASE)
    private val quotedRegex = Regex("""'([^']*)'""")

    private val trackedTypes = setOf(
        "IFCPROJECT",
        "IFCSITE",
        "IFCBUILDING",
        "IFCBUILDINGSTOREY",
        "IFCSPACE",
        "IFCWALL",
        "IFCWALLSTANDARDCASE",
        "IFCSLAB",
        "IFCDOOR",
        "IFCWINDOW",
        "IFCCOLUMN",
        "IFCBEAM",
        "IFCFURNISHINGELEMENT",
        "IFCROOF",
        "IFCSTAIR",
        "IFCOPENINGELEMENT",
        "IFCMATERIAL",
        "IFCPROPERTYSET",
        "IFCELEMENTQUANTITY",
    )

    suspend fun parseFromUri(context: Context, uri: Uri): Result<IfcParsedSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: error("Não foi possível ler o arquivo selecionado.")

            if (!content.contains("ISO-10303-21", ignoreCase = true) || !content.contains("DATA;", ignoreCase = true)) {
                error("Este arquivo não parece ser um IFC STEP válido (ISO-10303-21).")
            }

            val schema = schemaRegex.find(content)?.groupValues?.get(1)?.uppercase(Locale.US) ?: "Desconhecido"
            val fnMatch = fileNameRegex.find(content)
            val fileName = fnMatch?.groupValues?.get(1)?.ifBlank { "modelo.ifc" } ?: "modelo.ifc"
            val author = fnMatch?.groupValues?.get(2).orEmpty()
            val originatingSystem = fnMatch?.groupValues?.get(3).orEmpty()

            var projectName = ""
            var totalEntities = 0
            val counts = linkedMapOf<String, Int>()
            val storeyNames = mutableListOf<String>()
            val sampleElements = mutableListOf<String>()

            content.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                if (!line.startsWith("#")) return@forEach
                val m = entityRegex.matchEntire(line) ?: return@forEach
                totalEntities++
                val type = m.groupValues[1].uppercase(Locale.US)
                val args = m.groupValues[2]

                if (type in trackedTypes) {
                    val key = if (type == "IFCWALLSTANDARDCASE") "IFCWALL" else type
                    counts[key] = (counts[key] ?: 0) + 1
                    val quoted = quotedRegex.findAll(args).map { it.groupValues[1] }.toList()
                    val name = quoted.getOrNull(1)?.takeIf { it.isNotBlank() && it != "$" }
                    when (type) {
                        "IFCPROJECT" -> if (projectName.isBlank() && !name.isNullOrBlank()) projectName = name
                        "IFCBUILDINGSTOREY" -> if (!name.isNullOrBlank()) storeyNames += name
                        "IFCWALL", "IFCWALLSTANDARDCASE", "IFCDOOR", "IFCWINDOW", "IFCSLAB", "IFCCOLUMN", "IFCBEAM", "IFCFURNISHINGELEMENT" -> {
                            if (sampleElements.size < 24 && !name.isNullOrBlank()) {
                                sampleElements += "${friendlyIfcType(type)} · $name"
                            }
                        }
                    }
                }
            }

            IfcParsedSummary(
                fileName = fileName,
                schema = schema,
                projectName = projectName.ifBlank { fileName.removeSuffix(".ifc") },
                author = author,
                originatingSystem = originatingSystem,
                totalEntities = totalEntities,
                storeyNames = storeyNames.distinct(),
                countsByType = counts.toList().sortedByDescending { it.second }.toMap(),
                sampleElements = sampleElements,
            )
        }
    }

    fun friendlyIfcType(type: String): String = when (type.uppercase(Locale.US)) {
        "IFCPROJECT" -> "IfcProject (Projeto)"
        "IFCSITE" -> "IfcSite (Terreno)"
        "IFCBUILDING" -> "IfcBuilding (Edificação)"
        "IFCBUILDINGSTOREY" -> "IfcBuildingStorey (Pavimento)"
        "IFCSPACE" -> "IfcSpace (Ambiente)"
        "IFCWALL", "IFCWALLSTANDARDCASE" -> "IfcWall (Parede)"
        "IFCSLAB" -> "IfcSlab (Laje/Piso)"
        "IFCDOOR" -> "IfcDoor (Porta)"
        "IFCWINDOW" -> "IfcWindow (Janela)"
        "IFCCOLUMN" -> "IfcColumn (Pilar)"
        "IFCBEAM" -> "IfcBeam (Viga)"
        "IFCFURNISHINGELEMENT" -> "IfcFurnishing (Mobiliário)"
        "IFCROOF" -> "IfcRoof (Cobertura)"
        "IFCSTAIR" -> "IfcStair (Escada)"
        "IFCOPENINGELEMENT" -> "IfcOpening (Vão)"
        "IFCMATERIAL" -> "IfcMaterial (Material)"
        "IFCPROPERTYSET" -> "IfcPropertySet (Propriedades)"
        "IFCELEMENTQUANTITY" -> "IfcElementQuantity (Quantitativos)"
        else -> type
    }
}
