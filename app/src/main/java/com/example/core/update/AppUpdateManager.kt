package com.example.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

@Serializable
data class AppUpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String = "",
    val apkUrl: String = "",
    val fileSizeBytes: Long = 0L,
    val sha256Checksum: String = "",
    val expectedPackageName: String = BuildConfig.APPLICATION_ID
)

data class ApkInspectionResult(
    val apkFile: File,
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val fileSizeBytes: Long,
    val fileSha256: String,
    val signingCertSha256: String,
    val installedCertSha256: String,
    val isPackageMatch: Boolean,
    val isVersionUpgrade: Boolean,
    val isSignatureCompatible: Boolean,
    val checksumMatched: Boolean?,
    val summaryMessage: String
) {
    val isReadyForDirectUpdate: Boolean
        get() = isPackageMatch && isVersionUpgrade && isSignatureCompatible && (checksumMatched != false)
}

sealed interface UpdateCheckResult {
    data object NoSourceConfigured : UpdateCheckResult
    data class UpToDate(val currentVersionName: String, val currentVersionCode: Int) : UpdateCheckResult
    data class Available(val manifest: AppUpdateManifest) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object AppUpdateManager {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    const val AUTO_CHECK_INTERVAL_MILLIS = 24L * 60L * 60L * 1000L

    fun shouldRunAutoCheck(settings: UpdateSettings, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!settings.autoCheckEnabled) return false
        if (settings.manifestUrl.isBlank()) return false
        return (nowMillis - settings.lastCheckEpochMillis) >= AUTO_CHECK_INTERVAL_MILLIS
    }

    fun parseManifest(rawJson: String): AppUpdateManifest =
        json.decodeFromString(AppUpdateManifest.serializer(), rawJson)

    fun isUpdateAvailable(manifest: AppUpdateManifest, currentVersionCode: Int = BuildConfig.VERSION_CODE): Boolean {
        return manifest.expectedPackageName == BuildConfig.APPLICATION_ID &&
            manifest.versionCode > currentVersionCode
    }

    fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            var read = input.read(buf)
            while (read > 0) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyPureCompatibility(
        installedPackage: String,
        installedVersionCode: Long,
        installedSigSha256: String,
        candidatePackage: String,
        candidateVersionCode: Long,
        candidateSigSha256: String,
        expectedSha256: String? = null,
        actualFileSha256: String? = null
    ): Pair<Boolean, String> {
        if (candidatePackage != installedPackage) {
            return false to "Identifiant incompatible ($candidatePackage != $installedPackage)."
        }
        if (candidateVersionCode < installedVersionCode) {
            return false to "Version inférieure (build $candidateVersionCode < build $installedVersionCode) : rétrogradation bloquée par Android."
        }
        if (installedSigSha256.isNotBlank() &&
            !candidateSigSha256.equals(installedSigSha256, ignoreCase = true)
        ) {
            return false to "Signature cryptographique incompatible ! Installer cet APK nécessiterait une désinstallation avec perte des données."
        }
        if (!expectedSha256.isNullOrBlank() &&
            !expectedSha256.equals(actualFileSha256, ignoreCase = true)
        ) {
            return false to "Contrôle d'intégrité SHA-256 échoué : le fichier téléchargé est corrompu ou modifié."
        }
        if (candidateVersionCode == installedVersionCode) {
            return true to "Version identique (build $candidateVersionCode) avec signature compatible."
        }
        return true to "APK vérifié et 100 % compatible pour mise à jour directe sans perte de données."
    }

    fun checkForUpdateOnline(
        manifestUrl: String,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): UpdateCheckResult {
        val cleanUrl = manifestUrl.trim()
        if (cleanUrl.isBlank()) return UpdateCheckResult.NoSourceConfigured
        if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
            return UpdateCheckResult.Error("L'URL de mise à jour doit impérativement utiliser HTTPS pour garantir l'intégrité.")
        }

        return try {
            val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return UpdateCheckResult.Error("Le serveur de mise à jour a répondu avec le code HTTP $code.")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val manifest = parseManifest(body)
            if (isUpdateAvailable(manifest, currentVersionCode)) {
                UpdateCheckResult.Available(manifest)
            } else {
                UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME, currentVersionCode)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("Vérification en ligne impossible : ${e.message ?: "erreur réseau"}")
        }
    }

    fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): File {
        require(apkUrl.startsWith("https://", ignoreCase = true)) {
            "Le téléchargement d'APK nécessite une URL HTTPS."
        }
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "tangary_update_downloaded.apk")
        if (targetFile.exists()) targetFile.delete()

        val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            throw IllegalStateException("Échec du téléchargement (HTTP $code).")
        }
        val totalBytes = conn.contentLengthLong
        var downloaded = 0L
        conn.inputStream.use { input ->
            FileOutputStream(targetFile).use { output ->
                val buffer = ByteArray(8192)
                var read = input.read(buffer)
                while (read > 0) {
                    output.write(buffer, 0, read)
                    downloaded += read
                    if (totalBytes > 0L) {
                        onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                    }
                    read = input.read(buffer)
                }
                output.flush()
            }
        }
        onProgress(1f)
        return targetFile
    }

    fun copyLocalApkToCache(context: Context, sourceUri: Uri): File {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "tangary_local_candidate.apk")
        if (targetFile.exists()) targetFile.delete()
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(targetFile).use { output ->
                input.copyTo(output)
                output.flush()
            }
        } ?: throw IllegalStateException("Impossible de lire le fichier APK sélectionné.")
        return targetFile
    }

    fun getInstalledSigningCertSha256(context: Context): String {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
            extractFirstSigningCertSha256(info)
        } catch (_: Exception) {
            ""
        }
    }

    fun inspectApkFile(
        context: Context,
        apkFile: File,
        expectedSha256: String? = null
    ): ApkInspectionResult {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: throw IllegalArgumentException("Le fichier sélectionné n'est pas un paquet APK Android valide.")

        val candidatePkg = archiveInfo.packageName ?: ""
        val candidateVerCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        val candidateVerName = archiveInfo.versionName ?: "?"
        val fileSha = computeSha256Hex(apkFile)
        val candidateCertSha = extractFirstSigningCertSha256(archiveInfo)
        val installedCertSha = getInstalledSigningCertSha256(context)
        val installedVerCode = BuildConfig.VERSION_CODE.toLong()

        val (ok, message) = verifyPureCompatibility(
            installedPackage = context.packageName,
            installedVersionCode = installedVerCode,
            installedSigSha256 = installedCertSha,
            candidatePackage = candidatePkg,
            candidateVersionCode = candidateVerCode,
            candidateSigSha256 = candidateCertSha,
            expectedSha256 = expectedSha256,
            actualFileSha256 = fileSha
        )

        return ApkInspectionResult(
            apkFile = apkFile,
            packageName = candidatePkg,
            versionCode = candidateVerCode,
            versionName = candidateVerName,
            fileSizeBytes = apkFile.length(),
            fileSha256 = fileSha,
            signingCertSha256 = candidateCertSha,
            installedCertSha256 = installedCertSha,
            isPackageMatch = candidatePkg == context.packageName,
            isVersionUpgrade = candidateVerCode >= installedVerCode,
            isSignatureCompatible = installedCertSha.isBlank() || candidateCertSha.equals(installedCertSha, ignoreCase = true),
            checksumMatched = expectedSha256?.takeIf { it.isNotBlank() }?.equals(fileSha, ignoreCase = true),
            summaryMessage = message
        )
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun buildPackageInstallerIntent(context: Context, apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_RETURN_RESULT, true)
        }
    }

    private fun extractFirstSigningCertSha256(info: PackageInfo): String {
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            val signers = signingInfo?.apkContentsSigners ?: signingInfo?.signingCertificateHistory
            signers?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
        if (certBytes == null) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }
}
