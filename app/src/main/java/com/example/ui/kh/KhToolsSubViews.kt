package com.example.ui.kh

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.kh.KhAgendaEvent
import com.example.data.kh.KhContractorSettings
import com.example.data.kh.KhDeliveryItem
import com.example.data.kh.KhInstallment
import com.example.data.kh.KhProposal
import com.example.data.kh.KhVisitReport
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
import com.example.settings.AppPreferences
import com.example.settings.formatBdi
import com.example.settings.parseBdi
import java.util.Locale
import kotlin.math.ceil

@Composable
fun ProposalsToolView(
    contractorSettings: KhContractorSettings,
    proposals: List<KhProposal>,
    onBack: () -> Unit,
    onSaveProposal: (KhProposal, Boolean) -> Unit,
    onDeleteProposal: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var client by remember { mutableStateOf("") }
    var itemDesc by remember { mutableStateOf("Projeto arquitetônico completo") }
    var itemValue by remember { mutableStateOf("") }
    val defaults = remember { AppPreferences.get(context) }
    var bdiPct by remember { mutableStateOf(formatBdi(defaults.defaultBdiPercent)) }
    val bdi = parseBdi(bdiPct)
    val base = itemValue.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }

    Column(modifier = Modifier.fillMaxSize().background(KhObsidianBg)) {
        TextButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp).height(48.dp)) {
            Text("← Ferramentas", color = KhSage)
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { KhSectionHeader("Comercial & BDI", "Propostas") }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título da proposta") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Cliente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = itemDesc, onValueChange = { itemDesc = it }, label = { Text("Escopo principal") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = itemValue, isError = itemValue.isNotBlank() && base == null, onValueChange = { itemValue = it }, label = { Text("Valor base (R$)") }, singleLine = true, modifier = Modifier.weight(1.3f))
                            OutlinedTextField(value = bdiPct, isError = bdi == null, onValueChange = { bdiPct = it }, label = { Text("BDI %") }, singleLine = true, modifier = Modifier.weight(0.7f))
                        }
                        if (bdi == null) Text("Informe um BDI de 0 a 200%.", color = MaterialTheme.colorScheme.error)
                        if (itemValue.isNotBlank() && base == null) Text("Informe um valor base válido.", color = MaterialTheme.colorScheme.error)
                        Button(
                            enabled = title.isNotBlank() && base != null && bdi != null,
                            onClick = {
                                if (title.isNotBlank() && base != null && bdi != null) {
                                    onSaveProposal(
                                        KhProposal(
                                            title = title.trim(),
                                            clientName = client.trim(),
                                            bdiPercent = bdi,
                                            validityDays = defaults.defaultProposalValidityDays.toLong(),
                                            items = listOf(
                                                mapOf("name" to itemDesc.trim(), "unit" to "vb", "qty" to 1.0, "unitPrice" to base),
                                            ),
                                            totalAmount = base * (1.0 + bdi / 100.0),
                                        ),
                                        true,
                                    )
                                    title = ""
                                    client = ""
                                    itemValue = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Salvar proposta") }
                    }
                }
            }
            items(proposals, key = { it.id }) { p ->
                Surface(shape = RoundedCornerShape(12.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.title, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                Text("${p.clientName.ifBlank { "-" }} · ${DocumentExportEngine.formatBrl(p.totalAmount)}", style = MaterialTheme.typography.bodySmall, color = KhSage)
                            }
                            KhStatusPill(p.status.replaceFirstChar { it.uppercase() }, statusToneFor(p.status))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val txt = DocumentExportEngine.buildProposalText(p, contractorSettings)
                                    DocumentExportEngine.exportAndSharePdf(context, "proposta_${p.code}", p.title, contractorSettings.creaNumber, txt)
                                        .onFailure { onShowMessage("Erro ao exportar PDF.") }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    val txt = DocumentExportEngine.buildProposalText(p, contractorSettings)
                                    DocumentExportEngine.exportAndShareDocx(context, "proposta_${p.code}", p.title, txt)
                                        .onFailure { onShowMessage("Erro ao exportar DOCX.") }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("DOCX")
                            }
                            IconButton(onClick = { onDeleteProposal(p.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Excluir", tint = KhDanger)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FinanceToolView(
    contractorSettings: KhContractorSettings,
    installments: List<KhInstallment>,
    onBack: () -> Unit,
    onSaveInstallment: (KhInstallment, Boolean) -> Unit,
    onDeleteInstallment: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var client by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("") }

    val received = installments.filter { it.status == "paga" }.sumOf { it.amount }
    val pending = installments.filter { it.status != "paga" }.sumOf { it.amount }

    Column(modifier = Modifier.fillMaxSize().background(KhObsidianBg)) {
        TextButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp).height(48.dp)) {
            Text("← Ferramentas", color = KhSage)
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { KhSectionHeader("Recebimentos", "Financeiro & Recibos") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KhMetricCard("Recebido", DocumentExportEngine.formatBrl(received), modifier = Modifier.weight(1f))
                    KhMetricCard("A receber", DocumentExportEngine.formatBrl(pending), modifier = Modifier.weight(1f))
                }
            }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Descrição da parcela") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Cliente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Valor (R$)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Vencimento") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Button(
                            onClick = {
                                if (title.isNotBlank()) {
                                    onSaveInstallment(
                                        KhInstallment(
                                            title = title.trim(),
                                            clientName = client.trim(),
                                            amount = amount.replace(",", ".").toDoubleOrNull() ?: 0.0,
                                            dueDate = dueDate.trim(),
                                            status = "pendente",
                                        ),
                                        true,
                                    )
                                    title = ""
                                    client = ""
                                    amount = ""
                                    dueDate = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Registrar parcela") }
                    }
                }
            }
            items(installments, key = { it.id }) { inst ->
                Surface(shape = RoundedCornerShape(12.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inst.title, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                                Text("${inst.clientName.ifBlank { "-" }} · ${DocumentExportEngine.formatBrl(inst.amount)}", style = MaterialTheme.typography.bodySmall, color = KhSage)
                            }
                            KhStatusPill(if (inst.status == "paga") "Paga" else "Pendente", statusToneFor(inst.status))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val nextPaid = inst.status != "paga"
                                    onSaveInstallment(
                                        inst.copy(
                                            status = if (nextPaid) "paga" else "pendente",
                                            paidDate = if (nextPaid) DocumentExportEngine.todayBr() else "",
                                        ),
                                        false,
                                    )
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text(if (inst.status == "paga") "Reabrir" else "Quitar") }
                            OutlinedButton(
                                onClick = {
                                    val txt = DocumentExportEngine.buildReceiptText(inst, contractorSettings)
                                    DocumentExportEngine.exportAndSharePdf(context, "recibo_${inst.id}", "Recibo — ${inst.title}", contractorSettings.creaNumber, txt)
                                        .onFailure { onShowMessage("Erro ao gerar recibo PDF.") }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text("Recibo PDF") }
                            IconButton(onClick = { onDeleteInstallment(inst.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remover", tint = KhDanger)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VisitReportToolView(
    contractorSettings: KhContractorSettings,
    reports: List<KhVisitReport>,
    onBack: () -> Unit,
    onSaveReport: (KhVisitReport, Boolean) -> Unit,
    onDeleteReport: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var client by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var findingTitle by remember { mutableStateOf("") }
    var findingSeverity by remember { mutableStateOf("media") }
    var pickedPhotos by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(6),
    ) { uris -> if (uris.isNotEmpty()) pickedPhotos = (pickedPhotos + uris).distinct() }

    Column(modifier = Modifier.fillMaxSize().background(KhObsidianBg)) {
        TextButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp).height(48.dp)) {
            Text("← Ferramentas", color = KhSage)
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { KhSectionHeader("Vistoria em campo", "Relatório de Visita") }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título da vistoria") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Cliente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Endereço do imóvel") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Síntese técnica") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = findingTitle, onValueChange = { findingTitle = it }, label = { Text("Constatação principal (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("baixa", "media", "alta", "critica")) { sev ->
                                FilterChip(selected = findingSeverity == sev, onClick = { findingSeverity = sev }, label = { Text(sev.uppercase()) })
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Anexar fotos (${pickedPhotos.size})")
                        }
                        if (pickedPhotos.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(pickedPhotos) { uri ->
                                    var bmp by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
                                    LaunchedEffect(uri) {
                                        bmp = withContext(Dispatchers.IO) {
                                            runCatching {
                                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                                                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                                                }
                                            }.getOrNull()
                                        }
                                    }
                                    bmp?.let { img ->
                                        Image(
                                            bitmap = img,
                                            contentDescription = "Foto da vistoria",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)),
                                        )
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = {
                                if (title.isNotBlank()) {
                                    val findings = if (findingTitle.isNotBlank()) {
                                        listOf(mapOf<String, Any>("title" to findingTitle.trim(), "severity" to findingSeverity, "description" to "", "recommendation" to ""))
                                    } else emptyList()
                                    onSaveReport(
                                        KhVisitReport(
                                            title = title.trim(),
                                            clientName = client.trim(),
                                            address = address.trim(),
                                            visitDate = DocumentExportEngine.todayBr(),
                                            summary = summary.trim(),
                                            findings = findings,
                                        ),
                                        true,
                                    )
                                    title = ""
                                    client = ""
                                    address = ""
                                    summary = ""
                                    findingTitle = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Salvar relatório") }
                    }
                }
            }
            items(reports, key = { it.id }) { rep ->
                Surface(shape = RoundedCornerShape(12.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rep.title, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                            Text("${rep.visitDate} · ${rep.clientName.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                        }
                        IconButton(onClick = {
                            val txt = DocumentExportEngine.buildVisitReportText(rep, contractorSettings)
                            DocumentExportEngine.exportAndSharePdf(context, "visita_${rep.id}", rep.title, contractorSettings.creaNumber, txt)
                                .onFailure { onShowMessage("Erro ao exportar PDF.") }
                        }) { Icon(Icons.Filled.PictureAsPdf, contentDescription = "PDF", tint = KhSage) }
                        IconButton(onClick = { onDeleteReport(rep.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Excluir", tint = KhDanger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AgendaToolView(
    events: List<KhAgendaEvent>,
    onBack: () -> Unit,
    onSaveEvent: (KhAgendaEvent, Boolean) -> Unit,
    onDeleteEvent: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("visita") }
    var date by remember { mutableStateOf(DocumentExportEngine.todayBr()) }
    var time by remember { mutableStateOf("09:00") }
    var client by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(KhObsidianBg)) {
        TextButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp).height(48.dp)) {
            Text("← Ferramentas", color = KhSage)
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { KhSectionHeader("Visitas & entregas", "Agenda") }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Compromisso") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("visita", "prazo", "entrega", "reuniao")) { k ->
                                FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.replaceFirstChar { it.uppercase() }) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Data") }, singleLine = true, modifier = Modifier.weight(1.2f))
                            OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Hora") }, singleLine = true, modifier = Modifier.weight(0.8f))
                        }
                        OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Cliente / local") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                if (title.isNotBlank()) {
                                    onSaveEvent(KhAgendaEvent(title = title.trim(), kind = kind, date = date.trim(), time = time.trim(), clientName = client.trim()), true)
                                    title = ""
                                    client = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Agendar") }
                    }
                }
            }
            items(events, key = { it.id }) { ev ->
                Surface(onClick = { onSaveEvent(ev.copy(done = !ev.done), false) }, shape = RoundedCornerShape(12.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(if (ev.done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, contentDescription = "Concluir", tint = if (ev.done) KhSage else KhTextMuted)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ev.title, style = MaterialTheme.typography.titleSmall, color = KhTextPrimary)
                            Text("${ev.date} ${ev.time} · ${ev.clientName.ifBlank { ev.kind }}", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                        }
                        IconButton(onClick = { onDeleteEvent(ev.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remover", tint = KhDanger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalculatorAndDeliveryToolView(
    deliveryItems: List<KhDeliveryItem>,
    onBack: () -> Unit,
    onSaveDeliveryItem: (KhDeliveryItem, Boolean) -> Unit,
    onDeleteDeliveryItem: (String) -> Unit,
    onSeedChecklist: (String) -> Unit,
) {
    var widthM by remember { mutableStateOf("4.5") }
    var lengthM by remember { mutableStateOf("5.0") }
    var heightM by remember { mutableStateOf("2.8") }
    var wastePct by remember { mutableStateOf("10") }
    var costPerSqM by remember { mutableStateOf("120") }
    val context = LocalContext.current
    var bdiPct by remember { mutableStateOf(formatBdi(AppPreferences.get(context).defaultBdiPercent)) }
    var newCheckLabel by remember { mutableStateOf("") }

    val w = widthM.replace(",", ".").toDoubleOrNull() ?: 0.0
    val l = lengthM.replace(",", ".").toDoubleOrNull() ?: 0.0
    val h = heightM.replace(",", ".").toDoubleOrNull() ?: 0.0
    val waste = (wastePct.replace(",", ".").toDoubleOrNull() ?: 10.0) / 100.0
    val unitCost = costPerSqM.replace(",", ".").toDoubleOrNull() ?: 0.0
    val bdi = parseBdi(bdiPct)

    val floorArea = w * l
    val floorWithWaste = floorArea * (1.0 + waste)
    val perimeter = 2.0 * (w + l)
    val wallArea = perimeter * h
    val paintCans = if (wallArea > 0) ceil((wallArea * 2.0) / 36.0).toInt() else 0
    val totalWithBdi = bdi?.let { floorWithWaste * unitCost * (1.0 + it / 100.0) }

    Column(modifier = Modifier.fillMaxSize().background(KhObsidianBg)) {
        TextButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp).height(48.dp)) {
            Text("← Ferramentas", color = KhSage)
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { KhSectionHeader("Dimensionamento rápido", "Calculadora & Entrega") }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = widthM, onValueChange = { widthM = it }, label = { Text("Larg. (m)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = lengthM, onValueChange = { lengthM = it }, label = { Text("Compr. (m)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = heightM, onValueChange = { heightM = it }, label = { Text("Pé-dir.") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = wastePct, onValueChange = { wastePct = it }, label = { Text("Perda %") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = costPerSqM, onValueChange = { costPerSqM = it }, label = { Text("R$/m²") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = bdiPct, isError = bdi == null, onValueChange = { bdiPct = it }, label = { Text("BDI %") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Surface(color = KhSurfaceElevated, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Piso líquido: ${String.format(Locale("pt", "BR"), "%.2f", floorArea)} m² | c/ perda: ${String.format(Locale("pt", "BR"), "%.2f", floorWithWaste)} m²", style = MaterialTheme.typography.bodySmall, color = KhTextPrimary)
                                Text("Rodapé/perímetro: ${String.format(Locale("pt", "BR"), "%.2f", perimeter)} m | Paredes: ${String.format(Locale("pt", "BR"), "%.2f", wallArea)} m²", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                                Text("Tinta (2 demãos): ~$paintCans galão(ões) de 3,6 L", style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                                if (totalWithBdi == null) {
                                    Text("Informe um BDI de 0 a 200%.", color = MaterialTheme.colorScheme.error)
                                } else Text("Estimativa c/ BDI: ${DocumentExportEngine.formatBrl(totalWithBdi)}", style = MaterialTheme.typography.titleSmall, color = KhSage)
                            }
                        }
                    }
                }
            }
            item { KhSectionHeader("Pacote de Entrega", "Checklist") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newCheckLabel, onValueChange = { newCheckLabel = it }, label = { Text("Novo item de entrega") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (newCheckLabel.isNotBlank()) {
                                onSaveDeliveryItem(KhDeliveryItem(label = newCheckLabel.trim(), category = "Entrega"), true)
                                newCheckLabel = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = KhSilverAccent, contentColor = KhSilverInk),
                        modifier = Modifier.height(52.dp),
                    ) { Text("+") }
                }
            }
            if (deliveryItems.isEmpty()) {
                item {
                    OutlinedButton(onClick = { onSeedChecklist("Projeto Padrão") }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Gerar checklist padrão de entrega")
                    }
                }
            } else {
                items(deliveryItems, key = { it.id }) { item ->
                    Surface(onClick = { onSaveDeliveryItem(item.copy(done = !item.done), false) }, shape = RoundedCornerShape(12.dp), color = KhSurface, border = BorderStroke(1.dp, KhBorder)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(if (item.done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, contentDescription = "Alternar item", tint = if (item.done) KhSage else KhTextMuted)
                            Text(item.label, style = MaterialTheme.typography.bodyMedium, color = KhTextPrimary, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDeleteDeliveryItem(item.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remover", tint = KhDanger)
                            }
                        }
                    }
                }
            }
        }
    }
}
