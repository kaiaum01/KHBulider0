package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.model.FloorStyle
import com.example.data.model.LightingPreset
import com.example.data.model.WallStyle
import com.example.ui.KHBuilderViewModel
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.ModelInspectorScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.StudioBuilderScreen
import com.example.ui.screens.TakeoffScreen
import com.example.ui.theme.KHBuilderTheme
import kotlinx.serialization.Serializable

@Serializable data object ProjectsRoute
@Serializable data object StudioRoute
@Serializable data object CatalogRoute
@Serializable data object TakeoffRoute
@Serializable data class InspectorRoute(val modelId: String)

private data class NavTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KHBuilderTheme {
                KHBuilderAppRoot()
            }
        }
    }
}

@Composable
private fun KHBuilderAppRoot(
    vm: KHBuilderViewModel = viewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val isInspector = destination?.hasRoute<InspectorRoute>() == true

    val tabs = remember {
        listOf(
            NavTab(ProjectsRoute, "Projetos", Icons.Filled.Folder, Icons.Outlined.Folder, "nav_projects"),
            NavTab(StudioRoute, "Estúdio 3D", Icons.Filled.ViewInAr, Icons.Outlined.ViewInAr, "nav_studio"),
            NavTab(CatalogRoute, "Catálogo", Icons.Filled.GridView, Icons.Outlined.GridView, "nav_catalog"),
            NavTab(TakeoffRoute, "Quantitativo", Icons.Filled.Calculate, Icons.Outlined.Calculate, "nav_takeoff"),
        )
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    fun navigateTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp && !isInspector

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = if (isInspector) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isInspector && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 2.dp,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        tabs.forEach { tab ->
                            val selected = destination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        tabs.forEach { tab ->
                            val selected = destination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ProjectsRoute,
                    modifier = Modifier.weight(1f),
                ) {
                    composable<CatalogRoute> {
                        CatalogScreen(
                            state = state,
                            favoritesOnly = false,
                            loadIcon = vm::loadIconBitmap,
                            onSearchChange = vm::setSearchQuery,
                            onCategorySelect = vm::selectCategory,
                            onLicenseFilterChange = vm::setLicenseFilter,
                            onInspectModel = { item ->
                                navController.navigate(InspectorRoute(item.id))
                            },
                            onToggleFavorite = vm::toggleFavorite,
                            onToggleFavoritesOnly = vm::toggleFavoritesOnlyInCatalog,
                            onQuickAdd = { modelId ->
                                vm.addModelToActiveRoom(modelId)
                            },
                            onOpenBuilder = { navigateTab(StudioRoute) },
                        )
                    }

                    composable<StudioRoute> {
                        StudioBuilderScreen(
                            state = state,
                            loadIcon = vm::loadIconBitmap,
                            onEnsureRoomLoaded = vm::ensureRoomModelsLoaded,
                            onSelectFurniture = vm::selectPlacedInstance,
                            onSelectWall = { id -> vm.selectElement(wallId = id) },
                            onSelectOpening = { id -> vm.selectElement(openingId = id) },
                            onSelectLabel = { id -> vm.selectElement(labelId = id) },
                            onSelectDimension = { id -> vm.selectElement(dimensionId = id) },
                            onMoveItem = { id, x, z -> vm.movePlacedItem(id, x, z) },
                            onMoveEnd = vm::commitRoomChanges,
                            onRotateDelta = vm::rotateSelectedItem,
                            onScaleChange = vm::setSelectedItemScale,
                            onElevationChange = vm::setSelectedItemElevation,
                            onDuplicateSelected = vm::duplicateSelectedItem,
                            onRemoveSelected = vm::removeSelectedItem,
                            onAddModel = vm::addModelToActiveRoom,
                            onAddWall = vm::addWall,
                            onUpdateWall = { wallId, thick, height, persist ->
                                vm.updateWallDimensions(wallId, thick, height, persist = persist, recordHistory = persist)
                            },
                            onRemoveWall = vm::removeWall,
                            onAddOpening = vm::addOpeningOnWall,
                            onUpdateOpening = { opId, type, t, elev, persist ->
                                vm.updateOpening(opId, type, t, elev, persist = persist, recordHistory = persist)
                            },
                            onRemoveOpening = vm::removeOpening,
                            onUndo = vm::undo,
                            onRedo = vm::redo,
                            onAddDimension = vm::addDimensionLine,
                            onRemoveDimension = vm::removeDimensionLine,
                            onAddLabel = vm::addPlanLabel,
                            onRemoveLabel = vm::removePlanLabel,
                            onPlanToolChange = vm::setPlanTool,
                            onSelectLevel = vm::selectLevel,
                            onAddLevel = vm::addLevel,
                            onDeleteActiveLevel = vm::deleteActiveLevel,
                            onToggleShowAllLevels = vm::toggleShowAllLevels,
                            onToggleSnap = vm::toggleSnapToGrid,
                            onCycleLighting = {
                                val list = LightingPreset.entries
                                val nextIdx = (list.indexOf(state.lightingPreset) + 1) % list.size
                                vm.setLightingPreset(list[nextIdx])
                            },
                            onUpdateRoomSettings = vm::updateActiveRoomSettings,
                            onInspectModel = { item ->
                                navController.navigate(InspectorRoute(item.id))
                            },
                            onShowMessage = vm::showMessage,
                            onCreateStarterRoom = {
                                vm.createProject(
                                    "Sala de Estar",
                                    4.8f,
                                    4.5f,
                                    FloorStyle.OAK,
                                    WallStyle.ALABASTER,
                                )
                            },
                        )
                    }

                    composable<ProjectsRoute> {
                        ProjectsScreen(
                            state = state,
                            onOpenProject = { projectId ->
                                vm.selectProject(projectId)
                                navigateTab(StudioRoute)
                            },
                            onCreateProject = { name, w, d, floor, wall ->
                                vm.createProject(name, w, d, floor, wall)
                                navigateTab(StudioRoute)
                            },
                            onDuplicateProject = vm::duplicateProject,
                            onDeleteProject = vm::deleteProject,
                            onImportProject = { imported ->
                                vm.importProject(imported)
                                navigateTab(StudioRoute)
                            },
                            onShowMessage = vm::showMessage,
                        )
                    }

                    composable<TakeoffRoute> {
                        TakeoffScreen(
                            state = state,
                            onUpdateClientName = vm::updateClientName,
                            onUpdateNotes = vm::updateNotes,
                            onUpdateBudget = vm::updateBudget,
                            onUpdateCustomItemPrice = vm::updateCustomItemPrice,
                            onAddChecklistItem = vm::addChecklistItem,
                            onToggleChecklistItem = vm::toggleChecklistItem,
                            onRemoveChecklistItem = vm::removeChecklistItem,
                            onOpenStudio = { navigateTab(StudioRoute) },
                            onCreateStarterRoom = {
                                vm.createProject(
                                    "Sala de Estar",
                                    4.8f,
                                    4.5f,
                                    FloorStyle.OAK,
                                    WallStyle.ALABASTER,
                                )
                            },
                            onShowMessage = vm::showMessage,
                        )
                    }

                    composable<InspectorRoute> { entry ->
                        val args = entry.toRoute<InspectorRoute>()
                        val item = state.catalogMap[args.modelId]
                        if (item != null) {
                            ModelInspectorScreen(
                                item = item,
                                loadedModel = state.loadedModels[item.id],
                                isLoadingMesh = state.loadingModelIds.contains(item.id),
                                isFavorite = state.favorites.contains(item.id),
                                lightingPreset = state.lightingPreset,
                                onEnsureLoaded = { vm.ensureModelLoaded(item.id) },
                                onLightingChange = vm::setLightingPreset,
                                onToggleFavorite = { vm.toggleFavorite(item.id) },
                                onAddToRoom = {
                                    vm.addModelToActiveRoom(item.id)
                                    navController.popBackStack()
                                    navigateTab(StudioRoute)
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
