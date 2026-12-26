package com.example.ui.kh

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddHomeWork
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.kh.KhAccessRequest
import com.example.data.kh.KhAgendaEvent
import com.example.data.kh.KhInstallment
import com.example.data.kh.KhLabels
import com.example.data.kh.KhProject
import com.example.data.kh.KhServiceRequest
import com.example.data.kh.KhWork
import com.example.export.DocumentExportEngine
import com.example.ui.theme.KhBorder
import com.example.ui.theme.KhDanger
import com.example.ui.theme.KhInfo
import com.example.ui.theme.KhObsidianBg
import com.example.ui.theme.KhSage
import com.example.ui.theme.KhSilverAccent
import com.example.ui.theme.KhSurface
import com.example.ui.theme.KhSurfaceElevated
import com.example.ui.theme.KhTextMuted
import com.example.ui.theme.KhTextPrimary
import com.example.ui.theme.KhTextSecondary
import com.example.ui.theme.KhWarning

@Composable
fun KhHomeScreen(
    userName: String,
    userEmail: String,
    isAdminVerified: Boolean?,
    portalError: String?,
    accessRequests: List<KhAccessRequest>,
    serviceRequests: List<KhServiceRequest>,
    projects: List<KhProject>,
    works: List<KhWork>,
    installments: List<KhInstallment>,
    agendaEvents: List<KhAgendaEvent>,
    room3dCount: Int,
    onOpenClients: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenWorks: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenStudio3D: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onSignOut: () -> Unit,
) {
    var showProfileMenu by remember { mutableStateOf(false) }

    val pendingAccess = accessRequests.count { it.status == "pendente" }
    val pendingServices = serviceRequests.count { it.status == "recebida" || it.status == "em_analise" }
    val activeProjects = projects.count { it.status != "concluido" }
    val openReceivables = installments.filter { it.status != "paga" }.sumOf { it.amount }
    val pendingAgenda = agendaEvents.filter { !it.done }.take(4)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(KhObsidianBg),
    ) {
        val isTablet = maxWidth >= 700.dp

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(KhObsidianBg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Architectural Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.kh_hero_banner_1798164275639),
                    contentDescription = "Capa arquitetônica KH Engenharia",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to KhObsidianBg.copy(alpha = 0.55f),
                                0.65f to KhObsidianBg.copy(alpha = 0.82f),
                                1.0f to KhObsidianBg,
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_kh_admin_logo),
                                contentDescription = "Ícone KH Engenharia",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Text(
                                text = "KH ENGENHARIA",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    letterSpacing = 2.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = KhSilverAccent,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("home_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Configurações",
                                    tint = KhSilverAccent,
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showProfileMenu = true },
                                    modifier = Modifier.testTag("home_profile_button"),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = KhSurfaceElevated,
                                        border = BorderStroke(1.dp, KhSage.copy(alpha = 0.5f)),
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = (userName.firstOrNull() ?: 'K').uppercaseChar().toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = KhSage,
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = showProfileMenu,
                                    onDismissRequest = { showProfileMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(userName.ifBlank { "Kaio Henrique" }, fontWeight = FontWeight.SemiBold)
                                                Text(userEmail, style = MaterialTheme.typography.bodySmall, color = KhTextMuted)
                                            }
                                        },
                                        onClick = { showProfileMenu = false },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Configurações") },
                                        leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                        onClick = {
                                            showProfileMenu = false
                                            onOpenSettings()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Buscar atualização") },
                                        leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
                                        onClick = {
                                            showProfileMenu = false
                                            onCheckUpdate()
                                        },
                                    )
                                DropdownMenuItem(
                                    text = { Text("Sair da conta") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                                    onClick = {
                                        showProfileMenu = false
                                        onSignOut()
                                    },
                                )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        KhEyebrow("Painel Executivo · CREA-PR PR-232385/D")
                        KhMetallicWordmark(
                            text = "Olá, ${userName.substringBefore(' ').ifBlank { "Kaio" }}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = when (isAdminVerified) {
                                true -> "Portal online sincronizado com kh-engenharia.vercel.app"
                                false -> "Modo workspace ativo · conta sem permissão admin no portal web"
                                null -> "Verificando conexão com o portal KH Engenharia..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = KhTextSecondary,
                        )
                    }
                }
            }
        }

        if (!portalError.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = KhSurfaceElevated,
                    border = BorderStroke(1.dp, KhWarning.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Text(
                        text = "Portal web: $portalError",
                        style = MaterialTheme.typography.bodySmall,
                        color = KhWarning,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        // Quick actions strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "AÇÕES RÁPIDAS",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = KhTextMuted,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        QuickActionPill("Estúdio 3D", Icons.Filled.ViewInAr, "quick_studio_3d", onOpenStudio3D)
                    }
                    item {
                        QuickActionPill("Obras", Icons.Filled.Construction, "quick_works", onOpenWorks)
                    }
                    item {
                        QuickActionPill("Contratos", Icons.Filled.Description, "quick_contracts", onOpenTools)
                    }
                    item {
                        QuickActionPill("Solicitações", Icons.Filled.PendingActions, "quick_clients", onOpenClients)
                    }
                    item {
                        QuickActionPill("Projetos", Icons.Filled.AddHomeWork, "quick_projects", onOpenProjects)
                    }
                }
            }
        }

        // KPI Grid (4 columns on tablet, 2×2 on phone)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KhSectionHeader(eyebrow = "Resumo operacional", title = "Indicadores do dia")
                if (isTablet) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KhMetricCard("Pendências", "${pendingAccess + pendingServices}", "$pendingAccess acesso · $pendingServices serv.", Icons.Filled.PendingActions, if (pendingAccess + pendingServices > 0) KhWarning else KhSage, Modifier.weight(1f), onOpenClients)
                        KhMetricCard("Projetos ativos", "$activeProjects", "$room3dCount ambientes 3D", Icons.Filled.ViewInAr, KhInfo, Modifier.weight(1f), onOpenProjects)
                        KhMetricCard("Obras em campo", "${works.size}", "Cronograma & diário", Icons.Filled.Construction, KhSage, Modifier.weight(1f), onOpenWorks)
                        KhMetricCard("A receber", DocumentExportEngine.formatBrl(openReceivables), "${installments.count { it.status != "paga" }} em aberto", Icons.Filled.Payments, if (openReceivables > 0.0) KhWarning else KhSage, Modifier.weight(1f), onOpenTools)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KhMetricCard(
                            label = "Pendências",
                            value = "${pendingAccess + pendingServices}",
                            subtitle = "$pendingAccess acesso · $pendingServices serv.",
                            icon = Icons.Filled.PendingActions,
                            accent = if (pendingAccess + pendingServices > 0) KhWarning else KhSage,
                            onClick = onOpenClients,
                            modifier = Modifier.weight(1f),
                        )
                        KhMetricCard(
                            label = "Projetos ativos",
                            value = "$activeProjects",
                            subtitle = "$room3dCount ambientes 3D",
                            icon = Icons.Filled.ViewInAr,
                            accent = KhInfo,
                            onClick = onOpenProjects,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KhMetricCard(
                            label = "Obras em campo",
                            value = "${works.size}",
                            subtitle = "Cronograma & diário",
                            icon = Icons.Filled.Construction,
                            accent = KhSage,
                            onClick = onOpenWorks,
                            modifier = Modifier.weight(1f),
                        )
                        KhMetricCard(
                            label = "A receber",
                            value = DocumentExportEngine.formatBrl(openReceivables),
                            subtitle = "${installments.count { it.status != "paga" }} em aberto",
                            icon = Icons.Filled.Payments,
                            accent = if (openReceivables > 0.0) KhWarning else KhSage,
                            onClick = onOpenTools,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Requests & Agenda (side-by-side 2-column on tablet, stacked on phone)
        if (isTablet) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        KhSectionHeader(eyebrow = "Portal de Clientes", title = "Solicitações recentes")
                        val recent = serviceRequests.take(4)
                        if (recent.isEmpty()) {
                            KhEmptyState(Icons.Filled.FactCheck, "Tudo em dia", "Novos pedidos enviados pelo site aparecerão aqui em tempo real.")
                        } else {
                            recent.forEach { req ->
                                Surface(onClick = onOpenClients, shape = RoundedCornerShape(14.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(req.clientName.ifBlank { req.clientEmail }, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${KhLabels.serviceType(req.serviceType)} · ${req.city.ifBlank { "PR" }}", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        KhStatusPill(KhLabels.requestStatus(req.status), statusToneFor(req.status))
                                    }
                                }
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        KhSectionHeader(eyebrow = "Compromissos", title = "Próximas visitas & prazos")
                        if (pendingAgenda.isEmpty()) {
                            KhEmptyState(Icons.Filled.CalendarMonth, "Agenda livre", "Cadastre vistorias, entregas e reuniões em Ferramentas → Agenda.")
                        } else {
                            pendingAgenda.forEach { ev ->
                                Surface(onClick = onOpenTools, shape = RoundedCornerShape(14.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Icon(Icons.Filled.CheckCircle, null, tint = if (ev.kind == "prazo") KhDanger else KhSage, modifier = Modifier.size(20.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ev.title, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${ev.date}${if (ev.time.isNotBlank()) " · ${ev.time}" else ""}${if (ev.clientName.isNotBlank()) " · ${ev.clientName}" else ""}", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        KhStatusPill(ev.kind.replaceFirstChar { it.uppercase() }, tone = KhBadgeTone.SAGE)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KhSectionHeader(eyebrow = "Portal de Clientes", title = "Solicitações recentes")
                    val recent = serviceRequests.take(3)
                    if (recent.isEmpty()) {
                        KhEmptyState(
                            icon = Icons.Filled.FactCheck,
                            title = "Tudo em dia",
                            subtitle = "Novos pedidos enviados pelo site aparecerão aqui em tempo real.",
                        )
                    } else {
                        recent.forEach { req ->
                            Surface(
                                onClick = onOpenClients,
                                shape = RoundedCornerShape(14.dp),
                                color = KhSurface,
                                border = BorderStroke(1.dp, KhBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = req.clientName.ifBlank { req.clientEmail },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = KhTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${KhLabels.serviceType(req.serviceType)} · ${req.city.ifBlank { "PR" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KhTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    KhStatusPill(KhLabels.requestStatus(req.status), statusToneFor(req.status))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KhSectionHeader(eyebrow = "Compromissos", title = "Próximas visitas & prazos")
                    if (pendingAgenda.isEmpty()) {
                        KhEmptyState(
                            icon = Icons.Filled.CalendarMonth,
                            title = "Agenda livre",
                            subtitle = "Cadastre vistorias, entregas e reuniões em Ferramentas → Agenda.",
                        )
                    } else {
                        pendingAgenda.forEach { ev ->
                            Surface(
                                onClick = onOpenTools,
                                shape = RoundedCornerShape(14.dp),
                                color = KhSurface,
                                border = BorderStroke(1.dp, KhBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = if (ev.kind == "prazo") KhDanger else KhSage,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ev.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = KhTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${ev.date}${if (ev.time.isNotBlank()) " · ${ev.time}" else ""}${if (ev.clientName.isNotBlank()) " · ${ev.clientName}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KhTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    KhStatusPill(ev.kind.replaceFirstChar { it.uppercase() }, tone = KhBadgeTone.SAGE)
                                }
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
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = KhSurfaceElevated,
        border = BorderStroke(1.dp, KhBorder),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = KhSage,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = KhTextPrimary,
                maxLines = 1,
            )
        }
    }
}
