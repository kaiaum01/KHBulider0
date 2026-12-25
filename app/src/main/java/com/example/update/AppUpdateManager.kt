package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.firebase.getAppSigningDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
)

sealed interface ApkVerificationResult {
    data class Valid(val file: File) : ApkVerificationResult
    data class SignatureConflict(
        val file: File,
        val installedSha1: String,
        val apkSha1: String,
    ) : ApkVerificationResult
    data class Error(val message: String) : ApkVerificationResult
}

object AppUpdateManager {

    private fun updatesDir(context: Context): File =
        File(context.cacheDir, "updates").apply { mkdirs() }

    /**
     * Deletes leftover downloaded APKs once the app starts on a fresh version.
     */
    fun cleanupOldApks(context: Context) {
        runCatching {
            updatesDir(context).listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))) {
                    if (System.currentTimeMillis() - file.lastModified() > 24L * 60L * 60L * 1000L) {
                        file.delete()
                    }
                }
            }
        }
    }

    /**
     * Compares semver-like strings safely ("v2.0.1" > "2.0.0", "2.1" > "2.0.9").
     */
    fun isRemoteVersionNewer(remoteRaw: String, installedRaw: String): Boolean {
        val remoteParts = extractNumericParts(remoteRaw)
        val localParts = extractNumericParts(installedRaw)
        if (remoteParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    private fun extractNumericParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        val core = cleaned.substringBefore('-').substringBefore('+')
        return core.split('.').mapNotNull { it.trim().toIntOrNull() }
    }

    /**
     * Fetches the latest GitHub Release for BuildConfig.GITHUB_REPO.
     * Returns null silently when offline, rate-limited, or already up to date.
     */
    suspend fun checkForUpdate(
        context: Context,
        installedVersion: String = BuildConfig.VERSION_NAME,
    ): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val repo = BuildConfig.GITHUB_REPO.trim()
            if (repo.isBlank()) return@runCatching null

            val latestJson = fetchJson("https://api.github.com/repos/$repo/releases/latest")
                ?.let { JSONObject(it) }
                ?: fetchJson("https://api.github.com/repos/$repo/releases?per_page=1")
                    ?.let { raw ->
                        val arr = JSONArray(raw)
                        if (arr.length() > 0) arr.getJSONObject(0) else null
                    }
                ?: return@runCatching null

            val tagName = latestJson.optString("tag_name").trim()
            val releaseName = latestJson.optString("name").ifBlank { tagName }
            val notes = latestJson.optString("body").trim()
            val htmlUrl = latestJson.optString("html_url").ifBlank { "https://github.com/$repo/releases" }

            if (!isRemoteVersionNewer(tagName, installedVersion)) {
                return@runCatching null
            }

            val assets = latestJson.optJSONArray("assets") ?: JSONArray()
            var bestAsset: JSONObject? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    bestAsset = asset
                    if (name.contains("KH", ignoreCase = true)) break
                }
            }
            val apkAsset = bestAsset ?: return@runCatching null
            val apkUrl = apkAsset.optString("browser_download_url")
            if (apkUrl.isBlank()) return@runCatching null

            UpdateInfo(
                tagName = tagName,
                versionName = tagName.removePrefix("v").removePrefix("V"),
                releaseName = releaseName,
                notes = notes,
                apkUrl = apkUrl,
                apkName = apkAsset.optString("name").ifBlank { "KH-Engenharia-$tagName.apk" },
                apkSizeBytes = apkAsset.optLong("size", 0L),
                htmlUrl = htmlUrl,
            )
        }
    }

    private fun fetchJson(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "KH-Engenharia-Android/${BuildConfig.VERSION_NAME}")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Streams the APK into cacheDir/updates/ safely and checks ZIP magic bytes + size.
     */
    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = updatesDir(context)
            // Remove older APKs to keep storage clean
            dir.listFiles()?.forEach { it.delete() }

            val safeName = info.apkName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").ifBlank { "update.apk" }
            val partFile = File(dir, "$safeName.part")
            val finalFile = File(dir, safeName)

            val conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 60000
                setRequestProperty("User-Agent", "KH-Engenharia-Android/${BuildConfig.VERSION_NAME}")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    error("Falha ao baixar APK (HTTP ${conn.responseCode}).")
                }
                val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: info.apkSizeBytes
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)
                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            val p = if (contentLength > 0L) (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f) else 0f
                            onProgress(p, downloaded, contentLength)
                        }
                        output.flush()
                    }
                }
            } finally {
                conn.disconnect()
            }

            if (partFile.length() < 100_000L) {
                partFile.delete()
                error("Arquivo baixado está incompleto ou inválido.")
            }

            // Verify APK ZIP magic header ("PK")
            val isZip = FileInputStream(partFile).use { s ->
                val b0 = s.read()
                val b1 = s.read()
                b0 == 0x50 && b1 == 0x4B
            }
            if (!isZip) {
                partFile.delete()
                error("O download não é um APK válido.")
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            finalFile
        }
    }

    /**
     * Prevents Android's cryptic "App not installed / package conflict" error by validating
     * package name, versionCode monotonicity, and signing certificate match BEFORE launch.
     */
    fun verifyApkBeforeInstall(context: Context, apkFile: File): ApkVerificationResult {
        return try {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                ?: return ApkVerificationResult.Error("Não foi possível ler os dados do APK baixado.")

            if (archiveInfo.packageName != context.packageName) {
                return ApkVerificationResult.Error("O APK pertence a outro pacote (${archiveInfo.packageName}).")
            }

            val remoteVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archiveInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                archiveInfo.versionCode.toLong()
            }
            val localPkg = pm.getPackageInfo(context.packageName, 0)
            val localVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                localPkg.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                localPkg.versionCode.toLong()
            }

            if (remoteVersionCode < localVersionCode) {
                return ApkVerificationResult.Error(
                    "Versão do APK (build $remoteVersionCode) é menor que a instalada (build $localVersionCode). Publique uma nova release com versionCode maior.",
                )
            }

            val installedSha256 = getAppSigningDigest(context, "SHA-256")
            val apkSigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val si = archiveInfo.signingInfo
                val sig = if (si?.hasMultipleSigners() == true) si.apkContentsSigners.firstOrNull() else si?.signingCertificateHistory?.firstOrNull()
                sig?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                archiveInfo.signatures?.firstOrNull()?.toByteArray()
            }
            val apkSha256 = apkSigBytes?.let { bytes ->
                MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(":") { "%02X".format(it) }
            } ?: "Indisponível"

            if (installedSha256 != "Indisponível" && apkSha256 != "Indisponível" && installedSha256 != apkSha256) {
                val apkSha1 = apkSigBytes?.let { bytes ->
                    MessageDigest.getInstance("SHA-1").digest(bytes).joinToString(":") { "%02X".format(it) }
                } ?: "Indisponível"
                return ApkVerificationResult.SignatureConflict(
                    file = apkFile,
                    installedSha1 = getAppSigningDigest(context, "SHA-1"),
                    apkSha1 = apkSha1,
                )
            }

            ApkVerificationResult.Valid(apkFile)
        } catch (e: Exception) {
            ApkVerificationResult.Error(e.localizedMessage ?: "Erro ao validar o APK.")
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openUninstallSelf(context: Context) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openInBrowser(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
