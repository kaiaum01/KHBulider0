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
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.kh.KhContractorSettings
import com.example.data.kh.KhProject
import com.example.data.kh.KhWork
import com.example.data.kh.computeWorkTotals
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
import com.example.ui.theme.KhWarning
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

@Composable
fun KhWorksScreen(
    works: List<KhWork>,
    portalProjects: List<KhProject>,
    contractorSettings: KhContractorSettings,
    onSaveWork: (KhWork, Boolean) -> Unit,
    onDeleteWork: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    var selectedWorkId by remember { mutableStateOf<String?>(null) }
    var showNewDialog by remember { mutableStateOf(false) }

    val selectedWork = selectedWorkId?.let { id -> works.firstOrNull { it.id == id } }
    if (selectedWork != null) {
        BackHandler { selectedWorkId = null }
        KhWorkDetailView(
            work = selectedWork,
            contractorSettings = contractorSettings,
            onBack = { selectedWorkId = null },
            onUpdate = { updated -> onSaveWork(updated, false) },
            onDelete = {
                onDeleteWork(selectedWork.id)
                selectedWorkId = null
            },
            onShowMessage = onShowMessage,
        )
        return
    }

    Scaffold(
        containerColor = KhObsidianBg,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewDialog = true },
                containerColor = KhSilverAccent,
                contentColor = KhSilverInk,
                modifier = Modifier.testTag("works_new_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Nova obra")
            }
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                KhSectionHeader(
                    eyebrow = "Gestão em campo",
                    title = "Obras & Cronograma",
                )
            }
            if (works.isEmpty()) {
                item {
                    KhEmptyState(
                        icon = Icons.Filled.Construction,
                        title = "Nenhuma obra cadastrada",
                        subtitle = "Controle cronograma, diário de obra, compras e custos planejado vs. realizado.",
                    )
                }
            } else {
                items(works, key = { it.id }) { work ->
                    val totals = computeWorkTotals(work)
                    Surface(
                        onClick = { selectedWorkId = work.id },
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
                                    text = work.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KhTextPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                KhStatusPill(
                                    label = "${String.format(Locale("pt", "BR"), "%.0f", totals.progressPct)}%",
                                    tone = KhBadgeTone.SAGE,
                                )
                            }
                            if (work.clientName.isNotBlank() || work.address.isNotBlank()) {
                                Text(
                                    text = listOf(work.clientName, work.address).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KhTextSecondary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (totals.progressPct / 100.0).toFloat().coerceIn(0f, 1f) },
                                color = KhSage,
                                trackColor = KhSurfaceElevated,
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Comprometido: ${DocumentExportEngine.formatBrl(totals.committed)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KhTextMuted,
                                )
                                Text(
                                    text = "Saldo: ${DocumentExportEngine.formatBrl(totals.balance)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (totals.balance < 0) KhDanger else KhSage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewWorkDialog(
            portalProjects = portalProjects,
            onDismiss = { showNewDialog = false },
            onCreate = { work ->
                onSaveWork(work, true)
                showNewDialog = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhWorkDetailView(
    work: KhWork,
    contractorSettings: KhContractorSettings,
    onBack: () -> Unit,
    onUpdate: (KhWork) -> Unit,
    onDelete: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val totals = computeWorkTotals(work)
    var tab by remember { mutableIntStateOf(0) }

    var newTaskName by remember { mutableStateOf("") }
    var newTaskBudget by remember { mutableStateOf("") }
    var newLogWeather by remember { mutableStateOf("Ensolarado") }
    var newLogTeam by remember { mutableStateOf("") }
    var newLogNotes by remember { mutableStateOf("") }
    var newCostName by remember { mutableStateOf("") }
    var newCostVendor by remember { mutableStateOf("") }
    var newCostQty by remember { mutableStateOf("1") }
    var newCostPrice by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhObsidianBg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                Text("← Obras", color = KhSage)
            }
            Row {
                IconButton(
                    onClick = {
                        val txt = DocumentExportEngine.buildWorkReportText(work, contractorSettings)
                        DocumentExportEngine.exportAndSharePdf(
                            context, "obra_${work.name}", work.name, "Relatório de Acompanhamento de Obra", txt,
                        ).onFailure { onShowMessage("Falha ao gerar PDF.") }
                    },
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = "Exportar PDF", tint = KhSage)
                }
                IconButton(
                    onClick = {
                        val txt = DocumentExportEngine.buildWorkReportText(work, contractorSettings)
                        DocumentExportEngine.exportAndShareDocx(context, "obra_${work.name}", work.name, txt)
                            .onFailure { onShowMessage("Falha ao gerar DOCX.") }
                    },
                ) {
                    Icon(Icons.Filled.Description, contentDescription = "Exportar DOCX", tint = KhSilverAccent)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Excluir obra", tint = KhDanger)
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(work.name, style = MaterialTheme.typography.titleLarge, color = KhTextPrimary)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KhMetricCard(
                    label = "Avanço",
                    value = "${String.format(Locale("pt", "BR"), "%.0f", totals.progressPct)}%",
                    subtitle = "Saldo ${DocumentExportEngine.formatBrl(totals.balance)}",
                    modifier = Modifier.weight(1f),
                )
                KhMetricCard(
                    label = "Pago / Aberto",
                    value = DocumentExportEngine.formatBrl(totals.paid),
                    subtitle = "Aberto ${DocumentExportEngine.formatBrl(totals.open)}",
                    accent = if (totals.open > 0) KhWarning else KhSage,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        PrimaryTabRow(
            selectedTabIndex = tab,
            containerColor = KhObsidianBg,
            contentColor = KhSage,
        ) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Cronograma", maxLines = 1) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Diário", maxLines = 1) })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Custos", maxLines = 1) })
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
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = newTaskName, onValueChange = { newTaskName = it }, label = { Text("Nova etapa (ex.: Fundação)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = newTaskBudget, onValueChange = { newTaskBudget = it }, label = { Text("Orçamento previsto (R$)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (newTaskName.isNotBlank()) {
                                            val updatedTasks = work.tasks + mapOf<String, Any>(
                                                "id" to UUID.randomUUID().toString(),
                                                "name" to newTaskName.trim(),
                                                "start" to DocumentExportEngine.todayBr(),
                                                "end" to "",
                                                "budget" to (newTaskBudget.replace(",", ".").toDoubleOrNull() ?: 0.0),
                                                "progress" to 0L,
                                            )
                                            onUpdate(work.copy(tasks = updatedTasks))
                                            newTaskName = ""
                                            newTaskBudget = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text("Adicionar etapa") }
                            }
                        }
                    }
                    items(work.parsedTasks(), key = { it.id }) { task ->
                        var p by remember(task.id, task.progress) { mutableFloatStateOf(task.progress.toFloat()) }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = KhSurface,
                            border = BorderStroke(1.dp, KhBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(task.name, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                    Text("${p.roundToLong()}% · ${DocumentExportEngine.formatBrl(task.budget)}", style = MaterialTheme.typography.labelSmall, color = KhSage)
                                }
                                Slider(
                                    value = p,
                                    onValueChange = { p = it },
                                    onValueChangeFinished = {
                                        val nextTasks = work.tasks.map { m ->
                                            if (m["id"] == task.id) m + ("progress" to p.roundToLong()) else m
                                        }
                                        onUpdate(work.copy(tasks = nextTasks))
                                    },
                                    valueRange = 0f..100f,
                                )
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
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(listOf("Ensolarado", "Nublado", "Chuva")) { w ->
                                        FilterChip(selected = newLogWeather == w, onClick = { newLogWeather = w }, label = { Text(w) })
                                    }
                                }
                                OutlinedTextField(value = newLogTeam, onValueChange = { newLogTeam = it }, label = { Text("Equipe em obra") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = newLogNotes, onValueChange = { newLogNotes = it }, label = { Text("Atividades e ocorrências") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (newLogNotes.isNotBlank()) {
                                            val nextLogs = listOf(
                                                mapOf<String, Any>(
                                                    "id" to UUID.randomUUID().toString(),
                                                    "date" to DocumentExportEngine.todayBr(),
                                                    "author" to contractorSettings.fullName,
                                                    "weather" to newLogWeather,
                                                    "team" to newLogTeam.trim(),
                                                    "notes" to newLogNotes.trim(),
                                                    "shared" to "Interno",
                                                ),
                                            ) + work.logs
                                            onUpdate(work.copy(logs = nextLogs))
                                            newLogTeam = ""
                                            newLogNotes = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text("Registrar no diário") }
                            }
                        }
                    }
                    items(work.parsedLogs(), key = { it.id }) { log ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = KhSurface,
                            border = BorderStroke(1.dp, KhBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.date, style = MaterialTheme.typography.labelLarge, color = KhSage)
                                    KhStatusPill(log.weather, KhBadgeTone.INFO)
                                }
                                if (log.team.isNotBlank()) {
                                    Text("Equipe: ${log.team}", style = MaterialTheme.typography.bodySmall, color = KhTextMuted)
                                }
                                Text(log.notes, style = MaterialTheme.typography.bodyMedium, color = KhTextPrimary)
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = KhSurface,
                            border = BorderStroke(1.dp, KhBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = newCostName, onValueChange = { newCostName = it }, label = { Text("Material ou serviço") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = newCostVendor, onValueChange = { newCostVendor = it }, label = { Text("Fornecedor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = newCostQty, onValueChange = { newCostQty = it }, label = { Text("Qtd") }, singleLine = true, modifier = Modifier.weight(0.7f))
                                    OutlinedTextField(value = newCostPrice, onValueChange = { newCostPrice = it }, label = { Text("Unit. (R$)") }, singleLine = true, modifier = Modifier.weight(1.3f))
                                }
                                Button(
                                    onClick = {
                                        if (newCostName.isNotBlank()) {
                                            val nextCosts = listOf(
                                                mapOf<String, Any>(
                                                    "id" to UUID.randomUUID().toString(),
                                                    "taskId" to "",
                                                    "name" to newCostName.trim(),
                                                    "vendor" to newCostVendor.trim(),
                                                    "category" to "Materiais",
                                                    "date" to DocumentExportEngine.todayBr(),
                                                    "dueDate" to "",
                                                    "paidDate" to "",
                                                    "qty" to (newCostQty.replace(",", ".").toDoubleOrNull() ?: 1.0),
                                                    "unit" to "un",
                                                    "price" to (newCostPrice.replace(",", ".").toDoubleOrNull() ?: 0.0),
                                                    "orderStage" to 1L,
                                                ),
                                            ) + work.costs
                                            onUpdate(work.copy(costs = nextCosts))
                                            newCostName = ""
                                            newCostVendor = ""
                                            newCostQty = "1"
                                            newCostPrice = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text("Lançar custo / pedido") }
                            }
                        }
                    }
                    items(work.parsedCosts(), key = { it.id }) { c ->
                        val stageLabel = when (c.orderStage) {
                            0L -> "Cotação"
                            1L -> "Pedido"
                            else -> "Recebido"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = KhSurface,
                            border = BorderStroke(1.dp, KhBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                        Text(
                                            text = "${c.vendor.ifBlank { "Sem fornecedor" }} · ${DocumentExportEngine.formatBrl(c.totalValue)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KhTextSecondary,
                                        )
                                    }
                                    KhStatusPill(stageLabel, if (c.paidDate.isNotBlank()) KhBadgeTone.SUCCESS else KhBadgeTone.WARNING)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val nextStage = (c.orderStage + 1L) % 3L
                                            val nextCosts = work.costs.map { m ->
                                                if (m["id"] == c.id) m + ("orderStage" to nextStage) else m
                                            }
                                            onUpdate(work.copy(costs = nextCosts))
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) { Text("Avançar etapa", maxLines = 1) }
                                    OutlinedButton(
                                        onClick = {
                                            val nextPaid = if (c.paidDate.isBlank()) DocumentExportEngine.todayBr() else ""
                                            val nextCosts = work.costs.map { m ->
                                                if (m["id"] == c.id) m + ("paidDate" to nextPaid) else m
                                            }
                                            onUpdate(work.copy(costs = nextCosts))
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) { Text(if (c.paidDate.isBlank()) "Marcar pago" else "Reabrir", maxLines = 1) }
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
private fun NewWorkDialog(
    portalProjects: List<KhProject>,
    onDismiss: () -> Unit,
    onCreate: (KhWork) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var client by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf("") }
    var linkedProjectId by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KhSurfaceElevated,
        title = { Text("Nova Obra", color = KhTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome da obra") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Cliente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Endereço") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = budget, onValueChange = { budget = it }, label = { Text("Orçamento total (R$)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (portalProjects.isNotEmpty()) {
                    Text("Vincular a projeto:", style = MaterialTheme.typography.labelSmall, color = KhTextMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(portalProjects.take(8), key = { it.id }) { p ->
                            FilterChip(
                                selected = linkedProjectId == p.id,
                                onClick = {
                                    linkedProjectId = p.id
                                    if (name.isBlank()) name = p.title.take(60)
                                    if (client.isBlank()) client = p.clientName
                                    if (address.isBlank()) address = p.propertyAddress
                                },
                                label = { Text(p.code.ifBlank { p.title.take(10) }) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(
                            KhWork(
                                sourceProjectId = linkedProjectId,
                                name = name.trim(),
                                clientName = client.trim(),
                                address = address.trim(),
                                startDate = DocumentExportEngine.todayBr(),
                                budget = budget.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            ),
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
            ) { Text("Criar obra") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
