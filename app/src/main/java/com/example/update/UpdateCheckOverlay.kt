package com.example.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.ui.kh.KhEyebrow
import com.example.ui.theme.KhBorder
import com.example.ui.theme.KhDanger
import com.example.ui.theme.KhDangerContainer
import com.example.ui.theme.KhSage
import com.example.ui.theme.KhSilverAccent
import com.example.ui.theme.KhSilverInk
import com.example.ui.theme.KhSurface
import com.example.ui.theme.KhSurfaceElevated
import com.example.ui.theme.KhTextMuted
import com.example.ui.theme.KhTextPrimary
import com.example.ui.theme.KhTextSecondary
import com.example.ui.theme.KhWarning
import com.example.ui.theme.KhWarningContainer
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data class Available(val info: UpdateInfo) : UpdateUiState
    data class Downloading(val info: UpdateInfo, val progress: Float, val doneBytes: Long, val totalBytes: Long) : UpdateUiState
    data class NeedsPermission(val info: UpdateInfo, val apkFile: File) : UpdateUiState
    data class SignatureConflict(
        val info: UpdateInfo,
        val apkFile: File,
        val installedSha1: String,
        val apkSha1: String,
    ) : UpdateUiState
    data class Failed(val info: UpdateInfo, val message: String) : UpdateUiState
}

@Composable
fun AutoUpdateGate(
    manualCheckTrigger: Int = 0,
    onManualCheckResult: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var uiState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }

    fun proceedToInstall(info: UpdateInfo, apkFile: File) {
        when (val check = AppUpdateManager.verifyApkBeforeInstall(context, apkFile)) {
            is ApkVerificationResult.Valid -> {
                if (!AppUpdateManager.canInstallPackages(context)) {
                    uiState = UpdateUiState.NeedsPermission(info, apkFile)
                } else {
                    AppUpdateManager.launchApkInstaller(context, apkFile)
                        .onSuccess { uiState = UpdateUiState.Idle }
                        .onFailure { err ->
                            uiState = UpdateUiState.Failed(
                                info,
                                err.localizedMessage ?: "Não foi possível abrir o instalador do Android.",
                            )
                        }
                }
            }
            is ApkVerificationResult.SignatureConflict -> {
                uiState = UpdateUiState.SignatureConflict(
                    info = info,
                    apkFile = check.file,
                    installedSha1 = check.installedSha1,
                    apkSha1 = check.apkSha1,
                )
            }
            is ApkVerificationResult.Error -> {
                uiState = UpdateUiState.Failed(info, check.message)
            }
        }
    }

    // Automatic check on app startup before user dives into the app
    LaunchedEffect(Unit) {
        AppUpdateManager.cleanupOldApks(context)
        if (!com.example.settings.AppPreferences.get(context).autoCheckUpdates) return@LaunchedEffect
        val info = AppUpdateManager.checkForUpdate(context).getOrNull()
        if (info != null) {
            uiState = UpdateUiState.Available(info)
        }
    }

    // Manual check triggered from Auth screen or Home profile menu
    LaunchedEffect(manualCheckTrigger) {
        if (manualCheckTrigger <= 0) return@LaunchedEffect
        val result = AppUpdateManager.checkForUpdate(context)
        val info = result.getOrNull()
        when {
            info != null -> uiState = UpdateUiState.Available(info)
            result.isFailure -> onManualCheckResult("Sem conexão para verificar atualizações.")
            else -> onManualCheckResult("Você já está na última versão (v${BuildConfig.VERSION_NAME}).")
        }
    }

    // Auto-resume install as soon as user grants "Install unknown apps" permission
    DisposableEffect(lifecycleOwner, uiState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val cur = uiState
                if (cur is UpdateUiState.NeedsPermission && AppUpdateManager.canInstallPackages(context)) {
                    proceedToInstall(cur.info, cur.apkFile)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cur = uiState
    if (cur is UpdateUiState.Idle) return

    val activeInfo = when (cur) {
        is UpdateUiState.Available -> cur.info
        is UpdateUiState.Downloading -> cur.info
        is UpdateUiState.NeedsPermission -> cur.info
        is UpdateUiState.SignatureConflict -> cur.info
        is UpdateUiState.Failed -> cur.info
        UpdateUiState.Idle -> return
    }

    AlertDialog(
        onDismissRequest = {
            if (cur !is UpdateUiState.Downloading) uiState = UpdateUiState.Idle
        },
        containerColor = KhSurfaceElevated,
        icon = {
            Icon(
                imageVector = when (cur) {
                    is UpdateUiState.SignatureConflict, is UpdateUiState.Failed -> Icons.Filled.Warning
                    is UpdateUiState.NeedsPermission -> Icons.Filled.Security
                    else -> Icons.Filled.SystemUpdate
                },
                contentDescription = null,
                tint = when (cur) {
                    is UpdateUiState.SignatureConflict, is UpdateUiState.Failed -> KhDanger
                    is UpdateUiState.NeedsPermission -> KhWarning
                    else -> KhSage
                },
                modifier = Modifier.size(30.dp),
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                KhEyebrow("Atualização disponível")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (cur) {
                        is UpdateUiState.SignatureConflict -> "Assinatura diferente"
                        is UpdateUiState.NeedsPermission -> "Permissão necessária"
                        is UpdateUiState.Downloading -> "Baixando ${activeInfo.tagName}"
                        else -> "KH Engenharia ${activeInfo.tagName}"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = KhTextPrimary,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Versão instalada: v${BuildConfig.VERSION_NAME} → Nova: ${activeInfo.tagName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = KhSage,
                )

                when (cur) {
                    is UpdateUiState.Available -> {
                        if (activeInfo.apkSizeBytes > 0L) {
                            val mb = activeInfo.apkSizeBytes / (1024.0 * 1024.0)
                            Text(
                                text = "Tamanho: ${String.format(Locale.US, "%.1f MB", mb)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = KhTextMuted,
                            )
                        }
                        if (activeInfo.notes.isNotBlank()) {
                            Surface(
                                color = KhSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, KhBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = activeInfo.notes.take(600),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KhTextSecondary,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    is UpdateUiState.Downloading -> {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = KhSage,
                            trackColor = KhSurface,
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                        )
                        val doneMb = downloadedBytes / (1024.0 * 1024.0)
                        val totalMb = totalBytes / (1024.0 * 1024.0)
                        val label = if (totalBytes > 0L) {
                            "${(progress * 100).toInt()}% (${String.format(Locale.US, "%.1f / %.1f MB", doneMb, totalMb)})"
                        } else {
                            "${String.format(Locale.US, "%.1f MB", doneMb)} baixados..."
                        }
                        Text(label, style = MaterialTheme.typography.bodySmall, color = KhTextSecondary)
                    }

                    is UpdateUiState.NeedsPermission -> {
                        Surface(
                            color = KhWarningContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, KhWarning.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = "Para evitar conflito e instalar a atualização automaticamente, ative \"Permitir desta fonte\" nas configurações. Ao voltar, a instalação inicia sozinha.",
                                style = MaterialTheme.typography.bodySmall,
                                color = KhTextPrimary,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    is UpdateUiState.SignatureConflict -> {
                        Surface(
                            color = KhDangerContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, KhDanger.copy(alpha = 0.4f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Este APK foi assinado com uma chave diferente da versão instalada. Instalar por cima causaria erro de conflito.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KhTextPrimary,
                                )
                                Text(
                                    text = "Para nunca mais dar conflito e manter o login Google ativo, salve o secret DEBUG_KEYSTORE_BASE64 no GitHub.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KhDanger,
                                )
                                Text(
                                    text = "Instalado: ${cur.installedSha1.take(23)}…\nNovo APK: ${cur.apkSha1.take(23)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KhTextMuted,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { AppUpdateManager.openInBrowser(context, activeInfo.htmlUrl) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Abrir release no GitHub")
                        }
                    }

                    is UpdateUiState.Failed -> {
                        Surface(
                            color = KhDangerContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, KhDanger.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = cur.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = KhDanger,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    UpdateUiState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            when (cur) {
                is UpdateUiState.Available, is UpdateUiState.Failed -> {
                    Button(
                        onClick = {
                            progress = 0f
                            downloadedBytes = 0L
                            totalBytes = activeInfo.apkSizeBytes
                            uiState = UpdateUiState.Downloading(activeInfo, 0f, 0L, activeInfo.apkSizeBytes)
                            scope.launch {
                                AppUpdateManager.downloadApk(context, activeInfo) { p, d, t ->
                                    progress = p
                                    downloadedBytes = d
                                    totalBytes = t
                                    uiState = UpdateUiState.Downloading(activeInfo, p, d, t)
                                }.onSuccess { apkFile ->
                                    proceedToInstall(activeInfo, apkFile)
                                }.onFailure { err ->
                                    uiState = UpdateUiState.Failed(
                                        activeInfo,
                                        err.localizedMessage ?: "Falha no download da atualização.",
                                    )
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KhSilverAccent,
                            contentColor = KhSilverInk,
                        ),
                        modifier = Modifier.height(48.dp).testTag("update_confirm_button"),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Atualizar agora", fontWeight = FontWeight.Bold)
                    }
                }

                is UpdateUiState.NeedsPermission -> {
                    Button(
                        onClick = { AppUpdateManager.openInstallPermissionSettings(context) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KhSilverAccent,
                            contentColor = KhSilverInk,
                        ),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Ativar permissão", fontWeight = FontWeight.Bold)
                    }
                }

                is UpdateUiState.SignatureConflict -> {
                    Button(
                        onClick = { AppUpdateManager.openUninstallSelf(context) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KhDanger,
                            contentColor = KhTextPrimary,
                        ),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Desinstalar antigo")
                    }
                }

                is UpdateUiState.Downloading -> Unit
                UpdateUiState.Idle -> Unit
            }
        },
        dismissButton = {
            if (cur !is UpdateUiState.Downloading) {
                TextButton(
                    onClick = { uiState = UpdateUiState.Idle },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Depois", color = KhTextSecondary)
                }
            }
        },
    )
}
