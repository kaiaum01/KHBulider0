package com.example.ui.kh

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.kh.KhAccessRequest
import com.example.data.kh.KhClientAccount
import com.example.data.kh.KhLabels
import com.example.data.kh.KhProject
import com.example.data.kh.KhProposal
import com.example.data.kh.KhServiceContract
import com.example.data.kh.KhServiceRequest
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhClientsScreen(
    clients: List<KhClientAccount>,
    accessRequests: List<KhAccessRequest>,
    serviceRequests: List<KhServiceRequest>,
    projects: List<KhProject>,
    contracts: List<KhServiceContract>,
    proposals: List<KhProposal>,
    onApproveAccess: (KhAccessRequest) -> Unit,
    onDeclineAccess: (String) -> Unit,
    onConvertRequest: (KhServiceRequest) -> Unit,
    onArchiveRequest: (String) -> Unit,
    onOpenProjects: () -> Unit,
) {
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var dossierClient by remember { mutableStateOf<KhClientAccount?>(null) }

    val pendingAccessCount = accessRequests.count { it.status == "pendente" }
    val pendingServiceCount = serviceRequests.count { it.status == "recebida" || it.status == "em_analise" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhObsidianBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KhSectionHeader(
                eyebrow = "Portal KH Engenharia",
                title = "Clientes & Solicitações",
            )
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Buscar por nome, e-mail ou cidade") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Buscar") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clients_search_input"),
            )
        }

        PrimaryTabRow(
            selectedTabIndex = tabIndex,
            containerColor = KhObsidianBg,
            contentColor = KhSage,
        ) {
            Tab(
                selected = tabIndex == 0,
                onClick = { tabIndex = 0 },
                text = { Text("Clientes (${clients.size})", maxLines = 1) },
            )
            Tab(
                selected = tabIndex == 1,
                onClick = { tabIndex = 1 },
                text = { Text("Acesso ($pendingAccessCount)", maxLines = 1) },
            )
            Tab(
                selected = tabIndex == 2,
                onClick = { tabIndex = 2 },
                text = { Text("Pedidos ($pendingServiceCount)", maxLines = 1) },
            )
        }

        val q = search.trim().lowercase()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (tabIndex) {
                0 -> {
                    val filtered = clients.filter {
                        q.isBlank() || it.displayName.lowercase().contains(q) ||
                            it.email.lowercase().contains(q) || it.city.lowercase().contains(q)
                    }
                    if (filtered.isEmpty()) {
                        item {
                            KhEmptyState(
                                icon = Icons.Filled.Group,
                                title = "Nenhum cliente encontrado",
                                subtitle = "Aprovações feitas no site ou na aba Acesso aparecem aqui.",
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { client ->
                            val cProjects = projects.count { it.clientEmail.equals(client.email, ignoreCase = true) }
                            val cContracts = contracts.count { it.clientEmail.equals(client.email, ignoreCase = true) }
                            Surface(
                                onClick = { dossierClient = client },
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
                                            text = client.displayName.ifBlank { client.email },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = KhTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${client.email}${if (client.city.isNotBlank()) " · ${client.city}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KhTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$cProjects projeto(s) · $cContracts contrato(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = KhSage,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Filled.FolderShared,
                                        contentDescription = "Abrir dossiê",
                                        tint = KhSage,
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val filtered = accessRequests.filter {
                        q.isBlank() || it.displayName.lowercase().contains(q) ||
                            it.email.lowercase().contains(q)
                    }
                    if (filtered.isEmpty()) {
                        item {
                            KhEmptyState(
                                icon = Icons.Filled.MarkEmailRead,
                                title = "Sem solicitações de acesso",
                                subtitle = "Pedidos enviados pelo site aparecerão aqui para aprovação.",
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { req ->
                            Surface(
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
                                            text = req.displayName.ifBlank { req.email },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = KhTextPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        KhStatusPill(KhLabels.accessStatus(req.status), statusToneFor(req.status))
                                    }
                                    Text(
                                        text = "${req.email} · ${KhLabels.serviceType(req.serviceInterest)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KhTextSecondary,
                                    )
                                    if (req.message.isNotBlank()) {
                                        Text(
                                            text = req.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KhTextMuted,
                                        )
                                    }
                                    if (req.status == "pendente") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Button(
                                                onClick = { onApproveAccess(req) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = KhSilverAccent,
                                                    contentColor = KhSilverInk,
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp),
                                            ) {
                                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Aprovar")
                                            }
                                            OutlinedButton(
                                                onClick = { onDeclineAccess(req.id) },
                                                border = BorderStroke(1.dp, KhDanger.copy(alpha = 0.5f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp),
                                            ) {
                                                Icon(Icons.Filled.Close, contentDescription = null, tint = KhDanger, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Recusar", color = KhDanger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val filtered = serviceRequests.filter {
                        q.isBlank() || it.clientName.lowercase().contains(q) ||
                            it.description.lowercase().contains(q) || it.city.lowercase().contains(q)
                    }
                    if (filtered.isEmpty()) {
                        item {
                            KhEmptyState(
                                icon = Icons.Filled.MarkEmailRead,
                                title = "Sem pedidos de serviço",
                                subtitle = "Solicitações enviadas pelos clientes no site aparecem aqui.",
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { req ->
                            Surface(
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
                                            text = req.clientName.ifBlank { req.clientEmail },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = KhTextPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        KhStatusPill(KhLabels.requestStatus(req.status), statusToneFor(req.status))
                                    }
                                    Text(
                                        text = "${KhLabels.serviceType(req.serviceType)} · ${req.propertyAddress.ifBlank { req.city }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KhSage,
                                    )
                                    if (req.description.isNotBlank()) {
                                        Text(
                                            text = req.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KhTextSecondary,
                                        )
                                    }
                                    if (req.status == "recebida" || req.status == "em_analise") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Button(
                                                onClick = { onConvertRequest(req) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = KhSilverAccent,
                                                    contentColor = KhSilverInk,
                                                ),
                                                modifier = Modifier
                                                    .weight(1.4f)
                                                    .height(48.dp),
                                            ) {
                                                Text("Virar projeto", maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = { onArchiveRequest(req.id) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp),
                                            ) {
                                                Text("Arquivar", maxLines = 1)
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
    }

    // Dossiê do Cliente Modal
    dossierClient?.let { c ->
        val cProjects = projects.filter { it.clientEmail.equals(c.email, ignoreCase = true) }
        val cContracts = contracts.filter { it.clientEmail.equals(c.email, ignoreCase = true) }
        val cProposals = proposals.filter { it.clientName.equals(c.displayName, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { dossierClient = null },
            containerColor = KhSurfaceElevated,
            title = {
                Column {
                    KhEyebrow("Dossiê do cliente")
                    Spacer(Modifier.height(4.dp))
                    Text(c.displayName.ifBlank { c.email }, color = KhTextPrimary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("E-mail: ${c.email}", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                    if (c.phone.isNotBlank()) {
                        Text("Telefone: ${c.phone}", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                    }
                    if (c.city.isNotBlank()) {
                        Text("Cidade: ${c.city}", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                    }
                    if (c.notes.isNotBlank()) {
                        Text("Notas: ${c.notes}", style = MaterialTheme.typography.bodySmall, color = KhTextMuted)
                    }
                    Surface(
                        color = KhSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, KhBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Histórico integrado", style = MaterialTheme.typography.labelLarge, color = KhSage)
                            Text("• ${cProjects.size} projeto(s) no portal", style = MaterialTheme.typography.bodySmall, color = KhTextPrimary)
                            Text("• ${cContracts.size} contrato(s) (${DocumentExportEngine.formatBrl(cContracts.sumOf { it.totalValue })})", style = MaterialTheme.typography.bodySmall, color = KhTextPrimary)
                            Text("• ${cProposals.size} proposta(s) comercial(is)", style = MaterialTheme.typography.bodySmall, color = KhTextPrimary)
                        }
                    }
                    if (c.phone.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val digits = c.phone.filter { it.isDigit() }
                                    val waUri = Uri.parse("https://wa.me/55$digits")
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, waUri)) }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text("WhatsApp", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val telUri = Uri.parse("tel:${c.phone}")
                                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, telUri)) }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ligar")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        dossierClient = null
                        onOpenProjects()
                    },
                ) { Text("Ver projetos", color = KhSage) }
            },
            dismissButton = {
                TextButton(onClick = { dossierClient = null }) { Text("Fechar") }
            },
        )
    }
}
