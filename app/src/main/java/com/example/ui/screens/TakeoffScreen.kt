package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FurnitureCountLine
import com.example.data.TakeoffCalculator
import com.example.data.model.BudgetSettings
import com.example.ui.KHBuilderUiState
import com.example.ui.components.EmptyStatePanel
import com.example.export.ProjectBackupManager
import java.text.NumberFormat
import java.util.Locale

@Composable
fun TakeoffScreen(
    state: KHBuilderUiState,
    onUpdateClientName: (String) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onUpdateBudget: ((BudgetSettings) -> BudgetSettings) -> Unit,
    onUpdateCustomItemPrice: (String, Float) -> Unit,
    onAddChecklistItem: (String) -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onRemoveChecklistItem: (String) -> Unit,
    onOpenStudio: () -> Unit,
    onCreateStarterRoom: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val project = state.activeProject
    if (project == null) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EmptyStatePanel(
                title = "Nenhum projeto ativo",
                body = "Crie ou selecione um projeto para ver o quantitativo de materiais, orçamento em R$ e checklist.",
                icon = Icons.Outlined.Architecture,
            )
            Button(onClick = onCreateStarterRoom) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Criar Sala de Estar")
            }
        }
        return
    }

    val ptBr = remember { Locale.forLanguageTag("pt-BR") }
    val currency = remember { NumberFormat.getCurrencyInstance(ptBr) }
    val takeoff = remember(project, state.catalogMap) {
        TakeoffCalculator.calculate(project, state.catalogMap)
    }

    var showBudgetParams by remember { mutableStateOf(false) }
    var newTaskText by remember { mutableStateOf("") }
    var editingFurniturePrice by remember { mutableStateOf<FurnitureCountLine?>(null) }

    val doneTasks = project.checklist.count { it.done }
    val totalTasks = project.checklist.size

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("takeoff_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + Quick Export Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quantitativo & Obra",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${project.name} • ${takeoff.levelCount} ${if (takeoff.levelCount == 1) "andar" else "andares"} • ${project.floorStyle.labelPt}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onOpenStudio,
                        modifier = Modifier.testTag("takeoff_open_studio_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ViewInAr,
                            contentDescription = "Abrir Estúdio 3D",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val ok = ProjectBackupManager.shareTakeoffReport(context, project, takeoff)
                            if (!ok) onShowMessage("Não foi possível gerar o relatório")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("takeoff_share_report_btn"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Relatório TXT", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val ok = ProjectBackupManager.shareProjectJson(context, project)
                            if (!ok) onShowMessage("Não foi possível exportar o backup")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("takeoff_export_json_btn"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Backup JSON", maxLines = 1)
                    }
                }

                OutlinedTextField(
                    value = project.clientName,
                    onValueChange = onUpdateClientName,
                    label = { Text("Cliente / Referência") },
                    placeholder = { Text("Ex: Reforma Apto 302 — Maria") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("takeoff_client_input"),
                )
            }
        }

        // Budget Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                                )
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Total Estimado",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            )
                            Text(
                                text = currency.format(takeoff.grandTotal),
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("takeoff_grand_total"),
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Calculate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f),
                            modifier = Modifier.size(40.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CostBreakdownChip("Piso", currency.format(takeoff.floorCost), Modifier.weight(1f))
                        CostBreakdownChip("Pintura", currency.format(takeoff.wallPaintCost), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CostBreakdownChip("Esquadrias", currency.format(takeoff.openingsCost), Modifier.weight(1f))
                        CostBreakdownChip("Móveis", currency.format(takeoff.furnitureCost), Modifier.weight(1f))
                    }
                }
            }
        }

        // Technical Quantities Grid
        item {
            SectionCard(title = "Levantamento Técnico") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricBox(
                        label = "Área de piso",
                        value = String.format(ptBr, "%.2f m²", takeoff.floorAreaSqM),
                        sub = String.format(ptBr, "+%d%% perda: %.2f m²", project.budget.floorWastePercent, takeoff.floorAreaWithWasteSqM),
                        modifier = Modifier.weight(1f),
                    )
                    MetricBox(
                        label = "Paredes (linear)",
                        value = String.format(ptBr, "%.2f m", takeoff.wallLinearM),
                        sub = String.format(ptBr, "Rodapé: %.2f m", takeoff.baseboardLinearM),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricBox(
                        label = "Pintura líquida",
                        value = String.format(ptBr, "%.2f m²", takeoff.netWallAreaSqM),
                        sub = String.format(ptBr, "Vãos desc.: %.2f m²", takeoff.openingsAreaSqM),
                        modifier = Modifier.weight(1f),
                    )
                    MetricBox(
                        label = "Tinta (${project.budget.paintCoats} demãos)",
                        value = String.format(ptBr, "%.1f L", takeoff.paintLitersNeeded),
                        sub = "${takeoff.paintCans36L} ${if (takeoff.paintCans36L == 1) "galão" else "galões"} de 3,6 L",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricBox(
                        label = "Portas",
                        value = "${takeoff.doorCount} un",
                        sub = "Vãos de passagem",
                        modifier = Modifier.weight(1f),
                    )
                    MetricBox(
                        label = "Janelas",
                        value = "${takeoff.windowCount} un",
                        sub = "Esquadrias de luz",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Editable Unit Prices & Parameters
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showBudgetParams = !showBudgetParams }
                            .padding(vertical = 4.dp)
                            .testTag("takeoff_params_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preços Unitários & Parâmetros",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Edite valores de m², tinta, portas, janelas e perda",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = if (showBudgetParams) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showBudgetParams) "Recolher" else "Expandir",
                        )
                    }

                    AnimatedVisibility(visible = showBudgetParams) {
                        val b = project.budget
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FloatParamField(
                                    label = "Piso (R$/m²)",
                                    value = b.floorPricePerSqM,
                                    onCommit = { v -> onUpdateBudget { it.copy(floorPricePerSqM = v) } },
                                    modifier = Modifier.weight(1f),
                                )
                                IntParamField(
                                    label = "Perda piso (%)",
                                    value = b.floorWastePercent,
                                    onCommit = { v -> onUpdateBudget { it.copy(floorWastePercent = v.coerceIn(0, 50)) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FloatParamField(
                                    label = "Pintura (R$/m²)",
                                    value = b.wallPaintPricePerSqM,
                                    onCommit = { v -> onUpdateBudget { it.copy(wallPaintPricePerSqM = v) } },
                                    modifier = Modifier.weight(1f),
                                )
                                IntParamField(
                                    label = "Demãos",
                                    value = b.paintCoats,
                                    onCommit = { v -> onUpdateBudget { it.copy(paintCoats = v.coerceIn(1, 6)) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FloatParamField(
                                    label = "Porta (R$/un)",
                                    value = b.doorUnitPrice,
                                    onCommit = { v -> onUpdateBudget { it.copy(doorUnitPrice = v) } },
                                    modifier = Modifier.weight(1f),
                                )
                                FloatParamField(
                                    label = "Janela (R$/un)",
                                    value = b.windowUnitPrice,
                                    onCommit = { v -> onUpdateBudget { it.copy(windowUnitPrice = v) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            FloatParamField(
                                label = "Rendimento tinta (m²/L)",
                                value = b.paintCoverageSqMPerLiter,
                                onCommit = { v -> onUpdateBudget { it.copy(paintCoverageSqMPerLiter = v.coerceAtLeast(1f)) } },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        // Openings List
        if (takeoff.openingLines.isNotEmpty()) {
            item {
                SectionCard(title = "Esquadrias (${takeoff.doorCount + takeoff.windowCount} un)") {
                    takeoff.openingLines.forEachIndexed { idx, line ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${line.quantity}× ${line.type.labelPt}",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = String.format(ptBr, "Área total: %.2f m² • %s/un", line.areaSqM, currency.format(line.unitPrice)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = currency.format(line.subtotal),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // Furniture List with inline custom price editing
        item {
            val totalPieces = takeoff.furnitureLines.sumOf { it.quantity }
            SectionCard(title = "Móveis e Itens ($totalPieces un)") {
                if (takeoff.furnitureLines.isEmpty()) {
                    Text(
                        text = "Nenhum móvel posicionado ainda. Adicione itens pelo Catálogo ou Estúdio 3D.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "Toque em um item para informar o preço unitário no orçamento.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    takeoff.furnitureLines.forEachIndexed { idx, line ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingFurniturePrice = line }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${line.quantity}× ${line.namePt}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${line.categoryPt} • ${line.dimensionsLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (line.unitPrice > 0f) currency.format(line.subtotal) else "Definir R$",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (line.unitPrice > 0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                )
                                if (line.unitPrice > 0f) {
                                    Text(
                                        text = "${currency.format(line.unitPrice)}/un",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(onClick = { editingFurniturePrice = line }) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Editar preço",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Field Checklist
        item {
            SectionCard(
                title = "Checklist de Obra",
                trailingBadge = if (totalTasks > 0) "$doneTasks/$totalTasks" else null,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newTaskText,
                        onValueChange = { newTaskText = it },
                        placeholder = { Text("Ex: Medir ponto elétrico, conferir esquadro") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("takeoff_checklist_input"),
                    )
                    Button(
                        onClick = {
                            if (newTaskText.isNotBlank()) {
                                onAddChecklistItem(newTaskText)
                                newTaskText = ""
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("takeoff_checklist_add_btn"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Adicionar tarefa")
                    }
                }

                if (project.checklist.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    project.checklist.forEach { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleChecklistItem(task.id) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = task.done,
                                onCheckedChange = { onToggleChecklistItem(task.id) },
                            )
                            Text(
                                text = task.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (task.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onRemoveChecklistItem(task.id) }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Remover tarefa",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Field Notes
        item {
            SectionCard(title = "Observações Técnicas") {
                OutlinedTextField(
                    value = project.notes,
                    onValueChange = onUpdateNotes,
                    placeholder = { Text("Anotações de obra, fornecedores, cores, medidas de conferência…") },
                    minLines = 3,
                    maxLines = 8,
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("takeoff_notes_input"),
                )
            }
        }
    }

    editingFurniturePrice?.let { line ->
        var priceText by remember(line.modelId) {
            mutableStateOf(if (line.unitPrice > 0f) String.format(Locale.US, "%.2f", line.unitPrice) else "")
        }
        AlertDialog(
            onDismissRequest = { editingFurniturePrice = null },
            title = { Text("Preço unitário") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${line.namePt} (${line.quantity}× no ambiente)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Valor em R$ (por unidade)") },
                        placeholder = { Text("0.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = priceText.replace(",", ".").toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
                    onUpdateCustomItemPrice(line.modelId, parsed)
                    editingFurniturePrice = null
                }) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingFurniturePrice = null }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun CostBreakdownChip(label: String, amount: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    trailingBadge: String? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                trailingBadge?.let { badge ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun FloatParamField(
    label: String,
    value: Float,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(value) { mutableStateOf(String.format(Locale.US, "%.2f", value).removeSuffix(".00")) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw
            raw.replace(",", ".").toFloatOrNull()?.takeIf { it >= 0f }?.let(onCommit)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    )
}

@Composable
private fun IntParamField(
    label: String,
    value: Int,
    onCommit: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw.filter { it.isDigit() }
            text.toIntOrNull()?.let(onCommit)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    )
}
