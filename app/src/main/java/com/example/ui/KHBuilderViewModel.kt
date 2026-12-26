package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.KHBuilderApp
import com.example.data.model.BudgetSettings
import com.example.data.model.CatalogItem
import com.example.data.model.ChecklistItem
import com.example.data.model.DimensionLine
import com.example.data.model.FloorLevel
import com.example.data.model.FloorStyle
import com.example.data.model.LightingPreset
import com.example.data.model.OpeningType
import com.example.data.model.PlacedItem
import com.example.data.model.DrawingMode
import com.example.data.model.PlanRequest
import com.example.data.model.PlanLabel
import com.example.data.model.PlanPoint
import com.example.data.model.houseProject
import com.example.data.model.outlineWalls
import com.example.data.model.ProjectHistory
import com.example.data.model.RoomProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import com.example.data.model.SavedAppState
import com.example.data.model.WallOpening
import com.example.data.model.openingError
import com.example.data.model.WallStyle
import com.example.data.model.defaultPerimeterWalls
import com.example.engine3d.LoadedModelData
import com.example.engine3d.ObjMtlLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

enum class LicenseFilter(val label: String) {
    ALL("Todas"),
    CC0("CC-0"),
    CC_BY("CC-BY"),
}

enum class PlanTool(val labelPt: String) {
    SELECT("Mover"),
    ROOM_BOX("Retângulo"),
    WALL("Parede"),
    PUSH_PULL("Altura"),
    DOOR("Porta"),
    WINDOW("Janela"),
    DIMENSION("Cota"),
    LABEL("Rótulo"),
}

data class KHBuilderUiState(
    val isLoading: Boolean = true,
    val catalog: List<CatalogItem> = emptyList(),
    val categories: List<Pair<String, Int>> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val projects: List<RoomProject> = emptyList(),
    val activeProjectId: String? = null,
    val searchQuery: String = "",
    val selectedCategory: String? = null,
    val licenseFilter: LicenseFilter = LicenseFilter.ALL,
    val selectedPlacedInstanceId: String? = null,
    val selectedWallId: String? = null,
    val selectedOpeningId: String? = null,
    val selectedLabelId: String? = null,
    val selectedDimensionId: String? = null,
    val planTool: PlanTool = PlanTool.SELECT,
    val showAllLevels: Boolean = false,
    val lightingPreset: LightingPreset = LightingPreset.STUDIO,
    val loadedModels: Map<String, LoadedModelData> = emptyMap(),
    val loadingModelIds: Set<String> = emptySet(),
    val snapToGrid: Boolean = true,
    val favoritesOnlyInCatalog: Boolean = false,
    val histories: Map<String, ProjectHistory> = emptyMap(),
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    val loadFailed: Boolean = false,
    val toastMessage: String? = null,
) {
    val history: ProjectHistory get() = histories[activeProjectId] ?: ProjectHistory()
    val canUndo get() = history.past.isNotEmpty()
    val canRedo get() = history.future.isNotEmpty()

    val activeProject: RoomProject?
        get() = projects.firstOrNull { it.id == activeProjectId } ?: projects.firstOrNull()

    val catalogMap: Map<String, CatalogItem>
        get() = catalog.associateBy { it.id }

    val filteredCatalog: List<CatalogItem>
        get() {
            val q = searchQuery.trim().lowercase()
            return catalog.filter { item ->
                val favOk = !favoritesOnlyInCatalog || favorites.contains(item.id)
                val catOk = selectedCategory == null || item.categoryPt == selectedCategory
                val licOk = when (licenseFilter) {
                    LicenseFilter.ALL -> true
                    LicenseFilter.CC0 -> item.license == "CC-0"
                    LicenseFilter.CC_BY -> item.license.startsWith("CC-BY")
                }
                val qOk = q.isEmpty() ||
                    item.namePt.lowercase().contains(q) ||
                    item.nameEn.lowercase().contains(q) ||
                    item.categoryPt.lowercase().contains(q) ||
                    item.creator.lowercase().contains(q) ||
                    item.tags.any { it.lowercase().contains(q) }
                favOk && catOk && licOk && qOk
            }
        }

    val favoriteItems: List<CatalogItem>
        get() = catalog.filter { favorites.contains(it.id) }
}

class KHBuilderViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as KHBuilderApp
    private val catalogRepo = app.catalogRepository
    private val projectRepo = app.projectRepository

    private val _state = MutableStateFlow(KHBuilderUiState())
    val state: StateFlow<KHBuilderUiState> = _state.asStateFlow()

    private var gestureActive = false
    private var pendingSave: Job? = null
    private var generation = 0L

    init { loadProjects() }

    fun loadProjects() {
        _state.value = _state.value.copy(loadFailed = false, isLoading = true)
        viewModelScope.launch {
            val items = catalogRepo.getAllItems()
            val cats = catalogRepo.getCategories(items)
            val (saved, recovered) = try {
                projectRepo.loadState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, loadFailed = true)
                return@launch
            }
            val activeId = saved.activeProjectId
                ?.takeIf { id -> saved.projects.any { it.id == id } }
                ?: saved.projects.firstOrNull()?.id

            _state.value = _state.value.copy(
                isLoading = false,
                catalog = items,
                categories = cats,
                favorites = saved.favorites,
                projects = saved.projects,
                histories = saved.histories,
                toastMessage = if (recovered) "Projetos recuperados da cópia local." else null,
                activeProjectId = activeId,
            )

            saved.projects.firstOrNull { it.id == activeId }?.let { proj ->
                ensureRoomModelsLoaded(proj)
            }
        }
    }

    suspend fun loadIconBitmap(iconPath: String): Bitmap? = catalogRepo.loadIconBitmap(iconPath)

    fun setSearchQuery(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
    }

    fun selectCategory(category: String?) {
        val next = if (_state.value.selectedCategory == category) null else category
        _state.value = _state.value.copy(selectedCategory = next)
    }

    fun setLicenseFilter(filter: LicenseFilter) {
        _state.value = _state.value.copy(licenseFilter = filter)
    }

    fun setLightingPreset(preset: LightingPreset) {
        _state.value = _state.value.copy(lightingPreset = preset)
    }

    fun setPlanTool(tool: PlanTool) {
        _state.value = _state.value.copy(planTool = tool)
    }

    fun toggleSnapToGrid() {
        _state.value = _state.value.copy(snapToGrid = !_state.value.snapToGrid)
    }

    fun setSnapToGrid(enabled: Boolean) {
        _state.value = _state.value.copy(snapToGrid = enabled)
    }

    fun toggleShowAllLevels() {
        _state.value = _state.value.copy(showAllLevels = !_state.value.showAllLevels)
    }

    fun showMessage(msg: String) {
        _state.value = _state.value.copy(toastMessage = msg)
    }

    fun clearToast() {
        _state.value = _state.value.copy(toastMessage = null)
    }

    fun toggleFavorite(modelId: String) {
        val current = _state.value.favorites
        val updated = if (current.contains(modelId)) current - modelId else current + modelId
        _state.value = _state.value.copy(favorites = updated)
        persistCurrentState()
    }

    fun ensureModelLoaded(modelId: String) {
        val s = _state.value
        if (s.loadedModels.containsKey(modelId) || s.loadingModelIds.contains(modelId)) return
        val cached = ObjMtlLoader.getCached(modelId)
        if (cached != null) {
            _state.value = _state.value.copy(
                loadedModels = _state.value.loadedModels + (modelId to cached)
            )
            return
        }
        val item = s.catalog.firstOrNull { it.id == modelId } ?: return
        _state.value = _state.value.copy(loadingModelIds = _state.value.loadingModelIds + modelId)
        viewModelScope.launch {
            val loaded = ObjMtlLoader.loadModel(app.assets, item)
            val now = _state.value
            val nextLoading = now.loadingModelIds - modelId
            val nextMap = if (loaded != null) now.loadedModels + (modelId to loaded) else now.loadedModels
            _state.value = now.copy(loadedModels = nextMap, loadingModelIds = nextLoading)
        }
    }

    fun ensureRoomModelsLoaded(project: RoomProject) {
        project.resolvedLevels().flatMap { it.items }.map { it.modelId }.distinct().forEach { id ->
            ensureModelLoaded(id)
        }
    }

    // --- Project Management ---

    fun selectProject(projectId: String) {
        val proj = _state.value.projects.firstOrNull { it.id == projectId } ?: return
        gestureActive = false
        _state.value = _state.value.copy(
            activeProjectId = projectId,
            selectedPlacedInstanceId = null,
            selectedWallId = null,
            selectedOpeningId = null,
            selectedLabelId = null,
            selectedDimensionId = null,
        )
        ensureRoomModelsLoaded(proj)
        persistCurrentState()
    }

    fun createProject(
        name: String,
        widthM: Float,
        depthM: Float,
        floorStyle: FloorStyle,
        wallStyle: WallStyle,
    ) {
        val projId = "proj_${UUID.randomUUID().toString().take(8)}"
        val cleanName = name.trim().ifEmpty { "Ambiente ${_state.value.projects.size + 1}" }
        val w = widthM.coerceIn(2.5f, 10f)
        val d = depthM.coerceIn(2.5f, 10f)
        val lvl = FloorLevel(
            id = "${projId}_lvl0",
            name = "Térreo",
            elevationM = 0f,
            heightM = 2.7f,
            walls = defaultPerimeterWalls(projId, w, d, 2.7f),
        )
        val newProj = RoomProject(
            id = projId,
            name = cleanName,
            widthM = w,
            depthM = d,
            heightM = 2.7f,
            floorStyle = floorStyle,
            wallStyle = wallStyle,
            items = emptyList(),
            levels = listOf(lvl),
            activeLevelId = lvl.id,
            updatedAtMillis = System.currentTimeMillis(),
        )
        gestureActive = false
        _state.value = _state.value.copy(
            projects = listOf(newProj) + _state.value.projects,
            activeProjectId = newProj.id,
            selectedPlacedInstanceId = null,
            toastMessage = "Projeto \"$cleanName\" criado",
        )
        persistCurrentState()
    }

    fun createHouse(name: String, points: List<PlanPoint>) {
        if (_state.value.isLoading || _state.value.loadFailed || points.size < 3) return
        val house = points.houseProject("proj_${UUID.randomUUID()}", name)
        gestureActive = false
        clearSelections()
        _state.value = _state.value.copy(
            projects = listOf(house) + _state.value.projects,
            activeProjectId = house.id, planTool = PlanTool.WALL, showAllLevels = false,
            toastMessage = "Planta criada. Desenhe as divisórias e adicione portas e janelas.",
        )
        persistCurrentState()
    }

    fun createProjectFromTemplate(
        name: String,
        template: com.example.data.model.PropertyTemplate,
        floorStyle: FloorStyle = FloorStyle.OAK,
        wallStyle: WallStyle = WallStyle.ALABASTER,
    ) {
        val cleanName = name.trim().ifEmpty { template.titlePt }
        val projId = "proj_${UUID.randomUUID().toString().take(8)}"
        val lvl = com.example.data.model.buildTemplateLevel(
            prefix = projId,
            template = template,
            levelName = "Térreo",
        )
        val newProj = RoomProject(
            id = projId,
            name = cleanName,
            widthM = template.widthM,
            depthM = template.depthM,
            heightM = template.heightM,
            floorStyle = floorStyle,
            wallStyle = wallStyle,
            items = emptyList(),
            levels = listOf(lvl),
            activeLevelId = lvl.id,
            updatedAtMillis = System.currentTimeMillis(),
        )
        gestureActive = false
        _state.value = _state.value.copy(
            projects = listOf(newProj) + _state.value.projects,
            activeProjectId = newProj.id,
            selectedPlacedInstanceId = null,
            selectedWallId = null,
            selectedOpeningId = null,
            toastMessage = "Modelo \"${template.titlePt}\" criado (${String.format(java.util.Locale.US, "%.0f", template.widthM * template.depthM)} m²)",
        )
        persistCurrentState()
    }

    fun duplicateProject(projectId: String) {
        val src = _state.value.projects.firstOrNull { it.id == projectId } ?: return
        val newId = "proj_${UUID.randomUUID().toString().take(8)}"
        val copyLevels = src.resolvedLevels().map { lvl ->
            val wallIdMap = lvl.walls.associate { it.id to "w_${UUID.randomUUID().toString().take(6)}" }
            lvl.copy(
                id = "lvl_${UUID.randomUUID().toString().take(6)}",
                walls = lvl.walls.map { it.copy(id = wallIdMap[it.id] ?: it.id) },
                openings = lvl.openings.map {
                    it.copy(id = "op_${UUID.randomUUID().toString().take(6)}", wallId = wallIdMap[it.wallId] ?: it.wallId)
                },
                items = lvl.items.map { it.copy(instanceId = UUID.randomUUID().toString()) },
                dimensions = lvl.dimensions.map { it.copy(id = "d_${UUID.randomUUID()}", wallId = wallIdMap[it.wallId]) },
                labels = lvl.labels.map { it.copy(id = "l_${UUID.randomUUID()}", sourceWalls = it.sourceWalls.mapNotNull(wallIdMap::get)) },
            )
        }
        val copy = src.copy(
            id = newId,
            name = "${src.name} (Cópia)",
            levels = copyLevels,
            activeLevelId = copyLevels.firstOrNull()?.id,
            items = copyLevels.firstOrNull()?.items.orEmpty(),
            updatedAtMillis = System.currentTimeMillis(),
        )
        gestureActive = false
        _state.value = _state.value.copy(
            projects = listOf(copy) + _state.value.projects,
            activeProjectId = copy.id,
            toastMessage = "Projeto duplicado",
        )
        persistCurrentState()
    }

    fun deleteProject(projectId: String) {
        gestureActive = false
        val remaining = _state.value.projects.filterNot { it.id == projectId }
        val nextActive = if (_state.value.activeProjectId == projectId) {
            remaining.firstOrNull()?.id
        } else {
            _state.value.activeProjectId
        }
        _state.value = _state.value.copy(
            projects = remaining,
            histories = _state.value.histories - projectId,
            activeProjectId = nextActive,
            selectedPlacedInstanceId = null,
            toastMessage = "Projeto removido",
        )
        persistCurrentState()
    }

    fun updateActiveRoomSettings(
        name: String? = null,
        widthM: Float? = null,
        depthM: Float? = null,
        heightM: Float? = null,
        floorStyle: FloorStyle? = null,
        wallStyle: WallStyle? = null,
        compassAngleDeg: Float? = null,
    ) {
        updateActiveProject { proj ->
            val newW = if (proj.outline.isNotEmpty()) proj.widthM else (widthM ?: proj.widthM).coerceIn(2.5f, 18f)
            val newD = if (proj.outline.isNotEmpty()) proj.depthM else (depthM ?: proj.depthM).coerceIn(2.5f, 18f)
            val newH = (heightM ?: proj.heightM).coerceIn(2.2f, 4.5f)
            val resizedLevels = if (widthM != null || depthM != null) {
                proj.resolvedLevels().map { lvl ->
                    val hasOnlyPerimeter = lvl.walls.size == 4 && lvl.walls.all { it.id.contains("_w_") }
                    lvl.copy(
                        heightM = newH,
                        walls = if (hasOnlyPerimeter) {
                            defaultPerimeterWalls(proj.id, newW, newD, newH)
                        } else lvl.walls,
                        items = lvl.items.map { item ->
                            item.copy(
                                x = item.x.coerceIn(-newW * 0.45f, newW * 0.45f),
                                z = item.z.coerceIn(-newD * 0.45f, newD * 0.45f),
                            )
                        },
                    )
                }
            } else {
                proj.resolvedLevels().map { it.copy(heightM = newH) }
            }
            val activeLvl = resizedLevels.firstOrNull { it.id == proj.activeLevelId } ?: resizedLevels.first()
            proj.copy(
                name = name?.trim()?.takeIf { it.isNotEmpty() } ?: proj.name,
                widthM = newW,
                depthM = newD,
                heightM = newH,
                floorStyle = floorStyle ?: proj.floorStyle,
                wallStyle = wallStyle ?: proj.wallStyle,
                compassAngleDeg = compassAngleDeg ?: proj.compassAngleDeg,
                levels = resizedLevels,
                items = activeLvl.items,
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
    }

    // --- Multiple Levels (Andares) ---

    fun selectLevel(levelId: String) {
        updateActiveProject { proj ->
            val lvl = proj.resolvedLevels().firstOrNull { it.id == levelId } ?: return@updateActiveProject proj
            proj.copy(activeLevelId = lvl.id, items = lvl.items)
        }
        clearSelections()
    }

    fun addLevel() {
        val proj = _state.value.activeProject ?: return
        val levels = proj.resolvedLevels()
        val index = levels.size
        val newLvlId = "lvl_${UUID.randomUUID().toString().take(6)}"
        val elevation = levels.sumOf { it.heightM.toDouble() }.toFloat()
        val newLvl = FloorLevel(
            id = newLvlId,
            name = "${index}º Andar",
            elevationM = elevation,
            heightM = proj.heightM,
            walls = if (proj.outline.isEmpty()) defaultPerimeterWalls(newLvlId, proj.widthM, proj.depthM, proj.heightM)
                else proj.outline.outlineWalls(newLvlId, proj.heightM),
        )
        updateActiveProject { p ->
            p.copy(
                levels = p.resolvedLevels() + newLvl,
                activeLevelId = newLvlId,
                items = emptyList(),
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
        clearSelections()
        showMessage("${newLvl.name} adicionado")
    }

    fun deleteActiveLevel() {
        val proj = _state.value.activeProject ?: return
        val levels = proj.resolvedLevels()
        if (levels.size <= 1) return
        val remaining = levels.filterNot { it.id == proj.activeLevel().id }
        val next = remaining.last()
        updateActiveProject { p ->
            p.copy(
                levels = remaining.mapIndexed { idx, l -> l.copy(elevationM = idx * p.heightM) },
                activeLevelId = next.id,
                items = next.items,
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
        clearSelections()
        showMessage("Andar removido")
    }

    // --- Walls, Openings, Dimensions & Labels ---

    // FloorplanEditor2D already resolves the grid, axes and exact endpoints.
    fun addWall(x1: Float, z1: Float, x2: Float, z2: Float) {
        val level = _state.value.activeProject?.activeLevel() ?: return
        drawPlan(PlanRequest(
            mode = DrawingMode.WALL, x = x1, z = z1,
            length = kotlin.math.hypot(x2 - x1, z2 - z1),
            angle = Math.toDegrees(kotlin.math.atan2((z2 - z1).toDouble(), (x2 - x1).toDouble())).toFloat(),
            height = level.heightM,
        ))
    }

    fun addRoomBox(x1: Float, z1: Float, x2: Float, z2: Float) {
        val level = _state.value.activeProject?.activeLevel() ?: return
        drawPlan(PlanRequest(
            mode = DrawingMode.ROOM, x = (x1 + x2) / 2, z = (z1 + z2) / 2,
            length = kotlin.math.abs(x2 - x1), depth = kotlin.math.abs(z2 - z1),
            height = level.heightM,
        ))
    }

    fun drawPlan(request: PlanRequest) {
        val project = _state.value.activeProject ?: return
        val draft = try {
            request.draft(project)
        } catch (error: IllegalArgumentException) {
            showMessage(error.message ?: "Verifique as medidas.")
            return
        }
        updateActiveLevel { draft.applyTo(it) }
        selectElement(wallId = draft.walls.first().id)
        showMessage(if (draft.walls.size == 1) "Parede criada" else "Cômodo criado")
    }

    fun removeWall(wallId: String) {
        updateActiveLevel { lvl ->
            lvl.copy(
                walls = lvl.walls.filterNot { it.id == wallId },
                openings = lvl.openings.filterNot { it.wallId == wallId },
                dimensions = lvl.dimensions.filterNot { it.wallId == wallId },
                labels = lvl.labels.filterNot { wallId in it.sourceWalls },
            )
        }
        _state.value = _state.value.copy(selectedWallId = null)
    }

    fun addOpeningOnWall(wallId: String, t: Float, type: OpeningType) {
        val op = WallOpening(
            id = "op_${UUID.randomUUID().toString().take(8)}",
            wallId = wallId,
            type = type,
            t = t.coerceIn(0.18f, 0.82f),
        )
        val level = _state.value.activeProject?.activeLevel() ?: return
        level.openingError(op)?.let { return showMessage(it) }
        updateActiveLevel { lvl -> lvl.copy(openings = lvl.openings + op) }
        _state.value = _state.value.copy(
            selectedOpeningId = op.id,
            selectedWallId = null,
            toastMessage = "${type.labelPt} adicionada na parede",
        )
    }

    fun removeOpening(openingId: String) {
        updateActiveLevel { lvl -> lvl.copy(openings = lvl.openings.filterNot { it.id == openingId }) }
        _state.value = _state.value.copy(selectedOpeningId = null)
    }

    fun addDimensionLine(x1: Float, z1: Float, x2: Float, z2: Float) {
        val project = _state.value.activeProject ?: return
        val level = project.activeLevel()
        val wall = level.walls.find {
            (it.x1 == x1 && it.z1 == z1 && it.x2 == x2 && it.z2 == z2) ||
                (it.x2 == x1 && it.z2 == z1 && it.x1 == x2 && it.z1 == z2)
        }
        val dim = DimensionLine(
            id = "dim_${UUID.randomUUID().toString().take(8)}",
            x1 = x1, z1 = z1, x2 = x2, z2 = z2, offsetM = 0.30f, wallId = wall?.id,
        )
        if (dim.lengthM < 0.2f) return showMessage("A cota precisa ter pelo menos 20 cm.")
        val existing = level.dimensions.find {
            (it.x1 == x1 && it.z1 == z1 && it.x2 == x2 && it.z2 == z2) ||
                (it.x2 == x1 && it.z2 == z1 && it.x1 == x2 && it.z1 == z2)
        }
        if (existing != null) {
            selectElement(dimensionId = existing.id)
            return
        }
        val fitted = dim.fitTo(project)
        val placed = if (fitted.offsetM < 0.15f) dim.copy(offsetM = -0.30f).fitTo(project) else fitted
        updateActiveLevel { it.copy(dimensions = it.dimensions + placed) }
        selectElement(dimensionId = dim.id)
        showMessage("Cota de ${dim.text} adicionada")
    }

    fun editDimension(dimension: DimensionLine) {
        val project = _state.value.activeProject ?: return
        val fitted = dimension.fitTo(project)
        updateActiveLevel { level ->
            level.copy(dimensions = level.dimensions.map { if (it.id == fitted.id) fitted else it })
        }
    }

    fun removeDimensionLine(id: String) {
        updateActiveLevel { lvl -> lvl.copy(dimensions = lvl.dimensions.filterNot { it.id == id }) }
        _state.value = _state.value.copy(selectedDimensionId = null)
    }

    fun addPlanLabel(text: String, x: Float, z: Float) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val lbl = PlanLabel(
            id = "lbl_${UUID.randomUUID().toString().take(8)}",
            text = clean,
            x = x,
            z = z,
        )
        updateActiveLevel { lvl -> lvl.copy(labels = lvl.labels + lbl) }
        _state.value = _state.value.copy(selectedLabelId = lbl.id, toastMessage = "Rótulo adicionado")
    }

    fun removePlanLabel(id: String) {
        updateActiveLevel { lvl -> lvl.copy(labels = lvl.labels.filterNot { it.id == id }) }
        _state.value = _state.value.copy(selectedLabelId = null)
    }

    fun selectElement(
        instanceId: String? = null,
        wallId: String? = null,
        openingId: String? = null,
        labelId: String? = null,
        dimensionId: String? = null,
    ) {
        _state.value = _state.value.copy(
            selectedPlacedInstanceId = instanceId,
            selectedWallId = wallId,
            selectedOpeningId = openingId,
            selectedLabelId = labelId,
            selectedDimensionId = dimensionId,
        )
    }

    private fun clearSelections() {
        selectElement()
    }

    // --- Furniture Placement & Transform ---

    fun addModelToActiveRoom(modelId: String) {
        val catalogItem = _state.value.catalog.firstOrNull { it.id == modelId } ?: return
        var active = _state.value.activeProject
        if (active == null) {
            createProject("Meu Ambiente", 4.6f, 4.6f, FloorStyle.OAK, WallStyle.ALABASTER)
            active = _state.value.activeProject ?: return
        }
        ensureModelLoaded(modelId)
        val lvl = active.activeLevel()
        val offsetIndex = lvl.items.size % 5
        val offset = (offsetIndex - 2) * 0.25f
        val newInstance = PlacedItem(
            instanceId = UUID.randomUUID().toString(),
            modelId = modelId,
            x = offset.coerceIn(-active.widthM * 0.35f, active.widthM * 0.35f),
            z = (offset * 0.6f).coerceIn(-active.depthM * 0.35f, active.depthM * 0.35f),
            rotationDeg = 0f,
            scale = 1f,
        )
        updateActiveLevel { l -> l.copy(items = l.items + newInstance) }
        selectElement(instanceId = newInstance.instanceId)
        _state.value = _state.value.copy(toastMessage = "${catalogItem.namePt} adicionado ao Estúdio")
    }

    fun selectPlacedInstance(instanceId: String?) {
        selectElement(instanceId = instanceId)
    }

    fun movePlacedItem(instanceId: String, newX: Float, newZ: Float, applySnap: Boolean = _state.value.snapToGrid) {
        val proj = _state.value.activeProject ?: return
        val halfW = proj.widthM * 0.46f
        val halfD = proj.depthM * 0.46f
        val sx = if (applySnap) (Math.round(newX * 4f) / 4f) else newX
        val sz = if (applySnap) (Math.round(newZ * 4f) / 4f) else newZ
        updateActiveLevel(persist = false) { lvl ->
            lvl.copy(items = lvl.items.map { item ->
                if (item.instanceId == instanceId) {
                    item.copy(x = sx.coerceIn(-halfW, halfW), z = sz.coerceIn(-halfD, halfD))
                } else item
            })
        }
    }

    fun finishPendingGesture() {
        if (gestureActive) commitRoomChanges()
    }

    fun commitRoomChanges() {
        gestureActive = false
        persistCurrentState()
    }

    fun rotateSelectedItem(deltaDeg: Float) {
        val sel = _state.value.selectedPlacedInstanceId ?: return
        updateActiveLevel { lvl ->
            lvl.copy(items = lvl.items.map { item ->
                if (item.instanceId == sel) {
                    item.copy(rotationDeg = ((item.rotationDeg + deltaDeg) % 360f + 360f) % 360f)
                } else item
            })
        }
    }

    fun setSelectedItemScale(scale: Float) {
        val sel = _state.value.selectedPlacedInstanceId ?: return
        updateActiveLevel(persist = false) { lvl ->
            lvl.copy(items = lvl.items.map { item ->
                if (item.instanceId == sel) item.copy(scale = scale.coerceIn(0.5f, 1.8f)) else item
            })
        }
    }

    fun setSelectedItemElevation(yOffset: Float) {
        val sel = _state.value.selectedPlacedInstanceId ?: return
        updateActiveLevel(persist = false) { lvl ->
            lvl.copy(items = lvl.items.map { item ->
                if (item.instanceId == sel) item.copy(yOffset = yOffset.coerceIn(0f, 2.2f)) else item
            })
        }
    }

    fun duplicateSelectedItem() {
        val sel = _state.value.selectedPlacedInstanceId ?: return
        val proj = _state.value.activeProject ?: return
        val original = proj.activeLevel().items.firstOrNull { it.instanceId == sel } ?: return
        val copy = original.copy(
            instanceId = UUID.randomUUID().toString(),
            x = (original.x + 0.35f).coerceIn(-proj.widthM * 0.44f, proj.widthM * 0.44f),
            z = (original.z + 0.35f).coerceIn(-proj.depthM * 0.44f, proj.depthM * 0.44f),
        )
        updateActiveLevel { lvl -> lvl.copy(items = lvl.items + copy) }
        selectElement(instanceId = copy.instanceId)
    }

    fun removeSelectedItem() {
        val sel = _state.value.selectedPlacedInstanceId ?: return
        updateActiveLevel { lvl -> lvl.copy(items = lvl.items.filterNot { it.instanceId == sel }) }
        clearSelections()
    }

    fun toggleFavoritesOnlyInCatalog() {
        _state.value = _state.value.copy(
            favoritesOnlyInCatalog = !_state.value.favoritesOnlyInCatalog
        )
    }

    fun undo() = moveHistory(-1)
    fun redo() = moveHistory(1)

    fun moveHistory(steps: Int) {
        val current = _state.value
        val active = current.activeProject ?: return
        val (snapshot, history) = current.history.move(active, steps) ?: return
        gestureActive = false
        _state.value = current.copy(
            projects = current.projects.map { if (it.id == active.id) snapshot else it },
            histories = current.histories + (active.id to history),
        )
        clearSelections()
        ensureRoomModelsLoaded(snapshot)
        persistCurrentState()
    }

    fun updateWallDimensions(
        wallId: String,
        thickness: Float? = null,
        height: Float? = null,
        persist: Boolean = true,
        recordHistory: Boolean = persist,
    ) {
        updateActiveLevel(persist = persist, recordHistory = recordHistory) { lvl ->
            val minimum = lvl.openings.filter { it.wallId == wallId }
                .maxOfOrNull { it.heightM + it.elevationM } ?: 0f
            lvl.copy(walls = lvl.walls.map { w ->
                if (w.id == wallId) {
                    w.copy(
                        thickness = (thickness ?: w.thickness).coerceIn(0.08f, 0.35f),
                        height = (height ?: w.height).coerceIn(1.2f, 4.2f).coerceAtLeast(minimum),
                    )
                } else w
            })
        }
    }

    fun updateOpening(
        openingId: String,
        type: OpeningType? = null,
        t: Float? = null,
        elevationM: Float? = null,
        persist: Boolean = true,
        recordHistory: Boolean = persist,
    ) {
        val level = _state.value.activeProject?.activeLevel() ?: return
        val op = level.openings.find { it.id == openingId } ?: return
        val changed = op.copy(
            type = type ?: op.type,
            widthM = type?.defaultWidthM ?: op.widthM,
            heightM = type?.defaultHeightM ?: op.heightM,
            elevationM = (elevationM ?: type?.defaultElevationM ?: op.elevationM).coerceIn(0f, 1.8f),
            t = t?.coerceIn(0.15f, 0.85f) ?: op.t,
        )
        level.openingError(changed)?.let { return showMessage(it) }
        updateActiveLevel(persist = persist, recordHistory = recordHistory) { lvl ->
            lvl.copy(openings = lvl.openings.map { if (it.id == openingId) changed else it })
        }
    }

    // --- Budget, Client, Notes & Field Checklist ---

    fun updateClientName(name: String) {
        updateActiveProject(recordHistory = false) { it.copy(clientName = name) }
    }

    fun updateNotes(notes: String) {
        updateActiveProject(recordHistory = false) { it.copy(notes = notes) }
    }

    fun updateBudget(transform: (BudgetSettings) -> BudgetSettings) {
        updateActiveProject(recordHistory = false) { it.copy(budget = transform(it.budget)) }
    }

    fun updateCustomItemPrice(modelId: String, price: Float) {
        updateActiveProject(recordHistory = false) { proj ->
            val nextPrices = if (price <= 0f) {
                proj.budget.customItemPrices - modelId
            } else {
                proj.budget.customItemPrices + (modelId to price)
            }
            proj.copy(budget = proj.budget.copy(customItemPrices = nextPrices))
        }
    }

    fun addChecklistItem(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val item = ChecklistItem(id = "chk_${UUID.randomUUID().toString().take(8)}", text = clean, done = false)
        updateActiveProject(recordHistory = false) { it.copy(checklist = it.checklist + item) }
    }

    fun toggleChecklistItem(id: String) {
        updateActiveProject(recordHistory = false) { proj ->
            proj.copy(checklist = proj.checklist.map { if (it.id == id) it.copy(done = !it.done) else it })
        }
    }

    fun removeChecklistItem(id: String) {
        updateActiveProject(recordHistory = false) { proj ->
            proj.copy(checklist = proj.checklist.filterNot { it.id == id })
        }
    }

    fun importProject(imported: RoomProject) {
        val newId = "proj_${UUID.randomUUID().toString().take(8)}"
        val normalized = imported.copy(
            id = newId,
            updatedAtMillis = System.currentTimeMillis(),
        )
        gestureActive = false
        _state.value = _state.value.copy(
            projects = listOf(normalized) + _state.value.projects,
            activeProjectId = newId,
            toastMessage = "Projeto \"${normalized.name}\" importado",
        )
        ensureRoomModelsLoaded(normalized)
        persistCurrentState()
    }

    private fun updateActiveLevel(persist: Boolean = true, recordHistory: Boolean = persist, transform: (FloorLevel) -> FloorLevel) {
        updateActiveProject(persist = persist, recordHistory = recordHistory) { proj ->
            val all = proj.resolvedLevels()
            val activeId = proj.activeLevel().id
            val updated = all.map { if (it.id == activeId) transform(it) else it }
            val newActive = updated.first { it.id == activeId }
            proj.copy(
                levels = updated,
                activeLevelId = activeId,
                items = newActive.items,
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
    }

    private fun updateActiveProject(
        persist: Boolean = true,
        recordHistory: Boolean = persist,
        transform: (RoomProject) -> RoomProject,
    ) {
        val current = _state.value
        val active = current.activeProject ?: return
        val changed = transform(active).copy(updatedAtMillis = active.updatedAtMillis)
        if (changed == active) {
            if (persist && gestureActive) commitRoomChanges()
            return
        }
        val record = if (persist) recordHistory else !gestureActive
        gestureActive = !persist
        val updated = changed.copy(updatedAtMillis = System.currentTimeMillis())
        _state.value = current.copy(
            projects = current.projects.map { if (it.id == active.id) updated else it },
            histories = if (record) current.histories + (active.id to current.history.record(active))
                else current.histories,
        )
        persistCurrentState(defer = !persist)
    }

    fun retrySave() = persistCurrentState()

    private fun persistCurrentState(defer: Boolean = false) {
        val s = _state.value
        if (s.isLoading || s.loadFailed) return
        val revision = ++generation
        pendingSave?.cancel()
        _state.value = s.copy(saving = true, saveFailed = false)
        pendingSave = viewModelScope.launch {
            if (defer) delay(400)
            try {
                projectRepo.saveState(SavedAppState(
                    favorites = s.favorites,
                    projects = s.projects,
                    activeProjectId = s.activeProjectId,
                    histories = s.histories,
                ))
                if (revision == generation) _state.value = _state.value.copy(saving = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (revision == generation) {
                    _state.value = _state.value.copy(saving = false, saveFailed = true)
                }
            }
        }
    }
}
