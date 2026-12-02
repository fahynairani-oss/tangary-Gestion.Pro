package com.example.core.export

import android.content.Context
import android.net.Uri
import com.example.core.security.SecurityManager
import com.example.data.local.TangaryDatabase
import com.example.data.local.dao.FullBackupSnapshot
import com.example.data.local.entity.AuditLogEntity
import kotlinx.serialization.json.Json
import java.io.File

object BackupManager {
    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun backupsDir(context: Context): File {
        return File(context.filesDir, "backups").apply { mkdirs() }
    }

    private fun nextUniqueBackupFile(dir: File): File {
        val baseStamp = System.currentTimeMillis()
        var candidate = File(dir, "tangary_backup_$baseStamp.tangary")
        var suffix = 1
        while (candidate.exists()) {
            candidate = File(dir, "tangary_backup_${baseStamp}_$suffix.tangary")
            suffix++
        }
        return candidate
    }

    suspend fun createEncryptedBackupFile(
        context: Context,
        database: TangaryDatabase,
        passphrase: String
    ): File {
        val snapshot = database.backupDao().exportSnapshot()
        val jsonBytes = json.encodeToString(FullBackupSnapshot.serializer(), snapshot).toByteArray(Charsets.UTF_8)
        val encrypted = SecurityManager.encryptWithPassphrase(jsonBytes, passphrase)
        val file = nextUniqueBackupFile(backupsDir(context))
        file.writeBytes(encrypted)
        database.coreDao().insertAuditLog(
            AuditLogEntity(
                actionType = "SAUVEGARDE",
                entityName = "Base complète",
                summary = "Sauvegarde chiffrée AES-256-GCM créée (${file.name})"
            )
        )
        return file
    }

    suspend fun exportEncryptedBackupToUri(
        context: Context,
        database: TangaryDatabase,
        passphrase: String,
        targetUri: Uri
    ) {
        val snapshot = database.backupDao().exportSnapshot()
        val jsonBytes = json.encodeToString(FullBackupSnapshot.serializer(), snapshot).toByteArray(Charsets.UTF_8)
        val encrypted = SecurityManager.encryptWithPassphrase(jsonBytes, passphrase)
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            out.write(encrypted)
            out.flush()
        } ?: throw IllegalStateException("Impossible d'ouvrir le fichier de destination.")
        database.coreDao().insertAuditLog(
            AuditLogEntity(
                actionType = "SAUVEGARDE",
                entityName = "Base complète",
                summary = "Exportation de sauvegarde chiffrée vers stockage externe"
            )
        )
    }

    fun decodeAndValidateSnapshot(
        encryptedBytes: ByteArray,
        passphrase: String
    ): FullBackupSnapshot {
        val plainBytes = SecurityManager.decryptWithPassphrase(encryptedBytes, passphrase)
        val jsonText = String(plainBytes, Charsets.UTF_8)
        val snapshot = json.decodeFromString(FullBackupSnapshot.serializer(), jsonText)
        require(snapshot.schemaVersion >= 1) {
            "Version de sauvegarde invalide (${snapshot.schemaVersion})."
        }
        require(snapshot.schemaVersion <= TangaryDatabase.CURRENT_DB_VERSION) {
            "Cette sauvegarde provient d'une version plus récente de l'application (schéma ${snapshot.schemaVersion})."
        }
        return snapshot
    }

    data class BackupIntegrityReport(
        val schemaVersion: Int,
        val exportedAtMillis: Long,
        val organizationsCount: Int,
        val accountsCount: Int,
        val transactionsCount: Int,
        val projectsCount: Int,
        val tasksCount: Int,
        val documentsCount: Int
    )

    fun verifyBackupIntegrity(
        encryptedBytes: ByteArray,
        passphrase: String
    ): BackupIntegrityReport {
        val snapshot = decodeAndValidateSnapshot(encryptedBytes, passphrase)
        return BackupIntegrityReport(
            schemaVersion = snapshot.schemaVersion,
            exportedAtMillis = snapshot.exportedAtMillis,
            organizationsCount = snapshot.organizations.size,
            accountsCount = snapshot.financialAccounts.size,
            transactionsCount = snapshot.transactions.size,
            projectsCount = snapshot.projects.size,
            tasksCount = snapshot.tasks.size,
            documentsCount = snapshot.documents.size
        )
    }

    suspend fun restoreFromEncryptedBytes(
        database: TangaryDatabase,
        encryptedBytes: ByteArray,
        passphrase: String
    ): FullBackupSnapshot {
        val snapshot = decodeAndValidateSnapshot(encryptedBytes, passphrase)
        database.backupDao().restoreSnapshotAtomically(snapshot)
        database.coreDao().insertAuditLog(
            AuditLogEntity(
                actionType = "RESTAURATION",
                entityName = "Base complète",
                summary = "Restauration complète effectuée (${snapshot.organizations.size} organisations, ${snapshot.transactions.size} opérations)"
            )
        )
        return snapshot
    }

    suspend fun restoreFromUri(
        context: Context,
        database: TangaryDatabase,
        sourceUri: Uri,
        passphrase: String
    ): FullBackupSnapshot {
        val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Impossible de lire le fichier sélectionné.")
        return restoreFromEncryptedBytes(database, bytes, passphrase)
    }

    fun listLocalBackups(context: Context): List<File> {
        return backupsDir(context)
            .listFiles { file -> file.extension.equals("tangary", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }
}
