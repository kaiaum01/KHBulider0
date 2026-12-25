package com.example.ui.kh

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.R
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.getAppSigningDigest
import com.example.firebase.onGoogleSignInClicked
import com.example.ui.theme.KhBorder
import com.example.ui.theme.KhDanger
import com.example.ui.theme.KhDangerContainer
import com.example.ui.theme.KhObsidianBg
import com.example.ui.theme.KhSage
import com.example.ui.theme.KhSilverAccent
import com.example.ui.theme.KhSilverInk
import com.example.ui.theme.KhSurface
import com.example.ui.theme.KhTextMuted
import com.example.ui.theme.KhTextPrimary
import com.example.ui.theme.KhTextSecondary

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    updateStatusMessage: String? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val appSha1 = remember { getAppSigningDigest(context, "SHA-1") }

    var isBusy by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var shaCopied by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isBusy = false
                onAuthenticated()
            },
            onUnauthenticated = {
                isBusy = false
            },
            scope = scope,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KhObsidianBg),
    ) {
        // Architectural hero background
        Image(
            painter = painterResource(id = R.drawable.kh_hero_banner_1798164275639),
            contentDescription = "Residência contemporânea KH Engenharia",
            contentScale = ContentScale.Crop,
            alpha = 0.42f,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to KhObsidianBg.copy(alpha = 0.45f),
                        0.45f to KhObsidianBg.copy(alpha = 0.78f),
                        1.0f to KhObsidianBg.copy(alpha = 0.98f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KhEyebrow("Painel Profissional")
                KhStatusPill("v${BuildConfig.VERSION_NAME}", tone = KhBadgeTone.SAGE)
            }

            Column(
                modifier = Modifier.widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_kh_engenharia_foreground_1798164259395),
                    contentDescription = "Logotipo KH Engenharia",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(20.dp)),
                )

                KhMetallicWordmark(
                    text = "KH ENGENHARIA",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        letterSpacing = 2.2.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )

                Text(
                    text = "Central integrada de clientes, projetos, obras, contratos, propostas e estúdio 3D KHBuilder sincronizada com o portal oficial.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhTextSecondary,
                    textAlign = TextAlign.Center,
                )

                Surface(
                    color = KhSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, KhBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = KhSage,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Acesso seguro via Google",
                                style = MaterialTheme.typography.labelLarge,
                                color = KhTextPrimary,
                            )
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                color = KhDangerContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, KhDanger.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KhDanger,
                                    )
                                    TextButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(appSha1))
                                            shaCopied = true
                                        },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text(
                                            text = if (shaCopied) "SHA-1 copiado!" else "Copiar SHA-1 deste APK",
                                            color = KhSilverAccent,
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                errorMessage = null
                                isBusy = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isBusy = false
                                        onAuthenticated()
                                    },
                                    onAuthError = { msg ->
                                        isBusy = false
                                        errorMessage = msg
                                    },
                                    onAuthCancelled = {
                                        isBusy = false
                                    },
                                    scope = scope,
                                )
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KhSilverAccent,
                                contentColor = KhSilverInk,
                                disabledContainerColor = KhSilverAccent.copy(alpha = 0.5f),
                                disabledContentColor = KhSilverInk,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("google_sign_in_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = KhSilverInk,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    text = "Entrar com Google",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = onCheckUpdate,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(
                        text = updateStatusMessage ?: "Buscar atualização no GitHub",
                        style = MaterialTheme.typography.labelMedium,
                        color = KhSage,
                    )
                }
                Text(
                    text = "Kaio Henrique · Engenheiro Civil",
                    style = MaterialTheme.typography.labelMedium,
                    color = KhTextPrimary,
                )
                Text(
                    text = "CREA-PR PR-232385/D · Umuarama, PR",
                    style = MaterialTheme.typography.bodySmall,
                    color = KhTextMuted,
                )
            }
        }
    }
}
