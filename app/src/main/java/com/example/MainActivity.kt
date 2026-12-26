package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.TakeoffCalculator
import com.example.update.AutoUpdateGate
import com.example.data.model.FloorStyle
import com.example.data.model.LightingPreset
import com.example.data.model.WallStyle
import com.example.firebase.signOutFromKh
import com.example.ui.KHBuilderViewModel
import com.example.ui.kh.AuthScreen
import com.example.ui.kh.KhBimScreen
import com.example.ui.kh.KhClientsScreen
import com.example.ui.kh.KhHomeScreen
import com.example.ui.kh.KhOfflineBanner
import com.example.ui.kh.KhProjectsScreen
import com.example.ui.kh.KhToolsScreen
import com.example.ui.kh.KhWorkspaceViewModel
import com.example.ui.kh.KhWorksScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.ModelInspectorScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.StudioBuilderScreen
import com.example.ui.screens.TakeoffScreen
import com.example.ui.theme.KHBuilderTheme
import com.example.ui.theme.KhBorder
import com.example.ui.theme.KhObsidianBg
import com.example.ui.theme.KhSage
import com.example.ui.theme.KhSageContainer
import com.example.ui.theme.KhSurface
import com.example.ui.theme.KhTextMuted
import com.example.ui.theme.KhTextPrimary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable

// Super-App KH Engenharia top-level routes
@Serializable data object HomeRoute
@Serializable data object ClientsRoute
@Serializable data object KhProjectsRoute
@Serializable data object WorksRoute
@Serializable data object ToolsRoute

// Integrated KHBuilder 3D module routes
@Serializable data object RoomManagerRoute
@Serializable data object StudioRoute
@Serializable data object CatalogRoute
@Serializable data object TakeoffRoute
@Serializable data object BimRoute
@Serializable data object SettingsRoute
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
                KhEngenhariaRoot()
            }
        }
    }
}

@Composable
private fun KhEngenhariaRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var manualUpdateTrigger by remember { mutableStateOf(0) }
    var pendingUpdateToast by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    AutoUpdateGate(
        manualCheckTrigger = manualUpdateTrigger,
        onManualCheckResult = { msg -> pendingUpdateToast = msg },
    )

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthenticated = {
                currentUser = Firebase.auth.currentUser
            },
            onCheckUpdate = { manualUpdateTrigger++ },
            updateStatusMessage = pendingUpdateToast,
        )
    } else {
        key(user.uid) {
            val app = LocalContext.current.applicationContext as Application
            val workspaceVm: KhWorkspaceViewModel = viewModel(
                key = "kh_ws_${user.uid}",
                factory = KhWorkspaceViewModel.factory(app, user.uid),
            )
            val builderVm: KHBuilderViewModel = viewModel(key = "kh_builder_${user.uid}")
            LaunchedEffect(pendingUpdateToast) {
                pendingUpdateToast?.let { msg ->
                    workspaceVm.showToast(msg)
                    pendingUpdateToast = null
                }
            }
            KhAuthenticatedShell(
                userName = user.displayName.orEmpty().ifBlank { "Kaio Henrique" },
                userEmail = user.email.orEmpty(),
                workspaceVm = workspaceVm,
                builderVm = builderVm,
                onCheckUpdate = { manualUpdateTrigger++ },
            )
        }
    }
}

@Composable
private fun KhAuthenticatedShell(
    userName: String,
    userEmail: String,
    workspaceVm: KhWorkspaceViewModel,
    builderVm: KHBuilderViewModel,
    onCheckUpdate: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val builderState by builderVm.state.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        builderVm.finishPendingGesture()
    }
    val isOnline by workspaceVm.isOnline.collectAsStateWithLifecycle()
    val isAdminVerified by workspaceVm.isAdminVerified.collectAsStateWithLifecycle()
    val portalError by workspaceVm.portalError.collectAsStateWithLifecycle()
    val clients by workspaceVm.clients.collectAsStateWithLifecycle()
    val accessRequests by workspaceVm.accessRequests.collectAsStateWithLifecycle()
    val serviceRequests by workspaceVm.serviceRequests.collectAsStateWithLifecycle()
    val projects by workspaceVm.projects.collectAsStateWithLifecycle()
    val contracts by workspaceVm.contracts.collectAsStateWithLifecycle()
    val contractorSettings by workspaceVm.contractorSettings.collectAsStateWithLifecycle()
    val selectedMilestones by workspaceVm.selectedMilestones.collectAsStateWithLifecycle()
    val selectedDocuments by workspaceVm.selectedDocuments.collectAsStateWithLifecycle()
    val selectedMessages by workspaceVm.selectedMessages.collectAsStateWithLifecycle()
    val works by workspaceVm.works.collectAsStateWithLifecycle()
    val proposals by workspaceVm.proposals.collectAsStateWithLifecycle()
    val installments by workspaceVm.installments.collectAsStateWithLifecycle()
    val agendaEvents by workspaceVm.agendaEvents.collectAsStateWithLifecycle()
    val visitReports by workspaceVm.visitReports.collectAsStateWithLifecycle()
    val deliveryItems by workspaceVm.deliveryItems.collectAsStateWithLifecycle()
    val wsToast by workspaceVm.toastMessage.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val isBuilderSubScreen =
        destination?.hasRoute<RoomManagerRoute>() == true ||
            destination?.hasRoute<StudioRoute>() == true ||
            destination?.hasRoute<CatalogRoute>() == true ||
            destination?.hasRoute<TakeoffRoute>() == true ||
            destination?.hasRoute<BimRoute>() == true ||
            destination?.hasRoute<InspectorRoute>() == true

    val isSettingsScreen = destination?.hasRoute<SettingsRoute>() == true
    val hidePrimaryChrome = isBuilderSubScreen || isSettingsScreen
    val isInspector = destination?.hasRoute<InspectorRoute>() == true

    val appPrefs by com.example.settings.AppPreferences.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        val loaded = com.example.settings.AppPreferences.get(context)
        builderVm.setSnapToGrid(loaded.defaultSnapToGrid)
        builderVm.setLightingPreset(loaded.defaultLightingPreset)
    }

    val tabs = remember {
        listOf(
            NavTab(HomeRoute, "Início", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavTab(ClientsRoute, "Clientes", Icons.Filled.Group, Icons.Outlined.Group, "nav_clients"),
            NavTab(KhProjectsRoute, "Projetos", Icons.Filled.Architecture, Icons.Outlined.Architecture, "nav_projects"),
            NavTab(WorksRoute, "Obras", Icons.Filled.Construction, Icons.Outlined.Construction, "nav_works"),
            NavTab(ToolsRoute, "Ferram.", Icons.Filled.GridView, Icons.Outlined.GridView, "nav_tools"),
        )
    }

    LaunchedEffect(builderState.toastMessage) {
        val msg = builderState.toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            builderVm.clearToast()
        }
    }

    LaunchedEffect(wsToast) {
        val msg = wsToast
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            workspaceVm.clearToast()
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
        val useRail = maxWidth >= 600.dp && !hidePrimaryChrome

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = KhObsidianBg,
            contentWindowInsets = if (isInspector) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!hidePrimaryChrome && !useRail) {
                    NavigationBar(
                        containerColor = KhSurface,
                        tonalElevation = 0.dp,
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
                                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = KhSage,
                                    selectedTextColor = KhSage,
                                    indicatorColor = KhSageContainer,
                                    unselectedIconColor = KhTextMuted,
                                    unselectedTextColor = KhTextMuted,
                                ),
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                KhOfflineBanner(visible = !isOnline && appPrefs.showOfflineBanner)
                if (builderState.saveFailed) {
                    TextButton(onClick = builderVm::retrySave, modifier = Modifier.fillMaxWidth()) {
                        Text("Alterações não salvas. Toque para tentar novamente.")
                    }
                }
                if (isBuilderSubScreen && (builderState.loadFailed || builderState.isLoading)) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = {},
                        title = { Text(if (builderState.loadFailed) "Falha ao abrir projetos" else "Abrindo projetos…") },
                        text = {
                            if (builderState.loadFailed) Text("Os arquivos locais foram preservados. A edição está bloqueada até a leitura ser concluída.")
                        },
                        confirmButton = {
                            if (builderState.loadFailed) {
                                TextButton(onClick = builderVm::loadProjects) { Text("Tentar novamente") }
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { navController.popBackStack() }) { Text("Voltar") }
                        },
                    )
                }

                // Contextual sub-bar when inside the KHBuilder 3D suite
                if (isBuilderSubScreen && !isInspector) {
                    val activeRoom = builderState.activeProject
                    Surface(
                        color = KhSurface,
                        border = BorderStroke(1.dp, KhBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Voltar ao KH Engenharia",
                                        tint = KhSage,
                                    )
                                }
                                Text(
                                    text = "KHBuilder 3D",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = KhTextPrimary,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { navController.navigate(CatalogRoute) { launchSingleTop = true } },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Catálogo", color = KhSage)
                                }
                                TextButton(
                                    onClick = { navController.navigate(TakeoffRoute) { launchSingleTop = true } },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Orçar", color = KhSage)
                                }
                                TextButton(
                                    onClick = { navController.navigate(BimRoute) { launchSingleTop = true } },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("IFC", color = KhSage)
                                }
                                if (destination?.hasRoute<TakeoffRoute>() == true && activeRoom != null) {
                                    TextButton(
                                        onClick = {
                                            val takeoff = TakeoffCalculator.calculate(activeRoom, builderState.catalogMap)
                                            workspaceVm.createProposalFromTakeoff(activeRoom, takeoff)
                                        },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(Icons.Filled.RequestQuote, contentDescription = null, tint = KhSage, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Proposta", color = KhSage)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.weight(1f)) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = KhSurface,
                            header = {
                                androidx.compose.foundation.Image(
                                    painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_kh_admin_logo),
                                    contentDescription = "KH Engenharia",
                                    modifier = Modifier
                                        .padding(top = 12.dp, bottom = 8.dp)
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            },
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
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                                        selectedIconColor = KhSage,
                                        selectedTextColor = KhSage,
                                        indicatorColor = KhSageContainer,
                                        unselectedIconColor = KhTextMuted,
                                        unselectedTextColor = KhTextMuted,
                                    ),
                                    modifier = Modifier.testTag(tab.tag),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                                modifier = Modifier.padding(bottom = 12.dp).testTag("rail_settings_button"),
                            ) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Filled.Settings,
                                    contentDescription = "Configurações",
                                    tint = KhSage,
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        modifier = Modifier.weight(1f),
                    ) {
                        composable<HomeRoute> {
                            KhHomeScreen(
                                userName = userName,
                                userEmail = userEmail,
                                isAdminVerified = isAdminVerified,
                                portalError = portalError,
                                accessRequests = accessRequests,
                                serviceRequests = serviceRequests,
                                projects = projects,
                                works = works,
                                installments = installments,
                                agendaEvents = agendaEvents,
                                room3dCount = builderState.projects.size,
                                onOpenClients = { navigateTab(ClientsRoute) },
                                onOpenProjects = { navigateTab(KhProjectsRoute) },
                                onOpenWorks = { navigateTab(WorksRoute) },
                                onOpenTools = { navigateTab(ToolsRoute) },
                                onOpenStudio3D = { navController.navigate(StudioRoute) { launchSingleTop = true } },
                                onOpenSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                                onCheckUpdate = onCheckUpdate,
                                onSignOut = {
                                    signOutFromKh(credentialManager = credentialManager, scope = scope)
                                },
                            )
                        }

                        composable<ClientsRoute> {
                            KhClientsScreen(
                                clients = clients,
                                accessRequests = accessRequests,
                                serviceRequests = serviceRequests,
                                projects = projects,
                                contracts = contracts,
                                proposals = proposals,
                                onApproveAccess = workspaceVm::approveAccessRequest,
                                onDeclineAccess = { id -> workspaceVm.declineAccessRequest(id) },
                                onConvertRequest = workspaceVm::convertServiceRequestToProject,
                                onArchiveRequest = workspaceVm::archiveServiceRequest,
                                onOpenProjects = { navigateTab(KhProjectsRoute) },
                            )
                        }

                        composable<KhProjectsRoute> {
                            KhProjectsScreen(
                                projects = projects,
                                localRooms = builderState.projects,
                                selectedMilestones = selectedMilestones,
                                selectedDocuments = selectedDocuments,
                                selectedMessages = selectedMessages,
                                onWatchProject = workspaceVm::watchProjectDetails,
                                onCreatePortalProject = workspaceVm::createPortalProject,
                                onUpdateProjectStatus = workspaceVm::updateProjectStatus,
                                onAddMilestone = workspaceVm::addMilestone,
                                onToggleMilestone = workspaceVm::toggleMilestone,
                                onSendMessage = workspaceVm::sendProjectMessage,
                                onOpenRoomInStudio = { roomId ->
                                    builderVm.selectProject(roomId)
                                    navController.navigate(StudioRoute) { launchSingleTop = true }
                                },
                                onCreate3DRoom = { name, w, d, floor, wall ->
                                    if (builderState.isLoading) {
                                        builderVm.showMessage("Aguarde o carregamento dos projetos antes de criar um ambiente.")
                                    } else if (builderState.loadFailed) {
                                        navController.navigate(RoomManagerRoute) { launchSingleTop = true }
                                    } else {
                                        builderVm.createProject(name, w, d, floor, wall)
                                        navController.navigate(StudioRoute) { launchSingleTop = true }
                                    }
                                },
                                onOpenStudioManager = {
                                    navController.navigate(RoomManagerRoute) { launchSingleTop = true }
                                },
                                onSyncRoomToCloud = { room, linkedProjId ->
                                    val t = TakeoffCalculator.calculate(room, builderState.catalogMap)
                                    workspaceVm.syncRoomToCloud(room, t, linkedProjId)
                                },
                            )
                        }

                        composable<WorksRoute> {
                            KhWorksScreen(
                                works = works,
                                portalProjects = projects,
                                contractorSettings = contractorSettings,
                                onSaveWork = workspaceVm::saveWork,
                                onDeleteWork = workspaceVm::deleteWork,
                                onShowMessage = workspaceVm::showToast,
                            )
                        }

                        composable<ToolsRoute> {
                            KhToolsScreen(
                                contractorSettings = contractorSettings,
                                contracts = contracts,
                                proposals = proposals,
                                installments = installments,
                                agendaEvents = agendaEvents,
                                visitReports = visitReports,
                                deliveryItems = deliveryItems,
                                onSaveContract = workspaceVm::saveContract,
                                onSaveProposal = workspaceVm::saveProposal,
                                onDeleteProposal = workspaceVm::deleteProposal,
                                onSaveInstallment = workspaceVm::saveInstallment,
                                onDeleteInstallment = workspaceVm::deleteInstallment,
                                onSaveAgendaEvent = workspaceVm::saveAgendaEvent,
                                onDeleteAgendaEvent = workspaceVm::deleteAgendaEvent,
                                onSaveVisitReport = workspaceVm::saveVisitReport,
                                onDeleteVisitReport = workspaceVm::deleteVisitReport,
                                onSaveDeliveryItem = workspaceVm::saveDeliveryItem,
                                onDeleteDeliveryItem = workspaceVm::deleteDeliveryItem,
                                onSeedDeliveryChecklist = workspaceVm::seedDefaultDeliveryChecklist,
                                onOpenStudio3D = { navController.navigate(StudioRoute) { launchSingleTop = true } },
                                onOpenTakeoff3D = { navController.navigate(TakeoffRoute) { launchSingleTop = true } },
                                onOpenBim = { navController.navigate(BimRoute) { launchSingleTop = true } },
                                onOpenSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                                onShowMessage = workspaceVm::showToast,
                            )
                        }

                        composable<SettingsRoute> {
                            com.example.ui.kh.KhSettingsScreen(
                                userName = userName,
                                userEmail = userEmail,
                                isOnline = isOnline,
                                isAdminVerified = isAdminVerified,
                                appPrefs = appPrefs,
                                contractorSettings = contractorSettings,
                                onSaveContractorSettings = workspaceVm::saveContractorSettings,
                                onApplyBuilderPrefs = { snap, lighting ->
                                    builderVm.setSnapToGrid(snap)
                                    builderVm.setLightingPreset(lighting)
                                },
                                onCheckUpdate = onCheckUpdate,
                                onShowMessage = workspaceVm::showToast,
                                onSignOut = {
                                    signOutFromKh(credentialManager = credentialManager, scope = scope)
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<BimRoute> {
                            KhBimScreen(
                                rooms = builderState.projects,
                                activeRoom = builderState.activeProject,
                                catalogMap = builderState.catalogMap,
                                contractorSettings = contractorSettings,
                                onSelectRoom = builderVm::selectProject,
                                onOpenStudio = { navController.navigate(StudioRoute) { launchSingleTop = true } },
                                onBack = { navController.popBackStack() },
                                onShowMessage = workspaceVm::showToast,
                            )
                        }

                        // Integrated KHBuilder 3D Routes
                        composable<RoomManagerRoute> {
                            ProjectsScreen(
                                state = builderState,
                                onOpenProject = { projectId ->
                                    builderVm.selectProject(projectId)
                                    navController.navigate(StudioRoute) { launchSingleTop = true }
                                },
                                onCreateProject = { name, w, d, floor, wall ->
                                    if (!builderState.loadFailed && !builderState.isLoading) {
                                        builderVm.createProject(name, w, d, floor, wall)
                                    }
                                    navController.navigate(StudioRoute) { launchSingleTop = true }
                                },
                                onDuplicateProject = builderVm::duplicateProject,
                                onDeleteProject = builderVm::deleteProject,
                                onImportProject = { imported ->
                                    builderVm.importProject(imported)
                                    navController.navigate(StudioRoute) { launchSingleTop = true }
                                },
                                onShowMessage = builderVm::showMessage,
                            )
                        }

                        composable<CatalogRoute> {
                            CatalogScreen(
                                state = builderState,
                                favoritesOnly = false,
                                loadIcon = builderVm::loadIconBitmap,
                                onSearchChange = builderVm::setSearchQuery,
                                onCategorySelect = builderVm::selectCategory,
                                onLicenseFilterChange = builderVm::setLicenseFilter,
                                onInspectModel = { item ->
                                    navController.navigate(InspectorRoute(item.id))
                                },
                                onToggleFavorite = builderVm::toggleFavorite,
                                onToggleFavoritesOnly = builderVm::toggleFavoritesOnlyInCatalog,
                                onQuickAdd = { modelId ->
                                    builderVm.addModelToActiveRoom(modelId)
                                },
                                onOpenBuilder = { navController.navigate(StudioRoute) { launchSingleTop = true } },
                            )
                        }

                        composable<StudioRoute> {
                            StudioBuilderScreen(
                                state = builderState,
                                loadIcon = builderVm::loadIconBitmap,
                                onEnsureRoomLoaded = builderVm::ensureRoomModelsLoaded,
                                onSelectFurniture = builderVm::selectPlacedInstance,
                                onSelectWall = { id -> builderVm.selectElement(wallId = id) },
                                onSelectOpening = { id -> builderVm.selectElement(openingId = id) },
                                onSelectLabel = { id -> builderVm.selectElement(labelId = id) },
                                onSelectDimension = { id -> builderVm.selectElement(dimensionId = id) },
                                onMoveItem = { id, x, z -> builderVm.movePlacedItem(id, x, z) },
                                onMoveEnd = builderVm::commitRoomChanges,
                                onRotateDelta = builderVm::rotateSelectedItem,
                                onScaleChange = builderVm::setSelectedItemScale,
                                onElevationChange = builderVm::setSelectedItemElevation,
                                onDuplicateSelected = builderVm::duplicateSelectedItem,
                                onRemoveSelected = builderVm::removeSelectedItem,
                                onAddModel = builderVm::addModelToActiveRoom,
                                onAddWall = builderVm::addWall,
                                onAddRoomBox = builderVm::addRoomBox,
                                onDrawPlan = builderVm::drawPlan,
                                onCreateHouse = builderVm::createHouse,
                                onCreateFromTemplate = { name, tpl -> builderVm.createProjectFromTemplate(name, tpl) },
                                onUpdateWall = { wallId, thick, height, persist ->
                                    builderVm.updateWallDimensions(wallId, thick, height, persist = persist, recordHistory = persist)
                                },
                                onRemoveWall = builderVm::removeWall,
                                onAddOpening = builderVm::addOpeningOnWall,
                                onUpdateOpening = { opId, type, t, elev, persist ->
                                    builderVm.updateOpening(opId, type, t, elev, persist = persist, recordHistory = persist)
                                },
                                onRemoveOpening = builderVm::removeOpening,
                                onUndo = builderVm::undo,
                                onRedo = builderVm::redo,
                                onMoveHistory = builderVm::moveHistory,
                                onAddDimension = builderVm::addDimensionLine,
                                onRemoveDimension = builderVm::removeDimensionLine,
                                onEditDimension = builderVm::editDimension,
                                onAddLabel = builderVm::addPlanLabel,
                                onRemoveLabel = builderVm::removePlanLabel,
                                onPlanToolChange = builderVm::setPlanTool,
                                onSelectLevel = builderVm::selectLevel,
                                onAddLevel = builderVm::addLevel,
                                onDeleteActiveLevel = builderVm::deleteActiveLevel,
                                onToggleShowAllLevels = builderVm::toggleShowAllLevels,
                                onToggleSnap = builderVm::toggleSnapToGrid,
                                onCycleLighting = {
                                    val list = LightingPreset.entries
                                    val nextIdx = (list.indexOf(builderState.lightingPreset) + 1) % list.size
                                    builderVm.setLightingPreset(list[nextIdx])
                                },
                                onUpdateRoomSettings = builderVm::updateActiveRoomSettings,
                                onInspectModel = { item ->
                                    navController.navigate(InspectorRoute(item.id))
                                },
                                onShowMessage = builderVm::showMessage,
                                onCreateStarterRoom = {
                                    builderVm.createProject(
                                        "Sala de Estar",
                                        4.8f,
                                        4.5f,
                                        FloorStyle.OAK,
                                        WallStyle.ALABASTER,
                                    )
                                },
                            )
                        }

                        composable<TakeoffRoute> {
                            TakeoffScreen(
                                state = builderState,
                                onUpdateClientName = builderVm::updateClientName,
                                onUpdateNotes = builderVm::updateNotes,
                                onUpdateBudget = builderVm::updateBudget,
                                onUpdateCustomItemPrice = builderVm::updateCustomItemPrice,
                                onAddChecklistItem = builderVm::addChecklistItem,
                                onToggleChecklistItem = builderVm::toggleChecklistItem,
                                onRemoveChecklistItem = builderVm::removeChecklistItem,
                                onOpenStudio = { navController.navigate(StudioRoute) { launchSingleTop = true } },
                                onCreateStarterRoom = {
                                    builderVm.createProject(
                                        "Sala de Estar",
                                        4.8f,
                                        4.5f,
                                        FloorStyle.OAK,
                                        WallStyle.ALABASTER,
                                    )
                                },
                                onShowMessage = builderVm::showMessage,
                            )
                        }

                        composable<InspectorRoute> { entry ->
                            val args = entry.toRoute<InspectorRoute>()
                            val item = builderState.catalogMap[args.modelId]
                            if (item != null) {
                                ModelInspectorScreen(
                                    item = item,
                                    loadedModel = builderState.loadedModels[item.id],
                                    isLoadingMesh = builderState.loadingModelIds.contains(item.id),
                                    isFavorite = builderState.favorites.contains(item.id),
                                    lightingPreset = builderState.lightingPreset,
                                    onEnsureLoaded = { builderVm.ensureModelLoaded(item.id) },
                                    onLightingChange = builderVm::setLightingPreset,
                                    onToggleFavorite = { builderVm.toggleFavorite(item.id) },
                                    onAddToRoom = {
                                        builderVm.addModelToActiveRoom(item.id)
                                        navController.popBackStack()
                                        navController.navigate(StudioRoute) { launchSingleTop = true }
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
}
