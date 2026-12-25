package com.example.ui.kh

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.kh.KhAgendaEvent
import com.example.data.kh.KhContractorSettings
import com.example.data.kh.KhDeliveryItem
import com.example.data.kh.KhInstallment
import com.example.data.kh.KhLabels
import com.example.data.kh.KhProposal
import com.example.data.kh.KhServiceContract
import com.example.data.kh.KhVisitReport
import com.example.export.DocumentExportEngine
import com.example.ui.theme.KhBorder
import com.example.ui.theme.KhObsidianBg
import com.example.ui.theme.KhSage
import com.example.ui.theme.KhSilverAccent
import com.example.ui.theme.KhSilverInk
import com.example.ui.theme.KhSurface
import com.example.ui.theme.KhSurfaceElevated
import com.example.ui.theme.KhTextPrimary
import com.example.ui.theme.KhTextSecondary

enum class KhToolModule { HUB, CONTRACTS, PROPOSALS, FINANCE, VISIT_REPORT, AGENDA, CALCULATOR }

@Composable
fun KhToolsScreen(
    contractorSettings: KhContractorSettings,
    contracts: List<KhServiceContract>,
    proposals: List<KhProposal>,
    installments: List<KhInstallment>,
    agendaEvents: List<KhAgendaEvent>,
    visitReports: List<KhVisitReport>,
    deliveryItems: List<KhDeliveryItem>,
    onSaveContract: (KhServiceContract) -> Unit,
    onSaveProposal: (KhProposal, Boolean) -> Unit,
    onDeleteProposal: (String) -> Unit,
    onSaveInstallment: (KhInstallment, Boolean) -> Unit,
    onDeleteInstallment: (String) -> Unit,
    onSaveAgendaEvent: (KhAgendaEvent, Boolean) -> Unit,
    onDeleteAgendaEvent: (String) -> Unit,
    onSaveVisitReport: (KhVisitReport, Boolean) -> Unit,
    onDeleteVisitReport: (String) -> Unit,
    onSaveDeliveryItem: (KhDeliveryItem, Boolean) -> Unit,
    onDeleteDeliveryItem: (String) -> Unit,
    onSeedDeliveryChecklist: (String) -> Unit,
    onOpenStudio3D: () -> Unit,
    onOpenTakeoff3D: () -> Unit,
    onOpenBim: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onShowMessage: (String) -> Unit,
) {
    var activeModule by remember { mutableStateOf(KhToolModule.HUB) }

    if (activeModule != KhToolModule.HUB) {
        BackHandler { activeModule = KhToolModule.HUB }
    }

    when (activeModule) {
        KhToolModule.HUB -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KhObsidianBg),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    KhSectionHeader(
                        eyebrow = "Escritório técnico",
                        title = "Ferramentas & Documentos",
                    )
                }
                item {
                    ToolHubRow(
                        title = "Contratos (5 modelos)",
                        subtitle = "${contracts.size} salvos · PDF e DOCX editável",
                        icon = Icons.Filled.Gavel,
                        tag = "tool_contracts",
                        onClick = { activeModule = KhToolModule.CONTRACTS },
                    )
                }
                item {
                    ToolHubRow(
                        title = "Propostas Comerciais",
                        subtitle = "${proposals.size} propostas · cálculo com BDI",
                        icon = Icons.Filled.RequestQuote,
                        tag = "tool_proposals",
                        onClick = { activeModule = KhToolModule.PROPOSALS },
                    )
                }
                item {
                    ToolHubRow(
                        title = "Financeiro & Recibos",
                        subtitle = "${installments.count { it.status != "paga" }} em aberto · recibo PDF/DOCX",
                        icon = Icons.Filled.Payments,
                        tag = "tool_finance",
                        onClick = { activeModule = KhToolModule.FINANCE },
                    )
                }
                item {
                    ToolHubRow(
                        title = "Relatório de Visita Técnica",
                        subtitle = "${visitReports.size} laudos rápidos · Photo Picker",
                        icon = Icons.Filled.FactCheck,
                        tag = "tool_visit",
                        onClick = { activeModule = KhToolModule.VISIT_REPORT },
                    )
                }
                item {
                    ToolHubRow(
                        title = "Agenda de Visitas & Prazos",
                        subtitle = "${agendaEvents.count { !it.done }} pendentes",
                        icon = Icons.Filled.CalendarMonth,
                        tag = "tool_agenda",
                        onClick = { activeModule = KhToolModule.AGENDA },
                    )
                }
                item {
                    ToolHubRow(
                        title = "Calculadoras & Checklist de Entrega",
                        subtitle = "Área, piso, tinta, rodapé, BDI e entrega",
                        icon = Icons.Filled.Calculate,
                        tag = "tool_calculator",
                        onClick = { activeModule = KhToolModule.CALCULATOR },
                    )
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "MÓDULO 3D KHBUILDER",
                        style = MaterialTheme.typography.labelSmall,
                        color = KhSage,
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            onClick = onOpenStudio3D,
                            shape = RoundedCornerShape(14.dp),
                            color = KhSurfaceElevated,
                            border = BorderStroke(1.dp, KhSage.copy(alpha = 0.4f)),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.ViewInAr, contentDescription = null, tint = KhSage)
                                Text("Estúdio 3D", style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                Text("Planta & 123 blocos", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                            }
                        }
                        Surface(
                            onClick = onOpenTakeoff3D,
                            shape = RoundedCornerShape(14.dp),
                            color = KhSurfaceElevated,
                            border = BorderStroke(1.dp, KhSage.copy(alpha = 0.4f)),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = KhSage)
                                Text("Quantitativo 3D", style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                Text("Orçar ambiente", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                            }
                        }
                    }
                }
                item {
                    ToolHubRow(
                        title = "BIM & Arquivos IFC (IFC4)",
                        subtitle = "Exportar/inspecionar .IFC para Revit, ArchiCAD e FreeCAD",
                        icon = Icons.Filled.Description,
                        tag = "tool_bim_ifc",
                        onClick = onOpenBim,
                    )
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "SISTEMA & CONTA",
                        style = MaterialTheme.typography.labelSmall,
                        color = KhSage,
                    )
                }
                item {
                    ToolHubRow(
                        title = "Configurações do App",
                        subtitle = "Atualizações, BDI, BIM/IFC, 3D, dados profissionais e SHA-1",
                        icon = Icons.Filled.Settings,
                        tag = "tool_settings",
                        onClick = onOpenSettings,
                    )
                }
            }
        }

        KhToolModule.CONTRACTS -> ContractsToolView(
            contractorSettings = contractorSettings,
            contracts = contracts,
            onBack = { activeModule = KhToolModule.HUB },
            onSaveContract = onSaveContract,
            onShowMessage = onShowMessage,
        )

        KhToolModule.PROPOSALS -> ProposalsToolView(
            contractorSettings = contractorSettings,
            proposals = proposals,
            onBack = { activeModule = KhToolModule.HUB },
            onSaveProposal = onSaveProposal,
            onDeleteProposal = onDeleteProposal,
            onShowMessage = onShowMessage,
        )

        KhToolModule.FINANCE -> FinanceToolView(
            contractorSettings = contractorSettings,
            installments = installments,
            onBack = { activeModule = KhToolModule.HUB },
            onSaveInstallment = onSaveInstallment,
            onDeleteInstallment = onDeleteInstallment,
            onShowMessage = onShowMessage,
        )

        KhToolModule.VISIT_REPORT -> VisitReportToolView(
            contractorSettings = contractorSettings,
            reports = visitReports,
            onBack = { activeModule = KhToolModule.HUB },
            onSaveReport = onSaveVisitReport,
            onDeleteReport = onDeleteVisitReport,
            onShowMessage = onShowMessage,
        )

        KhToolModule.AGENDA -> AgendaToolView(
            events = agendaEvents,
            onBack = { activeModule = KhToolModule.HUB },
            onSaveEvent = onSaveAgendaEvent,
            onDeleteEvent = onDeleteAgendaEvent,
        )

        KhToolModule.CALCULATOR -> CalculatorAndDeliveryToolView(
            deliveryItems = deliveryItems,
            onBack = { activeModule = KhToolModule.HUB },
            onSaveDeliveryItem = onSaveDeliveryItem,
            onDeleteDeliveryItem = onDeleteDeliveryItem,
            onSeedChecklist = onSeedDeliveryChecklist,
        )
    }
}

@Composable
private fun ToolHubRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = KhSurface,
        border = BorderStroke(1.dp, KhBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = KhSurfaceElevated,
                border = BorderStroke(1.dp, KhBorder),
                modifier = Modifier.size(44.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(icon, contentDescription = null, tint = KhSage, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
            }
        }
    }
}

@Composable
private fun ContractsToolView(
    contractorSettings: KhContractorSettings,
    contracts: List<KhServiceContract>,
    onBack: () -> Unit,
    onSaveContract: (KhServiceContract) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var serviceType by remember { mutableStateOf("arquitetonico") }
    var clientName by remember { mutableStateOf("") }
    var clientCpf by remember { mutableStateOf("") }
    var clientEmail by remember { mutableStateOf("") }
    var propertyAddress by remember { mutableStateOf("") }
    var totalValue by remember { mutableStateOf("") }
    var paymentSummary by remember { mutableStateOf("50% na assinatura e 50% na entrega") }
    var deadlineDays by remember { mutableStateOf("30") }

    val previewText = DocumentExportEngine.buildContractText(
        serviceType = serviceType,
        contractor = contractorSettings,
        clientName = clientName,
        clientCpfCnpj = clientCpf,
        clientAddress = "",
        propertyAddress = propertyAddress,
        totalValue = totalValue.replace(",", ".").toDoubleOrNull() ?: 0.0,
        paymentSummary = paymentSummary,
        deadlineDays = deadlineDays.toIntOrNull() ?: 30,
    )

    Column(modifier = Modifier.fillMaxSize().background(KhObsidianBg)) {
        TextButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp).height(48.dp)) {
            Text("← Ferramentas", color = KhSage)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { KhSectionHeader("5 modelos oficiais", "Gerador de Contratos") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(KhLabels.allServiceTypes) { st ->
                        FilterChip(
                            selected = serviceType == st,
                            onClick = { serviceType = st },
                            label = { Text(KhLabels.serviceType(st)) },
                        )
                    }
                }
            }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Contratante (nome completo)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = clientCpf, onValueChange = { clientCpf = it }, label = { Text("CPF / CNPJ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = clientEmail, onValueChange = { clientEmail = it }, label = { Text("E-mail do cliente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = propertyAddress, onValueChange = { propertyAddress = it }, label = { Text("Endereço do imóvel") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = totalValue, onValueChange = { totalValue = it }, label = { Text("Valor (R$)") }, singleLine = true, modifier = Modifier.weight(1.3f))
                            OutlinedTextField(value = deadlineDays, onValueChange = { deadlineDays = it }, label = { Text("Prazo (dias)") }, singleLine = true, modifier = Modifier.weight(0.7f))
                        }
                        OutlinedTextField(value = paymentSummary, onValueChange = { paymentSummary = it }, label = { Text("Forma de pagamento") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                val v = totalValue.replace(",", ".").toDoubleOrNull() ?: 0.0
                                onSaveContract(
                                    KhServiceContract(
                                        serviceType = serviceType,
                                        title = "${KhLabels.serviceType(serviceType)} — ${clientName.ifBlank { "Cliente" }}",
                                        status = "rascunho",
                                        clientEmail = clientEmail,
                                        clientName = clientName,
                                        totalValue = v,
                                        paymentSummary = paymentSummary,
                                        propertyAddress = propertyAddress,
                                        renderedText = previewText,
                                    ),
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Salvar no portal KH Engenharia") }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    DocumentExportEngine.exportAndSharePdf(
                                        context, "contrato_${serviceType}", "Contrato — ${KhLabels.serviceType(serviceType)}",
                                        contractorSettings.creaNumber, previewText,
                                    ).onFailure { onShowMessage("Erro ao exportar PDF.") }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF")
                            }
                            Button(
                                onClick = {
                                    DocumentExportEngine.exportAndShareDocx(
                                        context, "contrato_${serviceType}", "Contrato — ${KhLabels.serviceType(serviceType)}",
                                        previewText,
                                    ).onFailure { onShowMessage("Erro ao exportar DOCX.") }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("DOCX")
                            }
                        }
                    }
                }
            }
            if (contracts.isNotEmpty()) {
                item { Text("CONTRATOS SALVOS (${contracts.size})", style = MaterialTheme.typography.labelSmall, color = KhSage) }
                items(contracts, key = { it.id }) { c ->
                    Surface(shape = RoundedCornerShape(12.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.title.ifBlank { c.code }, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                Text("${DocumentExportEngine.formatBrl(c.totalValue)} · ${KhLabels.contractStatus(c.status)}", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                            }
                            IconButton(
                                onClick = {
                                    DocumentExportEngine.exportAndSharePdf(
                                        context, "contrato_${c.code.ifBlank { c.id }}", c.title, contractorSettings.creaNumber,
                                        c.renderedText.ifBlank { previewText },
                                    )
                                },
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = "Exportar PDF", tint = KhSage)
                            }
                        }
                    }
                }
            }
        }
    }
}
