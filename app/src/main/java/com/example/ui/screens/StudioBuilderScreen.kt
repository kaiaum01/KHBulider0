package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.data.model.FloorStyle
import com.example.data.model.OpeningType
import com.example.data.model.RoomProject
import com.example.data.model.WallStyle
import com.example.engine3d.RoomBuilderGLView
import com.example.export.FloorplanExporter
import com.example.ui.KHBuilderUiState
import com.example.ui.PlanTool
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FloorplanEditor2D
import com.example.ui.components.ModelThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioBuilderScreen(
    state: KHBuilderUiState,
    loadIcon: suspend (String) -> Bitmap?,
    onEnsureRoomLoaded: (RoomProject) -> Unit,
    onSelectFurniture: (String?) -> Unit,
    onSelectWall: (String?) -> Unit,
    onSelectOpening: (String?) -> Unit,
    onSelectLabel: (String?) -> Unit,
    onSelectDimension: (String?) -> Unit,
    onMoveItem: (String, Float, Float) -> Unit,
    onMoveEnd: () -> Unit,
    onRotateDelta: (Float) -> Unit,
    onScaleChange: (Float) -> Unit,
    onElevationChange: (Float) -> Unit,
    onDuplicateSelected: () -> Unit,
    onRemoveSelected: () -> Unit,
    onAddModel: (String) -> Unit,
    onAddWall: (Float, Float, Float, Float) -> Unit,
    onAddRoomBox: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onDrawPlan: (com.example.data.model.PlanRequest) -> Unit,
    onCreateFromTemplate: (String, com.example.data.model.PropertyTemplate) -> Unit = { _, _ -> },
    onUpdateWall: (String, Float?, Float?, Boolean) -> Unit,
    onRemoveWall: (String) -> Unit,
    onAddOpening: (String, Float, OpeningType) -> Unit,
    onUpdateOpening: (String, OpeningType?, Float?, Float?, Boolean) -> Unit,
    onRemoveOpening: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onMoveHistory: (Int) -> Unit,
    onAddDimension: (Float, Float, Float, Float) -> Unit,
    onRemoveDimension: (String) -> Unit,
    onEditDimension: (com.example.data.model.DimensionLine) -> Unit,
    onAddLabel: (String, Float, Float) -> Unit,
    onRemoveLabel: (String) -> Unit,
    onPlanToolChange: (PlanTool) -> Unit,
    onSelectLevel: (String) -> Unit,
    onAddLevel: () -> Unit,
    onDeleteActiveLevel: () -> Unit,
    onToggleShowAllLevels: () -> Unit,
    onToggleSnap: () -> Unit,
    onCycleLighting: () -> Unit,
    onUpdateRoomSettings: (String?, Float?, Float?, Float?, FloorStyle?, WallStyle?, Float?) -> Unit,
    onInspectModel: (CatalogItem) -> Unit,
    onShowMessage: (String) -> Unit,
    onCreateStarterRoom: () -> Unit,
    onCreateHouse: (String, List<com.example.data.model.PlanPoint>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var sketch by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var is2DMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (sketch) {
        HouseSketch(onCancel = { sketch = false }, onCreate = { name, points ->
            onCreateHouse(name, points)
            is2DMode = true
            sketch = false
        })
    }
    val project = state.activeProject
    if (project == null) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EmptyStatePanel(
                title = "Nenhum ambiente ativo",
                body = "Crie seu primeiro espaço 3D para posicionar os móveis do catálogo.",
                icon = Icons.Outlined.ViewInAr,
            )
            Button(onClick = { sketch = true }) { Text("Desenhar casa") }
            OutlinedButton(onClick = onCreateStarterRoom) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Criar Sala de Estar")
            }
        }
        return
    }

    val levels = project.resolvedLevels()
    val activeLevel = project.activeLevel()

    LaunchedEffect(project.id, activeLevel.id, activeLevel.items.size) {
        onEnsureRoomLoaded(project)
    }

    var showHistory by remember(project.id) { mutableStateOf(false) }
    if (showHistory) {
        StudioHistoryDialog(state, onMoveHistory, onDismiss = { showHistory = false })
    }

    var resetTrigger by remember { mutableIntStateOf(0) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showRoomSettings by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showExactMeasureDialog by remember { mutableStateOf(false) }
    var pendingLabelPos by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    val catalogMap = state.catalogMap
    val selectedItem = activeLevel.items.firstOrNull { it.instanceId == state.selectedPlacedInstanceId }
    val selectedCatalogItem = selectedItem?.let { catalogMap[it.modelId] }
    val selectedWall = activeLevel.walls.firstOrNull { it.id == state.selectedWallId }
    val selectedOpening = activeLevel.openings.firstOrNull { it.id == state.selectedOpeningId }
    val selectedLabel = activeLevel.labels.firstOrNull { it.id == state.selectedLabelId }
    val selectedDimension = activeLevel.dimensions.firstOrNull { it.id == state.selectedDimensionId }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val isTabletWide = maxWidth >= 840.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Studio Header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 1.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%s • %.1f×%.1f m • %d móveis • %d paredes",
                                activeLevel.name,
                                project.widthM,
                                project.depthM,
                                activeLevel.items.size,
                                activeLevel.walls.size,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showTemplatesSheet = true },
                            modifier = Modifier.testTag("studio_templates_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HomeWork,
                                contentDescription = "Modelos de imóvel",
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        IconButton(
                            onClick = {
                                val ok = FloorplanExporter.exportAndSharePng(context, project, catalogMap)
                                if (!ok) onShowMessage("Não foi possível exportar a planta")
                            },
                            modifier = Modifier.testTag("studio_export_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Exportar planta PNG",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = onCycleLighting,
                            modifier = Modifier.testTag("studio_lighting_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LightMode,
                                contentDescription = "Alternar iluminação",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = { showRoomSettings = true },
                            modifier = Modifier.testTag("studio_settings_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Configurações do ambiente",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Mode Switcher + Levels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        SegmentedButton(
                            selected = !is2DMode,
                            onClick = { is2DMode = false },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = { Icon(Icons.Outlined.ViewInAr, null, Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("studio_mode_3d"),
                        ) {
                            Text("Visão 3D", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = is2DMode,
                            onClick = { is2DMode = true },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = { Icon(Icons.Outlined.Map, null, Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("studio_mode_2d"),
                        ) {
                            Text("Planta 2D", maxLines = 1)
                        }
                    }

                    IconButton(
                        onClick = onUndo,
                        enabled = state.canUndo,
                        modifier = Modifier.testTag("studio_undo_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Desfazer",
                        )
                    }
                    IconButton(
                        onClick = onRedo,
                        enabled = state.canRedo,
                        modifier = Modifier.testTag("studio_redo_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Refazer",
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Levels Strip (Térreo, 1º Andar, + Andar, Ver Prédio)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { sketch = true },
                            label = { Text("Desenhar casa") },
                            leadingIcon = { Icon(Icons.Filled.HomeWork, null, Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("studio_draw_house"),
                        )
                    }
                    if (is2DMode && selectedWall != null) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onAddDimension(selectedWall.x1, selectedWall.z1, selectedWall.x2, selectedWall.z2)
                                    onPlanToolChange(PlanTool.SELECT)
                                },
                                label = { Text("Cotar parede") },
                            )
                        }
                    }
                    if (is2DMode && selectedDimension != null) {
                        items(com.example.data.model.DimensionUnit.entries) { unit ->
                            FilterChip(
                                selected = selectedDimension.unit == unit,
                                onClick = { onEditDimension(selectedDimension.copy(unit = unit)) },
                                label = { Text(unit.symbol) },
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val offset = selectedDimension.offsetM
                                    onEditDimension(selectedDimension.copy(offsetM = if (offset == 0f) 0.30f else -offset))
                                },
                                label = { Text("Inverter lado") },
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showHistory = true },
                            modifier = Modifier.testTag("studio_history"),
                            label = {
                                Text(when {
                                    state.saveFailed -> "Histórico · Falha ao salvar"
                                    state.saving -> "Histórico · Salvando…"
                                    else -> "Histórico · Salvo"
                                })
                            },
                        )
                    }
                    items(levels, key = { it.id }) { lvl ->
                        val isSel = lvl.id == activeLevel.id
                        FilterChip(
                            selected = isSel,
                            onClick = { onSelectLevel(lvl.id) },
                            label = { Text(lvl.name, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onAddLevel,
                            label = { Text("+ Andar", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    if (!is2DMode && levels.size > 1) {
                        item {
                            FilterChip(
                                selected = state.showAllLevels,
                                onClick = onToggleShowAllLevels,
                                label = { Text("Ver Todos", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.Layers, null, Modifier.size(14.dp)) },
                            )
                        }
                    }
                }

                // 2D CAD Drawing Toolbar (compact horizontal strip on phones; tablet uses vertical left rail)
                AnimatedVisibility(visible = is2DMode && !isTabletWide) {
                    LazyRow(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.snapToGrid,
                                onClick = onToggleSnap,
                                label = { Text("Grade", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.GridOn, null, Modifier.size(15.dp)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.testTag("studio_snap_btn"),
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showExactMeasureDialog = true },
                                label = { Text("Medidas", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.SquareFoot, null, Modifier.size(15.dp)) },
                                modifier = Modifier.testTag("studio_exact_measure_btn"),
                            )
                        }
                        items(PlanTool.entries) { tool ->
                            FilterChip(
                                selected = state.planTool == tool,
                                onClick = { onPlanToolChange(tool) },
                                label = { Text(tool.labelPt, style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(studioToolIcon(tool), null, Modifier.size(15.dp)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                                modifier = Modifier.testTag("tool_${tool.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
        }

        // Main Interactive Viewport (3-pane SketchUp desktop workspace on tablets >= 840.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            if (isTabletWide && is2DMode) {
                StudioTabletToolRail(
                    activeTool = state.planTool,
                    snapToGrid = state.snapToGrid,
                    onSelectTool = onPlanToolChange,
                    onToggleSnap = onToggleSnap,
                    onOpenExactMeasure = { showExactMeasureDialog = true },
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            ) {
                if (is2DMode) {
                    FloorplanEditor2D(
                        project = project,
                        catalogMap = catalogMap,
                        activeTool = state.planTool,
                        selectedInstanceId = state.selectedPlacedInstanceId,
                        selectedWallId = state.selectedWallId,
                        selectedOpeningId = state.selectedOpeningId,
                        selectedLabelId = state.selectedLabelId,
                        selectedDimensionId = state.selectedDimensionId,
                        snapToGrid = state.snapToGrid,
                        onSelectFurniture = onSelectFurniture,
                        onSelectWall = onSelectWall,
                        onSelectOpening = onSelectOpening,
                        onSelectLabel = onSelectLabel,
                        onSelectDimension = onSelectDimension,
                        onMoveItem = onMoveItem,
                        onMoveEnd = onMoveEnd,
                        onAddWall = onAddWall,
                        onAddRoomBox = onAddRoomBox,
                        onAddOpening = onAddOpening,
                        onAddDimension = onAddDimension,
                        onEditDimension = onEditDimension,
                        onRequestLabel = { x, z -> pendingLabelPos = x to z },
                        modifier = Modifier.testTag("studio_floorplan_2d"),
                    )
                } else {
                RoomBuilderGLView(
                    project = project,
                    loadedModels = state.loadedModels,
                    selectedInstanceId = state.selectedPlacedInstanceId,
                    lightingPreset = state.lightingPreset,
                    showAllLevels = state.showAllLevels,
                    resetTrigger = resetTrigger,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("studio_gl_viewport"),
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    Text(
                        text = "${state.lightingPreset.labelPt} • Norte ${project.compassAngleDeg.toInt()}°",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                if (state.loadingModelIds.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = "Carregando ${state.loadingModelIds.size} 3D…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                        onClick = { resetTrigger++ },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .testTag("studio_reset_cam_btn"),
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Centralizar câmera",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            }

            if (isTabletWide) {
                StudioTabletInspectorPanel(
                    project = project,
                    catalogMap = catalogMap,
                    selectedItem = selectedItem,
                    selectedCatalogItem = selectedCatalogItem,
                    selectedWall = selectedWall,
                    selectedOpening = selectedOpening,
                    selectedLabel = selectedLabel,
                    selectedDimension = selectedDimension,
                    onAddFurnitureClick = { showAddSheet = true },
                    onOpenTemplatesClick = { showTemplatesSheet = true },
                    onSelectFurniture = onSelectFurniture,
                    onSelectWall = onSelectWall,
                    onSelectOpening = onSelectOpening,
                    onRotateDelta = onRotateDelta,
                    onScaleChange = onScaleChange,
                    onElevationChange = onElevationChange,
                    onDuplicateSelected = onDuplicateSelected,
                    onRemoveSelected = onRemoveSelected,
                    onInspectModel = onInspectModel,
                    onUpdateWall = onUpdateWall,
                    onRemoveWall = onRemoveWall,
                    onUpdateOpening = onUpdateOpening,
                    onRemoveOpening = onRemoveOpening,
                    onRemoveLabel = onRemoveLabel,
                    onRemoveDimension = onRemoveDimension,
                    onMoveEnd = onMoveEnd,
                )
            }
        }

        // Bottom Studio Dock (phones & narrow windows; wide tablets use the right docked panel)
        if (!isTabletWide) Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 4.dp,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                // Precision Wall Editor
                AnimatedVisibility(visible = selectedWall != null, enter = expandVertically(), exit = shrinkVertically()) {
                    selectedWall?.let { wall ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = String.format(Locale.US, "Parede • %.2f m", wall.length),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onRemoveWall(wall.id) }) {
                                        Icon(Icons.Filled.Delete, "Remover parede", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onSelectWall(null) }) {
                                        Icon(Icons.Filled.Close, "Fechar seleção", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Espessura:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                listOf(0.10f to "10cm", 0.14f to "14cm", 0.20f to "20cm", 0.25f to "25cm").forEach { (thick, label) ->
                                    val isSel = kotlin.math.abs(wall.thickness - thick) < 0.015f
                                    FilterChip(
                                        selected = isSel,
                                        onClick = { onUpdateWall(wall.id, thick, null, true) },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = String.format(Locale.US, "Altura %.2fm", wall.height),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(86.dp),
                                )
                                Slider(
                                    value = wall.height,
                                    onValueChange = { onUpdateWall(wall.id, null, it, false) },
                                    onValueChangeFinished = onMoveEnd,
                                    valueRange = 1.2f..4.2f,
                                    modifier = Modifier.weight(1f).height(26.dp),
                                )
                            }
                        }
                    }
                }

                // Precision Opening (Door / Window) Editor
                AnimatedVisibility(visible = selectedOpening != null, enter = expandVertically(), exit = shrinkVertically()) {
                    selectedOpening?.let { op ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%s • %.2f×%.2f m", op.type.labelPt, op.widthM, op.heightM),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onRemoveOpening(op.id) }) {
                                        Icon(Icons.Filled.Delete, "Remover abertura", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onSelectOpening(null) }) {
                                        Icon(Icons.Filled.Close, "Fechar seleção", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(OpeningType.entries) { type ->
                                    FilterChip(
                                        selected = op.type == type,
                                        onClick = { onUpdateOpening(op.id, type, null, null, true) },
                                        label = { Text(type.labelPt, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = String.format(Locale.US, "Posição %.0f%%", op.t * 100f),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(86.dp),
                                )
                                Slider(
                                    value = op.t,
                                    onValueChange = { onUpdateOpening(op.id, null, it, null, false) },
                                    onValueChangeFinished = onMoveEnd,
                                    valueRange = 0.15f..0.85f,
                                    modifier = Modifier.weight(1f).height(26.dp),
                                )
                            }
                            if (!op.type.isDoor) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "Peitoril %.2fm", op.elevationM),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(86.dp),
                                    )
                                    Slider(
                                        value = op.elevationM,
                                        onValueChange = { onUpdateOpening(op.id, null, null, it, false) },
                                        onValueChangeFinished = onMoveEnd,
                                        valueRange = 0.2f..1.6f,
                                        modifier = Modifier.weight(1f).height(26.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Contextual bar for selected label / dimension
                val auxLabel = when {
                    selectedLabel != null -> "Rótulo: \"${selectedLabel.text}\"" to { onRemoveLabel(selectedLabel.id) }
                    selectedDimension != null -> "Cota • ${selectedDimension.text}" to { onRemoveDimension(selectedDimension.id) }
                    else -> null
                }

                AnimatedVisibility(visible = auxLabel != null, enter = expandVertically(), exit = shrinkVertically()) {
                    auxLabel?.let { (text, onDelete) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            OutlinedButton(onClick = onDelete) {
                                Icon(Icons.Filled.Delete, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Remover")
                            }
                        }
                    }
                }

                // Selected furniture transform dock
                AnimatedVisibility(
                    visible = selectedItem != null && selectedCatalogItem != null,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    if (selectedItem != null && selectedCatalogItem != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedCatalogItem.namePt,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "X %.2fm • Z %.2fm • %.0f° • %.0f%%",
                                            selectedItem.x,
                                            selectedItem.z,
                                            selectedItem.rotationDeg,
                                            selectedItem.scale * 100f,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onInspectModel(selectedCatalogItem) }) {
                                        Icon(Icons.Outlined.OpenInNew, "Abrir peça em 3D", Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = onDuplicateSelected) {
                                        Icon(Icons.Filled.ContentCopy, "Duplicar", Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = onRemoveSelected) {
                                        Icon(Icons.Filled.Delete, "Remover", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onSelectFurniture(null) }) {
                                        Icon(Icons.Filled.Close, "Fechar seleção", Modifier.size(18.dp))
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = { onRotateDelta(-45f) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.RotateLeft, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("-45°", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { onRotateDelta(45f) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.RotateRight, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("+45°", style = MaterialTheme.typography.labelSmall)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Escala ${String.format(Locale.US, "%.1fx", selectedItem.scale)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Slider(
                                        value = selectedItem.scale,
                                        onValueChange = onScaleChange,
                                        onValueChangeFinished = onMoveEnd,
                                        valueRange = 0.55f..1.65f,
                                        modifier = Modifier.height(26.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Altura ${String.format(Locale.US, "%.2fm", selectedItem.yOffset)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(86.dp),
                                )
                                Slider(
                                    value = selectedItem.yOffset,
                                    onValueChange = onElevationChange,
                                    onValueChangeFinished = onMoveEnd,
                                    valueRange = 0f..1.8f,
                                    modifier = Modifier.weight(1f).height(26.dp),
                                )
                            }
                        }
                    }
                }

                // Placed Items Strip + Add Furniture Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showAddSheet = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("studio_add_furniture_btn"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Adicionar", maxLines = 1)
                    }

                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(activeLevel.items, key = { it.instanceId }) { placed ->
                            val cat = catalogMap[placed.modelId]
                            val isSel = placed.instanceId == state.selectedPlacedInstanceId
                            FilterChip(
                                selected = isSel,
                                onClick = { onSelectFurniture(if (isSel) null else placed.instanceId) },
                                label = { Text(cat?.namePt ?: "Item", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExactMeasureDialog) {
        ExactMeasureDialog(
            onDismiss = { showExactMeasureDialog = false },
            project = project,
            selectedWall = selectedWall,
            onDraw = onDrawPlan,
        )
    }

    if (showTemplatesSheet) {
        PropertyTemplatesSheet(
            onDismiss = { showTemplatesSheet = false },
            onSelectTemplate = { tpl, customName ->
                onCreateFromTemplate(customName, tpl)
                is2DMode = true
            },
        )
    }

    // Add Label Dialog
    pendingLabelPos?.let { (lx, lz) ->
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingLabelPos = null },
            title = { Text("Novo Rótulo na Planta") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Texto do ambiente") },
                    placeholder = { Text("Ex: Sala de Jantar, Varanda") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddLabel(text, lx, lz)
                    pendingLabelPos = null
                }) { Text("Adicionar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingLabelPos = null }) { Text("Cancelar") }
            },
        )
    }

    // Quick-Add Furniture Sheet
    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var quickQuery by remember { mutableStateOf("") }
        val filtered = remember(state.catalog, quickQuery) {
            val q = quickQuery.trim().lowercase()
            if (q.isEmpty()) state.catalog
            else state.catalog.filter { it.namePt.lowercase().contains(q) || it.categoryPt.lowercase().contains(q) }
        }

        ModalBottomSheet(onDismissRequest = { showAddSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Text("Adicionar móvel ao ambiente", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = quickQuery,
                    onValueChange = { quickQuery = it },
                    singleLine = true,
                    placeholder = { Text("Buscar entre ${state.catalog.size} modelos 3D…") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    items(filtered, key = { it.id }) { catItem ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAddModel(catItem.id)
                                    showAddSheet = false
                                },
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                ModelThumbnail(catItem.iconPath, catItem.namePt, loadIcon, Modifier.size(54.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(catItem.namePt, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${catItem.categoryPt} • ${catItem.dimensionsLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(Icons.Filled.Add, "Adicionar", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    // Room Finishes (Real Sweet Home 3D textures!), Dimensions & Solar Compass Sheet
    if (showRoomSettings) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var roomName by remember(project.id) { mutableStateOf(project.name) }

        ModalBottomSheet(onDismissRequest = { showRoomSettings = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Configurações do Ambiente", style = MaterialTheme.typography.titleLarge)

                OutlinedTextField(
                    value = roomName,
                    onValueChange = {
                        roomName = it
                        onUpdateRoomSettings(it, null, null, null, null, null, null)
                    },
                    label = { Text("Nome do projeto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Column {
                    if (project.outline.isNotEmpty()) {
                        Text(String.format(Locale.forLanguageTag("pt-BR"), "Área da planta desenhada: %.2f m²", project.areaSqM))
                    } else {
                    Text(String.format(Locale.US, "Largura: %.1f m", project.widthM), style = MaterialTheme.typography.labelLarge)
                    Slider(value = project.widthM, onValueChange = { onUpdateRoomSettings(null, it, null, null, null, null, null) }, valueRange = 2.5f..16.0f)
                    Text(String.format(Locale.US, "Profundidade: %.1f m", project.depthM), style = MaterialTheme.typography.labelLarge)
                    Slider(value = project.depthM, onValueChange = { onUpdateRoomSettings(null, null, it, null, null, null, null) }, valueRange = 2.5f..16.0f)
                    }
                    Text(String.format(Locale.US, "Bússola Solar (Norte): %.0f°", project.compassAngleDeg), style = MaterialTheme.typography.labelLarge)
                    Slider(value = project.compassAngleDeg, onValueChange = { onUpdateRoomSettings(null, null, null, null, null, null, it) }, valueRange = 0f..360f)
                }

                Text("Piso (Texturas Reais Sweet Home 3D)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(FloorStyle.entries) { style ->
                        TextureSwatchItem(
                            label = style.labelPt,
                            baseHex = style.baseHex,
                            texturePath = style.texturePath,
                            selected = project.floorStyle == style,
                            onClick = { onUpdateRoomSettings(null, null, null, null, style, null, null) },
                        )
                    }
                }

                Text("Paredes (Texturas & Cores)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(WallStyle.entries) { style ->
                        TextureSwatchItem(
                            label = style.labelPt,
                            baseHex = style.baseHex,
                            texturePath = style.texturePath,
                            selected = project.wallStyle == style,
                            onClick = { onUpdateRoomSettings(null, null, null, null, null, style, null) },
                        )
                    }
                }

                if (levels.size > 1) {
                    OutlinedButton(
                        onClick = {
                            onDeleteActiveLevel()
                            showRoomSettings = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Remover andar atual (${activeLevel.name})", color = MaterialTheme.colorScheme.error)
                    }
                }

                Button(onClick = { showRoomSettings = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("Concluir")
                }
            }
        }
    }
    }
}

@Composable
private fun TextureSwatchItem(
    label: String,
    baseHex: Long,
    texturePath: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = texturePath) {
        if (texturePath == null) {
            value = null
        } else {
            value = withContext(Dispatchers.IO) {
                runCatching { context.assets.open(texturePath).use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(baseHex))
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(12.dp),
                ),
        ) {
            bmp?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
