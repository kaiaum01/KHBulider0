package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun getAppSigningDigest(context: Context, algorithm: String = "SHA-1"): String {
    return runCatching {
        val pm = context.packageManager
        val pkgName = context.packageName
        val rawBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            val sig = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners.firstOrNull()
            } else {
                signingInfo?.signingCertificateHistory?.firstOrNull()
            }
            sig?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
        val bytes = rawBytes ?: return "Indisponível"
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrDefault("Indisponível")
}

private suspend fun exchangeGoogleCredential(
    activity: Activity,
    credentialManager: CredentialManager,
    request: GetCredentialRequest,
) {
    val cred = credentialManager.getCredential(activity, request).credential
    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
    } else {
        error("Credencial Google inesperada (${cred.type}).")
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            exchangeGoogleCredential(activity, credentialManager, request)
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Não foi possível iniciar o login Google sem contexto de tela.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Configuração Google Sign-In ausente (default_web_client_id).")
        return
    }

    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId = clientId).build())
        .build()

    scope.launch {
        try {
            exchangeGoogleCredential(activity, credentialManager, primaryRequest)
            onAuthSuccess()
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (firstError: Exception) {
            Log.w("Auth", "Primary Google Sign-In failed, trying fallback", firstError)
            // Fallback for devices (e.g. HyperOS/MIUI) where Sign-In sheet fails transiently
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(
                    GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build(),
                )
                .build()
            try {
                exchangeGoogleCredential(activity, credentialManager, fallbackRequest)
                onAuthSuccess()
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Fallback Google Sign-In cancelled: ${e.message}", e)
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (fallbackError: Exception) {
                Log.e("Auth", "Google Sign-In failed on both attempts", fallbackError)
                val sha1 = getAppSigningDigest(context, "SHA-1")
                val detail = fallbackError.localizedMessage ?: firstError.localizedMessage ?: fallbackError.javaClass.simpleName
                val friendly = when {
                    fallbackError is NoCredentialException || firstError is NoCredentialException ->
                        "Nenhuma conta Google retornou credencial. Verifique se há conta Google no aparelho e se este SHA-1 está cadastrado no Firebase:\n$sha1"
                    detail.contains("28444") || detail.contains("DEVELOPER_ERROR") || detail.contains("10") ->
                        "Assinatura do APK não autorizada no Firebase (SHA-1 diferente). Cadastre no Firebase Console ou assine o build com a keystore oficial.\nSHA-1 deste APK: $sha1"
                    detail.contains("network", ignoreCase = true) ->
                        "Sem conexão com o Google. Verifique sua internet e tente novamente."
                    else ->
                        "Falha no login Google: $detail\nSHA-1 deste APK: $sha1"
                }
                onAuthError(friendly)
            }
        }
    }
}

fun signOutFromKh(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
