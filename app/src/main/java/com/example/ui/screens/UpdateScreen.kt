package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.date.TangaryDateUtil
import com.example.core.update.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun UpdateScreen(
    state: TangaryUiState,
    onSaveManifestUrl: (String) -> Unit,
    onSetAutoCheck: (Boolean) -> Unit,
    onRecordCheckResult: (Int, String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val installedCert = remember(context) { AppUpdateManager.getInstalledSigningCertSha256(context) }
    var manifestUrlInput by remember(state.updateSettings.manifestUrl) {
        mutableStateOf(state.updateSettings.manifestUrl)
    }
    var isChecking by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var checkMessage by remember { mutableStateOf<String?>(null) }
    var checkIsError by remember { mutableStateOf(false) }
    var availableManifest by remember { mutableStateOf<AppUpdateManifest?>(null) }
    var inspectedApk by remember { mutableStateOf<ApkInspectionResult?>(null) }
    var installStatusMessage by remember { mutableStateOf<String?>(null) }

    val installerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        installStatusMessage = when (result.resultCode) {
            Activity.RESULT_OK -> "Installation demandée avec succès au gestionnaire Android."
            Activity.RESULT_CANCELED -> "Installation annulée par l'utilisateur."
            else -> "Le programme d'installation Android s'est fermé (code ${result.resultCode}). Vérifiez la signature ou l'espace disque."
        }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val candidate = inspectedApk
        if (candidate != null && candidate.isReadyForDirectUpdate && AppUpdateManager.canRequestPackageInstalls(context)) {
            installerLauncher.launch(AppUpdateManager.buildPackageInstallerIntent(context, candidate.apkFile))
        }
    }

    val pickLocalApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isChecking = true
                checkIsError = false
                try {
                    val result = withContext(Dispatchers.IO) {
                        val file = AppUpdateManager.copyLocalApkToCache(context, uri)
                        AppUpdateManager.inspectApkFile(context, file)
                    }
                    inspectedApk = result
                    checkMessage = result.summaryMessage
                    checkIsError = !result.isReadyForDirectUpdate
                } catch (e: Exception) {
                    inspectedApk = null
                    checkMessage = e.message ?: "Impossible d'analyser cet APK."
                    checkIsError = true
                } finally {
                    isChecking = false
                }
            }
        }
    }

    fun triggerOnlineCheck() {
        val url = manifestUrlInput.trim()
        onSaveManifestUrl(url)
        if (url.isBlank()) {
            availableManifest = null
            checkIsError = false
            checkMessage = "Aucune source de mise à jour en ligne n'est configurée. La vérification en ligne est indisponible ; utilisez la vérification manuelle d'un fichier APK local ci-dessous."
            return
        }
        scope.launch {
            isChecking = true
            checkIsError = false
            val res = withContext(Dispatchers.IO) {
                AppUpdateManager.checkForUpdateOnline(url, BuildConfig.VERSION_CODE)
            }
            isChecking = false
            when (res) {
                is UpdateCheckResult.NoSourceConfigured -> {
                    checkMessage = "Aucune source de mise à jour configurée. Utilisez la sélection locale d'un APK."
                }
                is UpdateCheckResult.UpToDate -> {
                    availableManifest = null
                    onRecordCheckResult(res.currentVersionCode, res.currentVersionName, "")
                    checkMessage = "Votre application est déjà à jour (Version ${res.currentVersionName} • build ${res.currentVersionCode})."
                }
                is UpdateCheckResult.Available -> {
                    availableManifest = res.manifest
                    onRecordCheckResult(res.manifest.versionCode, res.manifest.versionName, res.manifest.releaseNotes)
                    checkMessage = "Nouvelle version disponible : ${res.manifest.versionName} (build ${res.manifest.versionCode})."
                }
                is UpdateCheckResult.Error -> {
                    availableManifest = null
                    checkIsError = true
                    checkMessage = res.message
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                }
                Text("Mises à jour de l'application", style = MaterialTheme.typography.titleLarge)
            }
        }

        // Version installée & Signature actuelle
        item {
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MidnightBlue800)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = Gold400)
                        Text("Version installée : ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
                    }
                    Text("Identifiant : ${BuildConfig.APPLICATION_ID}", style = MaterialTheme.typography.bodySmall, color = Emerald100)
                    if (installedCert.isNotBlank()) {
                        Text(
                            "Signature SHA-256 : ${installedCert.take(29)}…",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftGray200
                        )
                    }
                    if (state.updateSettings.lastCheckEpochMillis > 0L) {
                        Text(
                            "Dernière vérification : ${TangaryDateUtil.formatTimestamp(state.updateSettings.lastCheckEpochMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400
                        )
                    }
                }
            }
        }

        // Source configurable & Vérification en ligne
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Vérification en ligne (source configurable)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = manifestUrlInput,
                        onValueChange = { manifestUrlInput = it },
                        label = { Text("URL HTTPS du manifeste JSON (optionnel)") },
                        placeholder = { Text("https://exemple.org/tangary-update.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("update_manifest_url_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Vérification automatique à l'ouverture (si URL configurée)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(
                            checked = state.updateSettings.autoCheckEnabled,
                            onCheckedChange = onSetAutoCheck
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { triggerOnlineCheck() },
                            enabled = !isChecking && !isDownloading,
                            modifier = Modifier.weight(1f).testTag("check_updates_button")
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isChecking) "Vérification..." else "Vérifier les mises à jour")
                        }
                    }
                }
            }
        }

        // Vérification manuelle locale (100% hors ligne)
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mise à jour manuelle depuis un fichier APK local", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Sélectionnez un fichier .apk depuis votre téléphone, carte SD ou clé USB OTG. L'application vérifiera automatiquement l'identifiant, la version et la signature avant de lancer l'installeur officiel Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = {
                            pickLocalApkLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                        },
                        enabled = !isChecking && !isDownloading,
                        modifier = Modifier.fillMaxWidth().testTag("pick_local_apk_button")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Choisir et vérifier un APK local")
                    }
                }
            }
        }

        // Résultat vérification / erreur
        if (!checkMessage.isNullOrBlank()) {
            item {
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = if (checkIsError) SemanticError.copy(alpha = 0.08f) else Emerald50
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (checkIsError) Icons.Default.Warning else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (checkIsError) SemanticError else Emerald600
                        )
                        Text(checkMessage ?: "", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Manifest disponible -> téléchargement
        val avail = availableManifest
        if (avail != null) {
            item {
                ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Nouvelle version ${avail.versionName} (build ${avail.versionCode})", style = MaterialTheme.typography.titleMedium, color = Emerald700, fontWeight = FontWeight.Bold)
                        if (avail.fileSizeBytes > 0L) {
                            Text("Taille estimée : ${(avail.fileSizeBytes / (1024L * 1024L)).coerceAtLeast(1L)} Mo", style = MaterialTheme.typography.labelSmall)
                        }
                        if (avail.releaseNotes.isNotBlank()) {
                            Text(avail.releaseNotes, style = MaterialTheme.typography.bodySmall)
                        }
                        if (isDownloading) {
                            LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth())
                        }
                        Button(
                            onClick = {
                                if (avail.apkUrl.isBlank()) {
                                    checkIsError = true
                                    checkMessage = "Aucune URL de téléchargement APK spécifiée dans le manifeste."
                                    return@Button
                                }
                                scope.launch {
                                    isDownloading = true
                                    downloadProgress = 0f
                                    try {
                                        val result = withContext(Dispatchers.IO) {
                                            val downloadedFile = AppUpdateManager.downloadApk(context, avail.apkUrl) { p ->
                                                downloadProgress = p
                                            }
                                            AppUpdateManager.inspectApkFile(context, downloadedFile, avail.sha256Checksum)
                                        }
                                        inspectedApk = result
                                        checkMessage = result.summaryMessage
                                        checkIsError = !result.isReadyForDirectUpdate
                                    } catch (e: Exception) {
                                        checkIsError = true
                                        checkMessage = e.message ?: "Échec du téléchargement."
                                    } finally {
                                        isDownloading = false
                                    }
                                }
                            },
                            enabled = !isDownloading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isDownloading) "Téléchargement..." else "Télécharger et vérifier l'APK")
                        }
                    }
                }
            }
        }

        // Fiche de compatibilité APK & lancement Package Installer officiel Android
        val candidate = inspectedApk
        if (candidate != null) {
            item {
                ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Rapport de compatibilité de l'APK", style = MaterialTheme.typography.titleMedium)
                        Text("Paquet : ${candidate.packageName} (${if (candidate.isPackageMatch) "OK" else "INCOMPATIBLE"})", style = MaterialTheme.typography.bodySmall)
                        Text("Version : ${candidate.versionName} (build ${candidate.versionCode}) • ${if (candidate.isVersionUpgrade) "Compatible" else "Rétrogradation bloquée"}", style = MaterialTheme.typography.bodySmall)
                        Text("Signature : ${if (candidate.isSignatureCompatible) "Certificat identique (données préservées)" else "SIGNATURE DIFFÉRENTE — BLOQUÉE"}", style = MaterialTheme.typography.bodySmall, color = if (candidate.isSignatureCompatible) Emerald700 else SemanticError)
                        Text("Taille : ${(candidate.fileSizeBytes / 1024L)} Ko • SHA-256 : ${candidate.fileSha256.take(18)}…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = {
                                if (!AppUpdateManager.canRequestPackageInstalls(context)) {
                                    unknownSourcesLauncher.launch(AppUpdateManager.buildUnknownSourcesSettingsIntent(context))
                                } else {
                                    installerLauncher.launch(AppUpdateManager.buildPackageInstallerIntent(context, candidate.apkFile))
                                }
                            },
                            enabled = candidate.isReadyForDirectUpdate,
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = PureWhite),
                            modifier = Modifier.fillMaxWidth().testTag("launch_package_installer_button")
                        ) {
                            Icon(Icons.Default.InstallMobile, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (AppUpdateManager.canRequestPackageInstalls(context)) "Installer la mise à jour (Android Installer)"
                                else "Autoriser l'installation & Continuer"
                            )
                        }
                    }
                }
            }
        }

        if (!installStatusMessage.isNullOrBlank()) {
            item {
                ElevatedCard(shape = RoundedCornerShape(14.dp)) {
                    Text(
                        text = installStatusMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}
