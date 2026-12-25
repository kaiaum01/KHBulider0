package com.example.ui.kh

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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.kh.KhLabels
import com.example.data.kh.KhMilestone
import com.example.data.kh.KhProject
import com.example.data.kh.KhProjectDocument
import com.example.data.kh.KhProjectMessage
import com.example.data.model.FloorStyle
import com.example.data.model.RoomProject
import com.example.data.model.WallStyle
import com.example.ui.theme.KhBorder
import com.example.ui.theme.KhObsidianBg
import com.example.ui.theme.KhSage
import com.example.ui.theme.KhSilverAccent
import com.example.ui.theme.KhSilverInk
import com.example.ui.theme.KhSurface
import com.example.ui.theme.KhSurfaceElevated
import com.example.ui.theme.KhTextMuted
import com.example.ui.theme.KhTextPrimary
import com.example.ui.theme.KhTextSecondary
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhProjectsScreen(
    projects: List<KhProject>,
    localRooms: List<RoomProject>,
    selectedMilestones: List<KhMilestone>,
    selectedDocuments: List<KhProjectDocument>,
    selectedMessages: List<KhProjectMessage>,
    onWatchProject: (String?) -> Unit,
    onCreatePortalProject: (title: String, serviceType: String, clientName: String, clientEmail: String, phone: String, address: String, city: String, areaSqm: Double, summary: String) -> Unit,
    onUpdateProjectStatus: (projectId: String, status: String, progress: Long, nextStep: String) -> Unit,
    onAddMilestone: (KhProject, String, String) -> Unit,
    onToggleMilestone: (String, KhMilestone) -> Unit,
    onSendMessage: (KhProject, String) -> Unit,
    onOpenRoomInStudio: (String) -> Unit,
    onCreate3DRoom: (name: String, widthM: Float, depthM: Float, floor: FloorStyle, wall: WallStyle) -> Unit,
    onOpenStudioManager: () -> Unit,
    onSyncRoomToCloud: (RoomProject, String) -> Unit,
) {
    var activeProject by remember { mutableStateOf<KhProject?>(null) }
    var showNewProjectDialog by remember { mutableStateOf(false) }

    LaunchedEffect(activeProject?.id) {
        onWatchProject(activeProject?.id)
    }

    // Keep activeProject updated from real-time snapshot
    val liveActive = activeProject?.let { sel -> projects.firstOrNull { it.id == sel.id } ?: sel }

    if (liveActive != null) {
        KhProjectDetailView(
            project = liveActive,
            localRooms = localRooms,
            milestones = selectedMilestones,
            documents = selectedDocuments,
            messages = selectedMessages,
            onBack = { activeProject = null },
            onUpdateStatus = { st, prog, next -> onUpdateProjectStatus(liveActive.id, st, prog, next) },
            onAddMilestone = { title, due -> onAddMilestone(liveActive, title, due) },
            onToggleMilestone = { m -> onToggleMilestone(liveActive.id, m) },
            onSendMessage = { txt -> onSendMessage(liveActive, txt) },
            onCreate3DForProject = {
                val roomName = "${liveActive.code.ifBlank { "KH" }} · ${liveActive.title.take(26)}"
                onCreate3DRoom(roomName, 6.0f, 5.0f, FloorStyle.OAK, WallStyle.ALABASTER)
            },
            onOpenRoomInStudio = onOpenRoomInStudio,
            onSyncRoomToCloud = { room -> onSyncRoomToCloud(room, liveActive.id) },
        )
        return
    }

    Scaffold(
        containerColor = KhObsidianBg,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewProjectDialog = true },
                containerColor = KhSilverAccent,
                contentColor = KhSilverInk,
                modifier = Modifier.testTag("projects_new_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Novo projeto")
            }
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                KhSectionHeader(
                    eyebrow = "Portal + KHBuilder 3D",
                    title = "Projetos & Estúdio 3D",
                    trailing = {
                        OutlinedButton(
                            onClick = onOpenStudioManager,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_khbuilder_hub_button"),
                        ) {
                            Icon(Icons.Filled.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("3D")
                        }
                    },
                )
            }

            // Local KHBuilder 3D Rooms Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "AMBIENTES 3D (KHBUILDER)",
                        style = MaterialTheme.typography.labelSmall,
                        color = KhTextMuted,
                    )
                    if (localRooms.isEmpty()) {
                        OutlinedButton(
                            onClick = {
                                onCreate3DRoom("Sala de Estar", 5.0f, 4.5f, FloorStyle.OAK, WallStyle.ALABASTER)
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Filled.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Criar primeiro ambiente 3D")
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(localRooms, key = { it.id }) { room ->
                                Surface(
                                    onClick = { onOpenRoomInStudio(room.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = KhSurfaceElevated,
                                    border = BorderStroke(1.dp, KhSage.copy(alpha = 0.35f)),
                                    modifier = Modifier.width(190.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Filled.ViewInAr, contentDescription = null, tint = KhSage, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = room.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = KhTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = "${room.widthM}×${room.depthM} m · ${room.resolvedLevels().sumOf { it.items.size }} itens",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KhTextSecondary,
                                        )
                                        Text(
                                            text = "Abrir no Estúdio 3D →",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = KhSage,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Portal Projects List
            item {
                Text(
                    text = "PROJETOS DO PORTAL (${projects.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = KhTextMuted,
                )
            }

            if (projects.isEmpty()) {
                item {
                    KhEmptyState(
                        icon = Icons.Filled.Architecture,
                        title = "Nenhum projeto sincronizado",
                        subtitle = "Crie um projeto pelo botão + ou converta uma solicitação de serviço na aba Clientes.",
                    )
                }
            } else {
                items(projects, key = { it.id }) { proj ->
                    Surface(
                        onClick = { activeProject = proj },
                        shape = RoundedCornerShape(14.dp),
                        color = KhSurface,
                        border = BorderStroke(1.dp, KhBorder),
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
                                Text(
                                    text = proj.code.ifBlank { "KH" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KhSage,
                                )
                                KhStatusPill(KhLabels.projectStatus(proj.status), statusToneFor(proj.status))
                            }
                            Text(
                                text = proj.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = KhTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${proj.clientName.ifBlank { proj.clientEmail }} · ${KhLabels.serviceType(proj.serviceType)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = KhTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LinearProgressIndicator(
                                    progress = { (proj.progress.coerceIn(0L, 100L)) / 100f },
                                    color = KhSage,
                                    trackColor = KhSurfaceElevated,
                                    modifier = Modifier.weight(1f).height(6.dp),
                                )
                                Text(
                                    text = "${proj.progress}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KhTextPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewPortalProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onSave = { title, svc, cName, cEmail, phone, addr, city, area, summary ->
                onCreatePortalProject(title, svc, cName, cEmail, phone, addr, city, area, summary)
                showNewProjectDialog = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhProjectDetailView(
    project: KhProject,
    localRooms: List<RoomProject>,
    milestones: List<KhMilestone>,
    documents: List<KhProjectDocument>,
    messages: List<KhProjectMessage>,
    onBack: () -> Unit,
    onUpdateStatus: (String, Long, String) -> Unit,
    onAddMilestone: (String, String) -> Unit,
    onToggleMilestone: (KhMilestone) -> Unit,
    onSendMessage: (String) -> Unit,
    onCreate3DForProject: () -> Unit,
    onOpenRoomInStudio: (String) -> Unit,
    onSyncRoomToCloud: (RoomProject) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var statusDraft by remember(project.status) { mutableStateOf(project.status) }
    var progressDraft by remember(project.progress) { mutableFloatStateOf(project.progress.toFloat()) }
    var nextStepDraft by remember(project.nextStep) { mutableStateOf(project.nextStep) }
    var newMilestoneTitle by remember { mutableStateOf("") }
    var newMilestoneDue by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhObsidianBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                Text("← Voltar aos projetos", color = KhSage)
            }
            Text(
                text = project.title,
                style = MaterialTheme.typography.titleLarge,
                color = KhTextPrimary,
                maxLines = 2,
            )
            Text(
                text = "${project.code} · ${project.clientName.ifBlank { project.clientEmail }} · ${KhLabels.serviceType(project.serviceType)}",
                style = MaterialTheme.typography.bodySmall,
                color = KhTextSecondary,
            )
        }

        PrimaryTabRow(
            selectedTabIndex = tab,
            containerColor = KhObsidianBg,
            contentColor = KhSage,
        ) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Resumo", maxLines = 1) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Etapas", maxLines = 1) })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Docs", maxLines = 1) })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Chat", maxLines = 1) })
            Tab(selected = tab == 4, onClick = { tab = 4 }, text = { Text("3D", maxLines = 1) })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (tab) {
                0 -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = KhSurface,
                            border = BorderStroke(1.dp, KhBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Status do projeto", style = MaterialTheme.typography.labelLarge, color = KhSage)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(KhLabels.allProjectStatuses) { st ->
                                        FilterChip(
                                            selected = statusDraft == st,
                                            onClick = { statusDraft = st },
                                            label = { Text(KhLabels.projectStatus(st)) },
                                        )
                                    }
                                }
                                Text("Progresso: ${progressDraft.roundToLong()}%", style = MaterialTheme.typography.bodySmall, color = KhTextPrimary)
                                Slider(
                                    value = progressDraft,
                                    onValueChange = { progressDraft = it },
                                    valueRange = 0f..100f,
                                )
                                OutlinedTextField(
                                    value = nextStepDraft,
                                    onValueChange = { nextStepDraft = it },
                                    label = { Text("Próximo passo") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = { onUpdateStatus(statusDraft, progressDraft.roundToLong(), nextStepDraft) },
                                    colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Text("Salvar atualização no portal")
                                }
                            }
                        }
                    }
                    if (project.summary.isNotBlank() || project.propertyAddress.isNotBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = KhSurface,
                                border = BorderStroke(1.dp, KhBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (project.propertyAddress.isNotBlank()) {
                                        Text("Imóvel: ${project.propertyAddress}", style = MaterialTheme.typography.bodySmall, color = KhTextPrimary)
                                    }
                                    if (project.areaSqm > 0) {
                                        Text("Área: ${project.areaSqm} m²", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                                    }
                                    if (project.summary.isNotBlank()) {
                                        Text(project.summary, style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = KhSurface,
                            border = BorderStroke(1.dp, KhBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newMilestoneTitle,
                                    onValueChange = { newMilestoneTitle = it },
                                    label = { Text("Nova etapa (ex.: Estudo preliminar)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = newMilestoneDue,
                                    onValueChange = { newMilestoneDue = it },
                                    label = { Text("Previsão (dd/mm/aaaa)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = {
                                        if (newMilestoneTitle.isNotBlank()) {
                                            onAddMilestone(newMilestoneTitle, newMilestoneDue)
                                            newMilestoneTitle = ""
                                            newMilestoneDue = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text("Adicionar etapa") }
                            }
                        }
                    }
                    items(milestones, key = { it.id }) { m ->
                        Surface(
                            onClick = { onToggleMilestone(m) },
                            shape = RoundedCornerShape(12.dp),
                            color = KhSurface,
                            border = BorderStroke(1.dp, KhBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (m.status == "concluido") Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = "Alternar status da etapa",
                                    tint = if (m.status == "concluido") KhSage else KhTextMuted,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.title, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                    if (m.dueDate.isNotBlank()) {
                                        Text("Prazo: ${m.dueDate}", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                                    }
                                }
                                KhStatusPill(KhLabels.milestoneStatus(m.status), statusToneFor(m.status))
                            }
                        }
                    }
                }

                2 -> {
                    if (documents.isEmpty()) {
                        item {
                            KhEmptyState(
                                icon = Icons.Filled.Description,
                                title = "Sem documentos anexados",
                                subtitle = "Documentos enviados pelo portal web aparecem aqui automaticamente.",
                            )
                        }
                    } else {
                        items(documents, key = { it.id }) { doc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = KhSurface,
                                border = BorderStroke(1.dp, KhBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.title, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                        Text(KhLabels.documentCategory(doc.category), style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                                    }
                                    KhStatusPill(doc.status, KhBadgeTone.SAGE)
                                }
                            }
                        }
                    }
                }

                3 -> {
                    items(messages, key = { it.id }) { msg ->
                        val isAdmin = msg.senderRole == "admin"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isAdmin) KhSurfaceElevated else KhSurface,
                            border = BorderStroke(1.dp, if (isAdmin) KhSage.copy(alpha = 0.4f) else KhBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isAdmin) "KH Engenharia" else msg.senderName.ifBlank { "Cliente" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAdmin) KhSage else KhTextMuted,
                                )
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = KhTextPrimary)
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = messageDraft,
                                onValueChange = { messageDraft = it },
                                placeholder = { Text("Responder ao cliente...") },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    if (messageDraft.isNotBlank()) {
                                        onSendMessage(messageDraft)
                                        messageDraft = ""
                                    }
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar", tint = KhSage)
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Button(
                            onClick = onCreate3DForProject,
                            colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Icon(Icons.Filled.ViewInAr, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Novo ambiente 3D no KHBuilder", fontWeight = FontWeight.Bold)
                        }
                    }
                    items(localRooms, key = { it.id }) { room ->
                        Surface(
                            onClick = { onOpenRoomInStudio(room.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = KhSurface,
                            border = BorderStroke(1.dp, KhBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(room.name, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                    Text("${room.widthM}×${room.depthM} m · ${room.areaSqM.toInt()} m²", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                                }
                                IconButton(onClick = { onSyncRoomToCloud(room) }) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = "Sincronizar resumo 3D", tint = KhSage)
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
private fun NewPortalProjectDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, serviceType: String, clientName: String, clientEmail: String, phone: String, address: String, city: String, areaSqm: Double, summary: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var serviceType by remember { mutableStateOf("arquitetonico") }
    var clientName by remember { mutableStateOf("") }
    var clientEmail by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Umuarama - PR") }
    var area by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KhSurfaceElevated,
        title = { Text("Novo Projeto no Portal", color = KhTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título do projeto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(KhLabels.allServiceTypes) { st ->
                        FilterChip(
                            selected = serviceType == st,
                            onClick = { serviceType = st },
                            label = { Text(KhLabels.serviceType(st).take(14)) },
                        )
                    }
                }
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Nome do cliente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = clientEmail, onValueChange = { clientEmail = it }, label = { Text("E-mail do cliente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("WhatsApp / Telefone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Endereço do imóvel") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Cidade") }, singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Área m²") }, singleLine = true, modifier = Modifier.weight(0.8f))
                }
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Resumo do escopo") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title, serviceType, clientName, clientEmail, phone, address, city, area.replace(",", ".").toDoubleOrNull() ?: 0.0, summary)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
            ) { Text("Criar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
