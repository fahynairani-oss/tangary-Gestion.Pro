package com.example.data.local

import android.content.Context
import java.io.File
import java.io.RandomAccessFile

class PreMigrationBackupException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

/**
 * Gère les sauvegardes automatiques de sécurité de la base SQLite avant toute ouverture/migration
 * lors d'une mise à jour d'application ou d'une évolution de schéma Room.
 * Ne supprime jamais aucune sauvegarde antérieure et interrompt toute migration risquée si la copie échoue.
 */
object DatabaseSafetyBackup {
    private const val PREFS_NAME = "tangary_upgrade_state"
    private const val KEY_LAST_APP_VERSION_CODE = "last_seen_app_version_code"
    private const val KEY_LAST_DB_VERSION = "last_seen_db_version"
    private const val KEY_LAST_SAFETY_BACKUP_PATH = "last_safety_backup_path"
    private const val BACKUP_ROOT_DIR = "pre_migration_backups"

    /**
     * Lit le champ `user_version` directement dans l'en-tête SQLite (octets 60..63 en big-endian)
     * sans ouvrir Room afin d'éviter de déclencher une migration prématurément.
     */
    fun readSqliteUserVersion(dbFile: File): Int {
        if (!dbFile.exists() || dbFile.length() < 64L) return 0
        return runCatching {
            RandomAccessFile(dbFile, "r").use { raf ->
                raf.seek(60L)
                raf.readInt()
            }
        }.getOrDefault(0)
    }

    /**
     * Crée et vérifie une copie de sécurité horodatée de la base SQLite (et des fichiers -wal / -shm)
     * avant une montée de version applicative ou de schéma.
     * En cas d'échec lors d'une migration de schéma Room, lève PreMigrationBackupException pour
     * interrompre la migration risquée et protéger les données existantes.
     */
    fun backupBeforeOpenIfNeeded(
        context: Context,
        dbName: String,
        targetDbVersion: Int,
        currentAppVersionCode: Int
    ): File? {
        val dbFile = context.getDatabasePath(dbName)
        if (!dbFile.exists() || dbFile.length() == 0L) {
            recordCurrentVersions(context, currentAppVersionCode, targetDbVersion, null)
            return null
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastAppVersion = prefs.getInt(KEY_LAST_APP_VERSION_CODE, 0)
        val onDiskDbVersion = readSqliteUserVersion(dbFile)

        val needsDbMigrationBackup = onDiskDbVersion in 1 until targetDbVersion
        val needsAppUpgradeBackup = lastAppVersion < currentAppVersionCode

        if (!needsDbMigrationBackup && !needsAppUpgradeBackup) {
            return null
        }

        return try {
            val rootDir = File(context.filesDir, BACKUP_ROOT_DIR).apply { mkdirs() }
            val folderName = nextUniqueSafetyFolderName(
                rootDir = rootDir,
                baseName = "safety_app${lastAppVersion}_to_${currentAppVersionCode}_db${onDiskDbVersion}_to_${targetDbVersion}_${System.currentTimeMillis()}"
            )
            val destDir = File(rootDir, folderName).apply { mkdirs() }

            val copiedMain = File(destDir, dbFile.name)
            copyAndVerify(dbFile, copiedMain)
            copyIfPresentAndVerify(File("${dbFile.absolutePath}-wal"), File(destDir, "${dbFile.name}-wal"))
            copyIfPresentAndVerify(File("${dbFile.absolutePath}-shm"), File(destDir, "${dbFile.name}-shm"))

            recordCurrentVersions(context, currentAppVersionCode, targetDbVersion, destDir.absolutePath)
            destDir
        } catch (t: Throwable) {
            if (needsDbMigrationBackup) {
                throw PreMigrationBackupException(
                    "Échec de la sauvegarde de sécurité avant migration Room (v$onDiskDbVersion → v$targetDbVersion) : ${t.message ?: "erreur disque"}. Migration interrompue pour protéger vos données.",
                    t
                )
            }
            null
        }
    }

    fun listSafetyBackups(context: Context): List<File> {
        val rootDir = File(context.filesDir, BACKUP_ROOT_DIR)
        if (!rootDir.exists()) return emptyList()
        return rootDir.listFiles { f -> f.isDirectory }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    private fun nextUniqueSafetyFolderName(rootDir: File, baseName: String): String {
        var candidate = baseName
        var idx = 1
        while (File(rootDir, candidate).exists()) {
            candidate = "${baseName}_$idx"
            idx++
        }
        return candidate
    }

    private fun copyAndVerify(source: File, destination: File) {
        source.copyTo(destination, overwrite = false)
        if (!destination.exists() || destination.length() != source.length()) {
            throw IllegalStateException("Vérification d'intégrité échouée pour ${destination.name}")
        }
    }

    private fun copyIfPresentAndVerify(source: File, destination: File) {
        if (source.exists() && source.isFile) {
            copyAndVerify(source, destination)
        }
    }

    private fun recordCurrentVersions(
        context: Context,
        appVersionCode: Int,
        dbVersion: Int,
        backupPath: String?
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LAST_APP_VERSION_CODE, appVersionCode)
            .putInt(KEY_LAST_DB_VERSION, dbVersion)
            .apply {
                if (backupPath != null) putString(KEY_LAST_SAFETY_BACKUP_PATH, backupPath)
            }
            .apply()
    }
}
