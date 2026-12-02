package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.activation.ActivationSource
import com.example.core.activation.AndroidKeyStoreDeviceKeyProvider
import com.example.core.date.TangaryDateUtil
import com.example.data.local.DatabaseSafetyBackup
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState
import java.io.File

@Composable
fun SettingsSecurityScreen(
    state: TangaryUiState,
    onUpdateOwner: (String, String, String, String) -> Unit,
    onSetupNewPin: (String) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSetAutoLockSeconds: (Int) -> Unit,
    onSetThemeMode: (String) -> Unit,
    onCreateLocalBackup: (String) -> Unit,
    onExportBackupUri: (Uri, String) -> Unit,
    onRestoreBackupUri: (Uri, String) -> Unit,
    onRestoreLocalBackup: (File, String) -> Unit,
    onVerifyLocalBackup: (File, String) -> Unit = { _, _ -> },
    onVerifyBackupUri: (Uri, String) -> Unit = { _, _ -> },
    listLocalBackups: () -> List<File>,
    onTriggerNotificationTest: () -> Unit,
    onOpenUpdates: () -> Unit = {},
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var ownerName by remember(state.owner) { mutableStateOf(state.owner?.fullName ?: "Administrateur Principal") }
    var ownerEmail by remember(state.owner) { mutableStateOf(state.owner?.email ?: "") }
    var ownerPhone by remember(state.owner) { mutableStateOf(state.owner?.phone ?: "") }

    var showChangePinDialog by remember { mutableStateOf(false) }
    var showBackupPassDialog by remember { mutableStateOf(false) }
    var backupActionMode by remember { mutableStateOf("LOCAL") } // LOCAL, EXPORT_URI, RESTORE_URI, RESTORE_LOCAL, VERIFY_URI, VERIFY_LOCAL
    var pendingLocalBackupFile by remember { mutableStateOf<File?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var passphrase by remember { mutableStateOf("") }
    var localBackups by remember { mutableStateOf(listLocalBackups()) }
    val safetyBackupsCount = remember(context) { DatabaseSafetyBackup.listSafetyBackups(context).size }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onTriggerNotificationTest()
    }

    val createBackupDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && passphrase.length >= 4) {
            onExportBackupUri(uri, passphrase)
            passphrase = ""
        }
    }

    val openBackupDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            backupActionMode = "RESTORE_URI"
            showBackupPassDialog = true
        }
    }

    val verifyBackupDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            backupActionMode = "VERIFY_URI"
            showBackupPassDialog = true
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Paramètres, Sécurité & Sauvegarde", style = MaterialTheme.typography.headlineSmall)
        }

        // Mises à jour de l'application & À propos
        item {
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MidnightBlue800)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mises à jour de l'application", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            Text("Vérifier une mise à jour en ligne ou un APK local", style = MaterialTheme.typography.bodySmall, color = Emerald100)
                        }
                        Button(
                            onClick = onOpenUpdates,
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = PureWhite)
                        ) {
                            Text("Vérifier")
                        }
                    }
                    HorizontalDivider(color = MidnightBlue600)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("À propos de TANGARY GESTION.PRO", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            Text("Développeur, mentions légales, confidentialité et guide", style = MaterialTheme.typography.bodySmall, color = Emerald100)
                        }
                        Button(
                            onClick = onOpenAbout,
                            colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = MidnightBlue900)
                        ) {
                            Text("Ouvrir")
                        }
                    }
                }
            }
        }

        // Propriétaire Unique
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Propriétaire Unique (Administrateur)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Nom du propriétaire") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ownerEmail, onValueChange = { ownerEmail = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ownerPhone, onValueChange = { ownerPhone = it }, label = { Text("Téléphone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onUpdateOwner(ownerName, "Propriétaire Unique", ownerEmail, ownerPhone) },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("Enregistrer le profil") }
                }
            }
        }

        // Sécurité & Verrouillage
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sécurité & Accès", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Déverrouillage biométrique", style = MaterialTheme.typography.bodyMedium)
                            Text("Empreinte digitale / reconnaissance biométrique", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.securitySettings.biometricEnabled,
                            onCheckedChange = onToggleBiometric
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Verrouillage automatique", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "Imm.", 60 to "1 min", 300 to "5 min").forEach { (sec, label) ->
                                FilterChip(
                                    selected = state.securitySettings.autoLockSeconds == sec,
                                    onClick = { onSetAutoLockSeconds(sec) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OutlinedButton(onClick = { showChangePinDialog = true }) {
                            Icon(Icons.Default.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Modifier le PIN")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = state.securitySettings.darkThemeOverride == false, onClick = { onSetThemeMode("LIGHT") }, label = { Text("Clair") })
                            FilterChip(selected = state.securitySettings.darkThemeOverride == true, onClick = { onSetThemeMode("DARK") }, label = { Text("Sombre") })
                        }
                    }
                }
            }
        }

        // Statut de licence & liaison téléphone (lecture seule)
        item {
            val act = state.activationState
            val sourceLabel = when (act.activationSource) {
                ActivationSource.OWNER_LICENSE -> "Activée par clé signée du propriétaire (Permanente)"
                ActivationSource.LEGACY_V4_MIGRATION -> "Licence permanente de transition (Installation v1.2)"
                ActivationSource.NONE -> "Non activée"
            }
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Emerald600)
                        Text("Licence & Liaison Matérielle", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Statut : $sourceLabel", style = MaterialTheme.typography.bodySmall, color = Emerald600, fontWeight = FontWeight.SemiBold)
                    if (act.installId.isNotBlank()) {
                        Text(
                            "ID d'installation : ${act.installId}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                    }
                    if (act.deviceFingerprint.isNotBlank()) {
                        Text(
                            "Empreinte téléphone : ${AndroidKeyStoreDeviceKeyProvider.shortFingerprintDisplay(act.deviceFingerprint)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "Un seul appareil par licence • Fonctionnement 100 % hors ligne",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Notifications locales hors ligne
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Rappels & Notifications locales", style = MaterialTheme.typography.titleMedium)
                        Text("Fonctionnent à 100 % sans Internet via WorkManager", style = MaterialTheme.typography.bodySmall)
                    }
                    FilledTonalButton(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onTriggerNotificationTest()
                        }
                    }) {
                        Text("Tester")
                    }
                }
            }
        }

        // Sauvegarde chiffrée & Restauration
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sauvegarde & Restauration Chiffrée (AES-256-GCM)", style = MaterialTheme.typography.titleMedium)
                    if (state.securitySettings.lastBackupEpochMillis > 0L) {
                        Text(
                            "Dernière sauvegarde : ${TangaryDateUtil.formatTimestamp(state.securitySettings.lastBackupEpochMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald600
                        )
                    }
                    if (safetyBackupsCount > 0) {
                        Text(
                            "Sauvegardes automatiques pré-mise à jour : $safetyBackupsCount copie(s) SQLite conservée(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MidnightBlue600
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                backupActionMode = "LOCAL"
                                showBackupPassDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Sauvegarde locale") }
                        OutlinedButton(
                            onClick = {
                                backupActionMode = "EXPORT_URI"
                                showBackupPassDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Exporter (.tangary)") }
                    }
                    OutlinedButton(
                        onClick = { openBackupDocLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restaurer depuis un fichier .tangary")
                    }
                    OutlinedButton(
                        onClick = { verifyBackupDocLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Vérifier l'intégrité d'un fichier .tangary")
                    }

                    if (localBackups.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Archives locales (${localBackups.size})", style = MaterialTheme.typography.labelLarge)
                        localBackups.take(3).forEach { file ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(file.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Row {
                                    TextButton(onClick = {
                                        pendingLocalBackupFile = file
                                        backupActionMode = "VERIFY_LOCAL"
                                        showBackupPassDialog = true
                                    }) { Text("Vérifier") }
                                    TextButton(onClick = {
                                        pendingLocalBackupFile = file
                                        backupActionMode = "RESTORE_LOCAL"
                                        showBackupPassDialog = true
                                    }) { Text("Restaurer") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Journal d'audit des modifications
        item {
            Text("Historique des modifications (${state.auditLogs.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(state.auditLogs.take(15), key = { it.id }) { log ->
            OutlinedCard(shape = RoundedCornerShape(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${log.actionType} • ${log.entityName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(log.summary, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        TangaryDateUtil.formatTimestamp(log.timestampMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showChangePinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text("Modifier le code PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("Nouveau PIN (4 à 6 chiffres)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPin.length >= 4) {
                        onSetupNewPin(newPin)
                        showChangePinDialog = false
                    }
                }) { Text("Valider") }
            },
            dismissButton = { TextButton(onClick = { showChangePinDialog = false }) { Text("Annuler") } }
        )
    }

    if (showBackupPassDialog) {
        AlertDialog(
            onDismissRequest = { showBackupPassDialog = false },
            title = {
                Text(
                    when {
                        backupActionMode.startsWith("RESTORE") -> "Déchiffrer la sauvegarde"
                        backupActionMode.startsWith("VERIFY") -> "Vérifier l'archive chiffrée"
                        else -> "Mot de passe de chiffrement"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Utilisé pour chiffrer/déchiffrer l'archive en AES-256-GCM (minimum 4 caractères).", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Mot de passe *") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (passphrase.length >= 4) {
                        showBackupPassDialog = false
                        when (backupActionMode) {
                            "LOCAL" -> {
                                onCreateLocalBackup(passphrase)
                                passphrase = ""
                                localBackups = listLocalBackups()
                            }
                            "EXPORT_URI" -> {
                                createBackupDocLauncher.launch("tangary_sauvegarde_${System.currentTimeMillis()}.tangary")
                            }
                            "RESTORE_URI" -> {
                                pendingRestoreUri?.let { onRestoreBackupUri(it, passphrase) }
                                passphrase = ""
                            }
                            "RESTORE_LOCAL" -> {
                                pendingLocalBackupFile?.let { onRestoreLocalBackup(it, passphrase) }
                                passphrase = ""
                            }
                            "VERIFY_URI" -> {
                                pendingRestoreUri?.let { onVerifyBackupUri(it, passphrase) }
                                passphrase = ""
                            }
                            "VERIFY_LOCAL" -> {
                                pendingLocalBackupFile?.let { onVerifyLocalBackup(it, passphrase) }
                                passphrase = ""
                            }
                        }
                    }
                }) { Text("Confirmer") }
            },
            dismissButton = { TextButton(onClick = { showBackupPassDialog = false; passphrase = "" }) { Text("Annuler") } }
        )
    }
}
