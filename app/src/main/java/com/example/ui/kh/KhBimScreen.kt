package com.example.ui.kh

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.bim.IfcExportSummary
import com.example.bim.IfcExporter
import com.example.bim.IfcImporter
import com.example.bim.IfcParsedSummary
import com.example.data.TakeoffCalculator
import com.example.data.kh.KhContractorSettings
import com.example.data.model.CatalogItem
import com.example.data.model.RoomProject
import com.example.export.DocumentExportEngine
import com.example.ui.theme.KhBorder
import com.example.ui.theme.KhDanger
import com.example.ui.theme.KhObsidianBg
import com.example.ui.theme.KhSage
import com.example.ui.theme.KhSilverAccent
import com.example.ui.theme.KhSilverInk
import com.example.ui.theme.KhSurface
import com.example.ui.theme.KhSurfaceElevated
import com.example.ui.theme.KhTextMuted
import com.example.ui.theme.KhTextPrimary
import com.example.ui.theme.KhTextSecondary
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun KhBimScreen(
    rooms: List<RoomProject>,
    activeRoom: RoomProject?,
    catalogMap: Map<String, CatalogItem>,
    contractorSettings: KhContractorSettings,
    onSelectRoom: (String) -> Unit,
    onOpenStudio: () -> Unit,
    onBack: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var lastExport by remember { mutableStateOf<IfcExportSummary?>(null) }
    var inspectedIfc by remember { mutableStateOf<IfcParsedSummary?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    val ifcPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importError = null
                IfcImporter.parseFromUri(context, uri)
                    .onSuccess { summary ->
                        inspectedIfc = summary
                        onShowMessage("Arquivo IFC lido: ${summary.totalEntities} entidades.")
                    }
                    .onFailure { err ->
                        inspectedIfc = null
                        importError = err.localizedMessage ?: "Falha ao ler arquivo IFC."
                    }
            }
        }
    }

    val room = activeRoom ?: rooms.firstOrNull()
    val takeoff = remember(room, catalogMap) {
        room?.let { TakeoffCalculator.calculate(it, catalogMap) }
    }
    val levels = remember(room) { room?.resolvedLevels().orEmpty() }
    val totalWalls = levels.sumOf { it.walls.size }
    val totalDoors = levels.sumOf { it.openings.count { o -> o.type.isDoor } }
    val totalWindows = levels.sumOf { it.openings.count { o -> !o.type.isDoor } }
    val totalItems = levels.sumOf { it.items.size }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhObsidianBg),
    ) {
        if (onBack != null) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.padding(horizontal = 12.dp).height(48.dp),
            ) {
                Text("← Voltar", color = KhSage)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                KhSectionHeader(
                    eyebrow = "ISO 16739-1 · IFC4",
                    title = "BIM & Arquivos IFC",
                    trailing = { KhStatusPill("STEP", tone = KhBadgeTone.SAGE) },
                )
            }

            if (rooms.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("MODELO ATIVO", style = MaterialTheme.typography.labelSmall, color = KhTextMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(rooms, key = { it.id }) { r ->
                                FilterChip(
                                    selected = r.id == room?.id,
                                    onClick = {
                                        onSelectRoom(r.id)
                                        lastExport = null
                                    },
                                    label = { Text(r.name, maxLines = 1) },
                                )
                            }
                        }
                    }
                }
            }

            if (room == null) {
                item {
                    KhEmptyState(
                        icon = Icons.Filled.ViewInAr,
                        title = "Nenhum modelo 3D selecionado",
                        subtitle = "Crie um ambiente no Estúdio 3D KHBuilder para gerar o arquivo BIM IFC4.",
                        action = {
                            Button(
                                onClick = onOpenStudio,
                                colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                                modifier = Modifier.height(48.dp),
                            ) { Text("Abrir Estúdio 3D") }
                        },
                    )
                }
            } else {
                // KPI counts
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KhMetricCard("Pavimentos", "${levels.size}", subtitle = "IfcBuildingStorey", icon = Icons.Filled.Layers, modifier = Modifier.weight(1f))
                        KhMetricCard("Paredes", "$totalWalls", subtitle = "$totalDoors P · $totalWindows J", icon = Icons.Filled.AccountTree, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KhMetricCard("Área BIM", String.format(Locale.US, "%.1f m²", takeoff?.floorAreaSqM ?: room.areaSqM), subtitle = "Laje + Espaço", modifier = Modifier.weight(1f))
                        KhMetricCard("Elementos", "${totalWalls + totalDoors + totalWindows + levels.size + totalItems}", subtitle = "$totalItems mobiliários", modifier = Modifier.weight(1f))
                    }
                }

                // Primary Export / Import actions
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = KhSurface,
                        border = BorderStroke(1.dp, KhSage.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Exportação IFC4 (CoordinationView)", style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                            Text(
                                text = "Gera geometria 3D extrudada, vãos booleanos (portas/janelas), materiais e tabelas Qto_/Pset_ compatíveis com Revit, ArchiCAD, BIMvision, FreeCAD e BlenderBIM.",
                                style = MaterialTheme.typography.bodySmall,
                                color = KhTextSecondary,
                            )
                            Button(
                                onClick = {
                                    isExporting = true
                                    scope.launch {
                                        IfcExporter.exportToIfcFile(
                                            context = context,
                                            project = room,
                                            catalogMap = catalogMap,
                                            authorName = contractorSettings.fullName,
                                            organization = "${contractorSettings.companyName} - ${contractorSettings.creaNumber}",
                                        ).onSuccess { summary ->
                                            lastExport = summary
                                            IfcExporter.shareIfcFile(context, summary, room.name)
                                                .onFailure { onShowMessage("IFC gerado, mas não foi possível abrir compartilhamento.") }
                                            onShowMessage("IFC4 gerado: ${summary.entityCount} entidades STEP.")
                                        }.onFailure { err ->
                                            onShowMessage(err.localizedMessage ?: "Falha ao gerar arquivo IFC.")
                                        }
                                        isExporting = false
                                    }
                                },
                                enabled = !isExporting,
                                colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("bim_export_ifc_button"),
                            ) {
                                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isExporting) "Gerando IFC4…" else "Gerar e Compartilhar .IFC", fontWeight = FontWeight.Bold)
                            }

                            lastExport?.let { exp ->
                                Surface(
                                    color = KhSurfaceElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, KhSage.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = KhSage, modifier = Modifier.size(20.dp))
                                        Column {
                                            Text("${exp.file.name} (${exp.fileSizeBytes / 1024} KB)", style = MaterialTheme.typography.labelLarge, color = KhTextPrimary)
                                            Text(
                                                text = "${exp.entityCount} entidades · ${exp.wallCount} paredes · ${exp.doorCount} portas · ${exp.windowCount} janelas · ${exp.furnishingCount} móveis",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = KhTextSecondary,
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { ifcPicker.launch(arrayOf("*/*")) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("bim_import_ifc_button"),
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Inspecionar arquivo .IFC externo")
                            }
                        }
                    }
                }

                // Spatial Hierarchy Preview (IfcProject -> IfcSite -> IfcBuilding -> Storey -> Elements)
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = KhSurface,
                        border = BorderStroke(1.dp, KhBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("HIERARQUIA ESPACIAL IFC4", style = MaterialTheme.typography.labelSmall, color = KhSage)
                            HierarchyRow(0, "IfcProject", room.name, IfcExporter.generateIfcGuid("proj_${room.id}"))
                            HierarchyRow(1, "IfcSite", "Terreno KH · Norte ${room.compassAngleDeg.toInt()}°", IfcExporter.generateIfcGuid("site_${room.id}"))
                            HierarchyRow(2, "IfcBuilding", contractorSettings.companyName, IfcExporter.generateIfcGuid("bldg_${room.id}"))
                            levels.forEach { lvl ->
                                HierarchyRow(3, "IfcBuildingStorey", "${lvl.name} (z=${String.format(Locale.US, "%.2f", lvl.elevationM)} m)", IfcExporter.generateIfcGuid("lvl_${room.id}_${lvl.id}"))
                                HierarchyRow(4, "IfcSpace / IfcSlab", "${String.format(Locale.US, "%.1f", room.areaSqM)} m² · ${room.floorStyle.labelPt}", "")
                                if (lvl.walls.isNotEmpty()) {
                                    HierarchyRow(4, "IfcWall", "${lvl.walls.size} paredes (${room.wallStyle.labelPt})", "")
                                }
                                val doors = lvl.openings.count { it.type.isDoor }
                                val wins = lvl.openings.count { !it.type.isDoor }
                                if (doors > 0 || wins > 0) {
                                    HierarchyRow(4, "IfcOpening / Door / Window", "$doors porta(s) · $wins janela(s)", "")
                                }
                                if (lvl.items.isNotEmpty()) {
                                    HierarchyRow(4, "IfcFurnishingElement", "${lvl.items.size} mobiliário(s)", "")
                                }
                            }
                            if (takeoff != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Pset_KH_Engenharia_Resumo · Orçamento: ${DocumentExportEngine.formatBrl(takeoff.grandTotal.toDouble())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KhTextMuted,
                                )
                            }
                        }
                    }
                }
            }

            // External IFC inspection error
            importError?.let { err ->
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = KhSurfaceElevated, border = BorderStroke(1.dp, KhDanger.copy(alpha = 0.45f))) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = KhDanger, modifier = Modifier.padding(14.dp))
                    }
                }
            }

            // External IFC inspection result
            inspectedIfc?.let { info ->
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = KhSurfaceElevated,
                        border = BorderStroke(1.dp, KhSage.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    KhEyebrow("IFC inspecionado")
                                    Text(info.projectName, style = MaterialTheme.typography.titleMedium, color = KhTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                KhStatusPill(info.schema, tone = KhBadgeTone.INFO)
                            }
                            Text(
                                text = "${info.fileName} · ${info.totalEntities} entidades${if (info.originatingSystem.isNotBlank()) " · ${info.originatingSystem}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = KhTextSecondary,
                            )
                            if (info.storeyNames.isNotEmpty()) {
                                Text("Pavimentos: ${info.storeyNames.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = KhSage)
                            }
                            info.countsByType.forEach { (type, count) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(IfcImporter.friendlyIfcType(type), style = MaterialTheme.typography.bodySmall, color = KhTextPrimary)
                                    Text("$count", style = MaterialTheme.typography.labelMedium, color = KhSage)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HierarchyRow(indent: Int, ifcClass: String, label: String, guid: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (indent * 12).dp, top = 2.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ifcClass,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (indent <= 2) KhSage else KhTextPrimary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = KhTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (guid.isNotBlank()) {
            Text(
                text = guid.take(8) + "…",
                style = MaterialTheme.typography.labelSmall,
                color = KhTextMuted,
            )
        }
    }
}
