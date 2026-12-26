package com.example.ui.kh

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.kh.KhContractorSettings
import com.example.data.model.LightingPreset
import com.example.firebase.getAppSigningDigest
import com.example.settings.AppPreferences
import com.example.settings.KhAppPreferences
import com.example.ui.theme.KhBorder
import com.example.ui.theme.KhDanger
import com.example.ui.theme.KhObsidianBg
import com.example.ui.theme.KhSage
import com.example.ui.theme.KhSageContainer
import com.example.ui.theme.KhSilverAccent
import com.example.ui.theme.KhSilverInk
import com.example.ui.theme.KhSurface
import com.example.ui.theme.KhSurfaceElevated
import com.example.ui.theme.KhTextMuted
import com.example.ui.theme.KhTextPrimary
import com.example.ui.theme.KhTextSecondary
import com.example.update.AppUpdateManager
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KhSettingsScreen(
    userName: String,
    userEmail: String,
    isOnline: Boolean,
    isAdminVerified: Boolean?,
    appPrefs: KhAppPreferences,
    contractorSettings: KhContractorSettings,
    onSaveContractorSettings: (KhContractorSettings) -> Unit,
    onApplyBuilderPrefs: (snapToGrid: Boolean, lightingPreset: LightingPreset) -> Unit,
    onCheckUpdate: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val appSha1 = remember { getAppSigningDigest(context, "SHA-1") }

    var bdiInput by remember(appPrefs.defaultBdiPercent) {
        mutableStateOf(
            if (appPrefs.defaultBdiPercent % 1.0 == 0.0) appPrefs.defaultBdiPercent.toInt().toString()
            else String.format(Locale.US, "%.1f", appPrefs.defaultBdiPercent),
        )
    }
    var validityInput by remember(appPrefs.defaultProposalValidityDays) {
        mutableStateOf(appPrefs.defaultProposalValidityDays.toString())
    }
    var selectedIfcSchema by remember(appPrefs.defaultIfcSchema) {
        mutableStateOf(appPrefs.defaultIfcSchema)
    }

    var fullName by remember { mutableStateOf(contractorSettings.fullName) }
    var companyName by remember { mutableStateOf(contractorSettings.companyName) }
    var creaNumber by remember { mutableStateOf(contractorSettings.creaNumber) }
    var cityState by remember { mutableStateOf(contractorSettings.cityState) }
    var phone by remember { mutableStateOf(contractorSettings.phone) }
    var email by remember { mutableStateOf(contractorSettings.email.ifBlank { userEmail }) }
    var cpfCnpj by remember { mutableStateOf(contractorSettings.cpfCnpj) }
    var address by remember { mutableStateOf(contractorSettings.address) }

    LaunchedEffect(contractorSettings) {
        fullName = contractorSettings.fullName
        companyName = contractorSettings.companyName
        creaNumber = contractorSettings.creaNumber
        cityState = contractorSettings.cityState
        phone = contractorSettings.phone
        email = contractorSettings.email.ifBlank { userEmail }
        cpfCnpj = contractorSettings.cpfCnpj
        address = contractorSettings.address
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhObsidianBg),
    ) {
        Surface(
            color = KhSurface,
            border = BorderStroke(1.dp, KhBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = KhSage,
                        )
                    }
                    Column {
                        Text(
                            text = "Configurações",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = KhTextPrimary,
                        )
                        Text(
                            text = "KH Engenharia · v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelSmall,
                            color = KhSage,
                        )
                    }
                }
                TextButton(
                    onClick = {
                        AppPreferences.resetDefaults(context)
                        val reset = AppPreferences.get(context)
                        onApplyBuilderPrefs(reset.defaultSnapToGrid, reset.defaultLightingPreset)
                        onShowMessage("Preferências restauradas para o padrão.")
                    },
                    modifier = Modifier.height(48.dp).testTag("settings_reset_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        tint = KhTextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Padrão", color = KhTextSecondary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 840.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. App & Updates
            item {
                SettingsSectionCard(
                    title = "App & Atualizações",
                    subtitle = "Repositório: ${BuildConfig.GITHUB_REPO}",
                    icon = Icons.Filled.SystemUpdate,
                ) {
                    SettingsSwitchRow(
                        title = "Verificar atualizações ao iniciar",
                        subtitle = "Consulta novas versões no GitHub Releases na abertura",
                        checked = appPrefs.autoCheckUpdates,
                        testTag = "settings_auto_update_switch",
                        onCheckedChange = {
                            AppPreferences.setAutoCheckUpdates(context, it)
                            onShowMessage(if (it) "Verificação automática ativada." else "Verificação automática desativada.")
                        },
                    )
                    SettingsSwitchRow(
                        title = "Exibir aviso de modo offline",
                        subtitle = "Mostra faixa superior quando estiver sem internet",
                        checked = appPrefs.showOfflineBanner,
                        testTag = "settings_offline_banner_switch",
                        onCheckedChange = {
                            AppPreferences.setShowOfflineBanner(context, it)
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onCheckUpdate,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KhSilverAccent,
                                contentColor = KhSilverInk,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_check_update_button"),
                        ) {
                            Text("Buscar atualização", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                AppUpdateManager.cleanupOldApks(context)
                                onShowMessage("Cache de APKs antigos limpo.")
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, KhBorder),
                            modifier = Modifier.height(48.dp).testTag("settings_clear_apk_cache_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CleaningServices,
                                contentDescription = "Limpar cache de APKs",
                                tint = KhSage,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // 2. Engineering, Proposals & BIM Defaults
            item {
                SettingsSectionCard(
                    title = "Engenharia, Orçamentos & BIM",
                    subtitle = "Valores pré-preenchidos em novas propostas e modelos",
                    icon = Icons.Filled.Engineering,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = bdiInput,
                            onValueChange = { bdiInput = it },
                            label = { Text("BDI padrão (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("settings_bdi_input"),
                        )
                        OutlinedTextField(
                            value = validityInput,
                            onValueChange = { validityInput = it },
                            label = { Text("Validade (dias)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("settings_validity_input"),
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf("10", "15", "20", "25", "30").forEach { pct ->
                            FilterChip(
                                selected = bdiInput == pct,
                                onClick = { bdiInput = pct },
                                label = { Text("$pct%") },
                            )
                        }
                    }
                    Text(
                        text = "Esquema IFC preferido",
                        style = MaterialTheme.typography.labelMedium,
                        color = KhTextSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppPreferences.supportedIfcSchemas.forEach { schema ->
                            FilterChip(
                                selected = selectedIfcSchema == schema,
                                onClick = { selectedIfcSchema = schema },
                                label = { Text(schema) },
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val bdi = bdiInput.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 200.0) ?: 15.0
                            val days = validityInput.toIntOrNull()?.coerceIn(1, 365) ?: 15
                            AppPreferences.setEngineeringDefaults(context, bdi, days, selectedIfcSchema)
                            onShowMessage("Padrões de engenharia salvos!")
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KhSageContainer,
                            contentColor = KhSage,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_defaults_button"),
                    ) {
                        Text("Salvar padrões", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // 3. KHBuilder 3D Studio
            item {
                SettingsSectionCard(
                    title = "Estúdio 3D KHBuilder",
                    subtitle = "Preferências aplicadas na planta 2D e cena 3D",
                    icon = Icons.Filled.ViewInAr,
                ) {
                    SettingsSwitchRow(
                        title = "Encaixe na grade (Snap)",
                        subtitle = "Alinha paredes e móveis automaticamente ao arrastar",
                        checked = appPrefs.defaultSnapToGrid,
                        testTag = "settings_snap_switch",
                        onCheckedChange = { enabled ->
                            AppPreferences.setDefaultSnapToGrid(context, enabled)
                            onApplyBuilderPrefs(enabled, appPrefs.defaultLightingPreset)
                        },
                    )
                    Text(
                        text = "Iluminação inicial da cena 3D",
                        style = MaterialTheme.typography.labelMedium,
                        color = KhTextSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LightingPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = appPrefs.defaultLightingPreset == preset,
                                onClick = {
                                    AppPreferences.setDefaultLightingPreset(context, preset)
                                    onApplyBuilderPrefs(appPrefs.defaultSnapToGrid, preset)
                                },
                                label = { Text(preset.labelPt) },
                            )
                        }
                    }
                }
            }

            // 4. Contractor / Firm Profile synced to Firestore
            item {
                SettingsSectionCard(
                    title = "Dados Profissionais",
                    subtitle = "Usados nos cabeçalhos de PDF, DOCX, Contratos e IFC4",
                    icon = Icons.Filled.Badge,
                ) {
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Responsável técnico") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = companyName, onValueChange = { companyName = it }, label = { Text("Empresa / Escritório") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = creaNumber, onValueChange = { creaNumber = it }, label = { Text("Registro CREA") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = cityState, onValueChange = { cityState = it }, label = { Text("Cidade - UF") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Telefone / WhatsApp") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = cpfCnpj, onValueChange = { cpfCnpj = it }, label = { Text("CPF / CNPJ") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("E-mail profissional") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Endereço comercial") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onSaveContractorSettings(
                                contractorSettings.copy(
                                    fullName = fullName.trim(),
                                    companyName = companyName.trim(),
                                    creaNumber = creaNumber.trim(),
                                    cityState = cityState.trim(),
                                    phone = phone.trim(),
                                    email = email.trim(),
                                    cpfCnpj = cpfCnpj.trim(),
                                    address = address.trim(),
                                ),
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KhSilverAccent,
                            contentColor = KhSilverInk,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_contractor_button"),
                    ) {
                        Text("Salvar dados profissionais", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 5. Diagnostics & Account
            item {
                SettingsSectionCard(
                    title = "Diagnóstico & Conta",
                    subtitle = "$userName · $userEmail",
                    icon = Icons.Filled.Security,
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        KhStatusPill(
                            label = if (isOnline) "Online" else "Offline",
                            tone = if (isOnline) KhBadgeTone.SUCCESS else KhBadgeTone.WARNING,
                        )
                        KhStatusPill(
                            label = when (isAdminVerified) {
                                true -> "Portal admin verificado"
                                false -> "Modo workspace"
                                null -> "Verificando portal..."
                            },
                            tone = when (isAdminVerified) {
                                true -> KhBadgeTone.SAGE
                                false -> KhBadgeTone.WARNING
                                null -> KhBadgeTone.NEUTRAL
                            },
                        )
                    }
                    Surface(
                        color = KhSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, KhBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("SHA-1 da assinatura deste APK", style = MaterialTheme.typography.labelSmall, color = KhTextMuted)
                                Text(
                                    text = appSha1.ifBlank { "Indisponível" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KhTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(appSha1))
                                    onShowMessage("SHA-1 copiado para a área de transferência!")
                                },
                                modifier = Modifier.testTag("settings_copy_sha1_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copiar SHA-1",
                                    tint = KhSage,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, KhDanger.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = KhDanger),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sair da conta")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = KhSurface,
        border = BorderStroke(1.dp, KhBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = KhSageContainer,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = KhSage,
                        modifier = Modifier.padding(8.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = KhTextPrimary,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = KhTextSecondary,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = KhTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = KhTextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = KhSilverInk,
                checkedTrackColor = KhSage,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
