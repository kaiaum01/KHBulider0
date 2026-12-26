package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.data.model.DimensionLine
import com.example.data.model.OpeningType
import com.example.data.model.PlacedItem
import com.example.data.model.PlanLabel
import com.example.data.model.PropertyTemplate
import com.example.data.model.RoomProject
import com.example.data.model.WallOpening
import com.example.data.model.WallSegment
import com.example.ui.PlanTool
import java.util.Locale
import kotlin.math.abs

fun studioToolIcon(tool: PlanTool): ImageVector = when (tool) {
    PlanTool.SELECT -> Icons.Outlined.PanTool
    PlanTool.ROOM_BOX -> Icons.Outlined.CropSquare
    PlanTool.WALL -> Icons.Rounded.HorizontalRule
    PlanTool.PUSH_PULL -> Icons.Filled.Height
    PlanTool.DOOR -> Icons.Outlined.DoorFront
    PlanTool.WINDOW -> Icons.Outlined.Window
    PlanTool.DIMENSION -> Icons.Outlined.Straighten
    PlanTool.LABEL -> Icons.Outlined.Label
}

/**
 * SketchUp-style Value Control Box (VCB) dialog for entering exact wall length/angle or room W×D.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExactMeasureDialog(
    onDismiss: () -> Unit,
    onCreateWall: (lengthM: Float, angleDeg: Float) -> Unit,
    onCreateRoomBox: (widthM: Float, depthM: Float) -> Unit,
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Retângulo, 1 = Parede
    var widthTxt by remember { mutableStateOf("4.0") }
    var depthTxt by remember { mutableStateOf("3.5") }
    var lengthTxt by remember { mutableStateOf("3.5") }
    var angleTxt by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Inserir Medidas Exatas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("Cômodo") }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Parede") }
                }

                if (mode == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = widthTxt,
                            onValueChange = { widthTxt = it },
                            label = { Text("Largura (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = depthTxt,
                            onValueChange = { depthTxt = it },
                            label = { Text("Profund. (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    val w = widthTxt.replace(",", ".").toFloatOrNull() ?: 0f
                    val d = depthTxt.replace(",", ".").toFloatOrNull() ?: 0f
                    Text(
                        text = String.format(Locale.US, "Área estimada: %.2f m² (4 paredes)", (w * d).coerceAtLeast(0f)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                } else {
                    OutlinedTextField(
                        value = lengthTxt,
                        onValueChange = { lengthTxt = it },
                        label = { Text("Comprimento (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = angleTxt,
                        onValueChange = { angleTxt = it },
                        label = { Text("Ângulo (graus)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("0" to "Eixo X →", "90" to "Eixo Z ↓", "180" to "←", "270" to "↑").forEach { (deg, lbl) ->
                            FilterChip(
                                selected = angleTxt == deg,
                                onClick = { angleTxt = deg },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (mode == 0) {
                        val w = widthTxt.replace(",", ".").toFloatOrNull()?.coerceIn(1f, 16f) ?: 4f
                        val d = depthTxt.replace(",", ".").toFloatOrNull()?.coerceIn(1f, 16f) ?: 3.5f
                        onCreateRoomBox(w, d)
                    } else {
                        val len = lengthTxt.replace(",", ".").toFloatOrNull()?.coerceIn(0.3f, 16f) ?: 3.5f
                        val ang = angleTxt.replace(",", ".").toFloatOrNull() ?: 0f
                        onCreateWall(len, ang)
                    }
                    onDismiss()
                },
            ) { Text("Desenhar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertyTemplatesSheet(
    onDismiss: () -> Unit,
    onSelectTemplate: (PropertyTemplate, customName: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var projectName by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Modelos de Novo Imóvel", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Escolha uma base pronta estilo SketchUp e personalize paredes, portas, janelas, móveis e exporte em IFC4.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = projectName,
                onValueChange = { projectName = it },
                label = { Text("Nome do imóvel (opcional)") },
                placeholder = { Text("Ex: Casa Família Silva") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PropertyTemplate.entries) { tpl ->
                    Surface(
                        onClick = {
                            onSelectTemplate(tpl, projectName.trim().ifBlank { tpl.titlePt })
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HomeWork,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.titlePt, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(tpl.subtitlePt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = String.format(Locale.US, "%.0f m²", tpl.widthM * tpl.depthM),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * SketchUp-inspired vertical tool palette rail shown on tablet / wide screens (>= 840.dp).
 */
@Composable
fun StudioTabletToolRail(
    activeTool: PlanTool,
    snapToGrid: Boolean,
    onSelectTool: (PlanTool) -> Unit,
    onToggleSnap: () -> Unit,
    onOpenExactMeasure: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .width(78.dp)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PlanTool.entries.forEach { tool ->
                val selected = activeTool == tool
                Surface(
                    onClick = { onSelectTool(tool) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("tablet_tool_${tool.name.lowercase()}"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                    ) {
                        Icon(
                            imageVector = studioToolIcon(tool),
                            contentDescription = tool.labelPt,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tool.labelPt,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Surface(
                onClick = onToggleSnap,
                shape = RoundedCornerShape(12.dp),
                color = if (snapToGrid) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(vertical = 6.dp),
                ) {
                    Icon(Icons.Filled.GridOn, "Grade", modifier = Modifier.size(18.dp))
                    Text("Grade", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            Surface(
                onClick = onOpenExactMeasure,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(vertical = 6.dp),
                ) {
                    Icon(Icons.Filled.SquareFoot, "Medidas", modifier = Modifier.size(18.dp))
                    Text("Medidas", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Right-side docked Inspector & Outliner panel for tablet landscape Studio (>= 840.dp).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioTabletInspectorPanel(
    project: RoomProject,
    catalogMap: Map<String, CatalogItem>,
    selectedItem: PlacedItem?,
    selectedCatalogItem: CatalogItem?,
    selectedWall: WallSegment?,
    selectedOpening: WallOpening?,
    selectedLabel: PlanLabel?,
    selectedDimension: DimensionLine?,
    onAddFurnitureClick: () -> Unit,
    onOpenTemplatesClick: () -> Unit,
    onSelectFurniture: (String?) -> Unit,
    onSelectWall: (String?) -> Unit,
    onSelectOpening: (String?) -> Unit,
    onRotateDelta: (Float) -> Unit,
    onScaleChange: (Float) -> Unit,
    onElevationChange: (Float) -> Unit,
    onDuplicateSelected: () -> Unit,
    onRemoveSelected: () -> Unit,
    onInspectModel: (CatalogItem) -> Unit,
    onUpdateWall: (String, Float?, Float?, Boolean) -> Unit,
    onRemoveWall: (String) -> Unit,
    onUpdateOpening: (String, OpeningType?, Float?, Float?, Boolean) -> Unit,
    onRemoveOpening: (String) -> Unit,
    onRemoveLabel: (String) -> Unit,
    onRemoveDimension: (String) -> Unit,
    onMoveEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLevel = project.activeLevel()

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .width(292.dp)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAddFurnitureClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Móvel", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenTemplatesClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Filled.HomeWork, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Modelos", maxLines = 1)
                }
            }

            // Active Selection Inspector
            when {
                selectedWall != null -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(String.format(Locale.US, "Parede · %.2f m", selectedWall.length), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                                Row {
                                    IconButton(onClick = { onRemoveWall(selectedWall.id) }) { Icon(Icons.Filled.Delete, "Remover parede", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
                                    IconButton(onClick = { onSelectWall(null) }) { Icon(Icons.Filled.Close, "Fechar", modifier = Modifier.size(18.dp)) }
                                }
                            }
                            Text("Espessura", style = MaterialTheme.typography.labelSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0.10f to "10cm", 0.14f to "14cm", 0.20f to "20cm", 0.25f to "25cm").forEach { (thick, lbl) ->
                                    FilterChip(
                                        selected = abs(selectedWall.thickness - thick) < 0.015f,
                                        onClick = { onUpdateWall(selectedWall.id, thick, null, true) },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Text(String.format(Locale.US, "Altura (Push/Pull): %.2f m", selectedWall.height), style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = selectedWall.height,
                                onValueChange = { onUpdateWall(selectedWall.id, null, it, false) },
                                onValueChangeFinished = onMoveEnd,
                                valueRange = 1.2f..4.5f,
                            )
                        }
                    }
                }

                selectedOpening != null -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(selectedOpening.type.labelPt, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                                Row {
                                    IconButton(onClick = { onRemoveOpening(selectedOpening.id) }) { Icon(Icons.Filled.Delete, "Remover", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
                                    IconButton(onClick = { onSelectOpening(null) }) { Icon(Icons.Filled.Close, "Fechar", modifier = Modifier.size(18.dp)) }
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OpeningType.entries.forEach { t ->
                                    FilterChip(
                                        selected = selectedOpening.type == t,
                                        onClick = { onUpdateOpening(selectedOpening.id, t, null, null, true) },
                                        label = { Text(t.labelPt, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Text(String.format(Locale.US, "Posição: %.0f%%", selectedOpening.t * 100f), style = MaterialTheme.typography.labelSmall)
                            Slider(value = selectedOpening.t, onValueChange = { onUpdateOpening(selectedOpening.id, null, it, null, false) }, onValueChangeFinished = onMoveEnd, valueRange = 0.15f..0.85f)
                            if (!selectedOpening.type.isDoor) {
                                Text(String.format(Locale.US, "Peitoril: %.2f m", selectedOpening.elevationM), style = MaterialTheme.typography.labelSmall)
                                Slider(value = selectedOpening.elevationM, onValueChange = { onUpdateOpening(selectedOpening.id, null, null, it, false) }, onValueChangeFinished = onMoveEnd, valueRange = 0.2f..1.6f)
                            }
                        }
                    }
                }

                selectedItem != null && selectedCatalogItem != null -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(selectedCatalogItem.namePt, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = String.format(Locale.US, "X %.2f · Z %.2f · %.0f°", selectedItem.x, selectedItem.z, selectedItem.rotationDeg),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = { onInspectModel(selectedCatalogItem) }) { Icon(Icons.Outlined.OpenInNew, "Abrir 3D", Modifier.size(18.dp)) }
                                IconButton(onClick = onDuplicateSelected) { Icon(Icons.Filled.ContentCopy, "Duplicar", Modifier.size(18.dp)) }
                                IconButton(onClick = onRemoveSelected) { Icon(Icons.Filled.Delete, "Remover", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
                                IconButton(onClick = { onSelectFurniture(null) }) { Icon(Icons.Filled.Close, "Fechar", Modifier.size(18.dp)) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { onRotateDelta(-45f) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.AutoMirrored.Filled.RotateLeft, null, Modifier.size(16.dp))
                                    Text("-45°", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = { onRotateDelta(45f) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.AutoMirrored.Filled.RotateRight, null, Modifier.size(16.dp))
                                    Text("+45°", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(String.format(Locale.US, "Escala: %.1fx", selectedItem.scale), style = MaterialTheme.typography.labelSmall)
                            Slider(value = selectedItem.scale, onValueChange = onScaleChange, onValueChangeFinished = onMoveEnd, valueRange = 0.55f..1.65f)
                            Text(String.format(Locale.US, "Elevação: %.2f m", selectedItem.yOffset), style = MaterialTheme.typography.labelSmall)
                            Slider(value = selectedItem.yOffset, onValueChange = onElevationChange, onValueChangeFinished = onMoveEnd, valueRange = 0f..1.8f)
                        }
                    }
                }

                selectedLabel != null -> {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Rótulo: ${selectedLabel.text}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRemoveLabel(selectedLabel.id) }) { Icon(Icons.Filled.Delete, "Remover", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }

                selectedDimension != null -> {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(String.format(Locale.US, "Cota: %.2f m", selectedDimension.lengthM), style = MaterialTheme.typography.bodySmall)
                            IconButton(onClick = { onRemoveDimension(selectedDimension.id) }) { Icon(Icons.Filled.Delete, "Remover", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }

                else -> {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Resumo do Pavimento", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = String.format(Locale.US, "%.1f × %.1f m  (%.1f m²)", project.widthM, project.depthM, project.areaSqM),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${activeLevel.walls.size} paredes · ${activeLevel.openings.size} aberturas · ${activeLevel.items.size} móveis",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Outliner list of placed furniture
            Text("ITENS NO AMBIENTE (${activeLevel.items.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (activeLevel.items.isEmpty()) {
                Text(
                    text = "Toque em \"Móvel\" ou use as ferramentas à esquerda para desenhar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                activeLevel.items.forEach { placed ->
                    val cat = catalogMap[placed.modelId]
                    val isSel = placed.instanceId == selectedItem?.instanceId
                    Surface(
                        onClick = { onSelectFurniture(if (isSel) null else placed.instanceId) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = cat?.namePt ?: "Item",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}
