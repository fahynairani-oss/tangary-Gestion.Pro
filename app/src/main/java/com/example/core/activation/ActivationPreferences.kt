package com.example.core.activation

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.core.security.SecurityManager
import com.example.data.local.DatabaseSafetyBackup
import com.example.data.local.TangaryDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.security.PublicKey
import java.security.SecureRandom
import java.util.Base64

private val Context.activationDataStore: DataStore<Preferences> by preferencesDataStore(name = "tangary_activation_prefs")

interface ActivationSealCipher {
    fun seal(plainBytes: ByteArray): ByteArray
    fun unseal(cipherBytes: ByteArray): ByteArray
}

object KeystoreActivationSealCipher : ActivationSealCipher {
    override fun seal(plainBytes: ByteArray): ByteArray = SecurityManager.encryptWithKeystore(plainBytes)
    override fun unseal(cipherBytes: ByteArray): ByteArray = SecurityManager.decryptWithKeystore(cipherBytes)
}

data class LegacyInstallProbe(
    val hasPreexistingDatabase: Boolean,
    val lastSeenAppVersionCode: Int,
    val hasConfiguredPin: Boolean
) {
    /**
     * Une installation existante légitime (v1.0/v1.1/v1.2 build <= 4) possède déjà une base SQLite
     * ou un historique de version 1..4 ou un PIN configuré, et n'a pas encore exécuté le build 5+.
     */
    fun isEligibleForGrandfathering(): Boolean {
        if (lastSeenAppVersionCode >= 5) return false
        return hasPreexistingDatabase || (lastSeenAppVersionCode in 1..4) || hasConfiguredPin
    }
}

class ActivationPreferences(
    private val context: Context,
    private val deviceKeyProvider: DeviceKeyProvider = AndroidKeyStoreDeviceKeyProvider,
    private val sealCipher: ActivationSealCipher = KeystoreActivationSealCipher,
    private val expectedAppId: String = BuildConfig.APPLICATION_ID,
    private val dataStore: DataStore<Preferences> = context.activationDataStore,
    private val defaultOwnerPublicKey: PublicKey? = null
) {
    private object Keys {
        val MIGRATION_V5_EVALUATED = booleanPreferencesKey("migration_v5_evaluated")
        val SEALED_RECORD_B64 = stringPreferencesKey("sealed_activation_record_b64")
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val activationStateFlow: Flow<ActivationState> = dataStore.data.map { prefs ->
        val sealedB64 = prefs[Keys.SEALED_RECORD_B64]
        val evaluated = prefs[Keys.MIGRATION_V5_EVALUATED] ?: false
        if (!evaluated || sealedB64.isNullOrBlank()) {
            ActivationState(isInitialized = false, isActivated = false)
        } else {
            decodeAndValidateSealedRecord(sealedB64, defaultOwnerPublicKey)
        }
    }

    /**
     * Évalue une seule fois au démarrage (impérativement AVANT l'ouverture de Room / DatabaseInitializer)
     * si l'appareil possède une installation légitime antérieure (<= build 4) à migrer sans blocage.
     * Retourne true uniquement si une licence de transition LEGACY_V4_MIGRATION vient d'être accordée.
     */
    suspend fun initializeOrMigrateBeforeDbOpen(
        isPinConfigured: Boolean,
        customProbe: LegacyInstallProbe? = null
    ): Boolean {
        val prefs = dataStore.data.first()
        val alreadyEvaluated = prefs[Keys.MIGRATION_V5_EVALUATED] ?: false
        val existingSealed = prefs[Keys.SEALED_RECORD_B64]

        if (alreadyEvaluated && !existingSealed.isNullOrBlank()) {
            // Déjà initialisé lors d'un lancement précédent : ne jamais réexécuter le grandfathering.
            return false
        }

        val probe = customProbe ?: inspectLegacyStateBeforeDbOpen(isPinConfigured)
        val binding = deviceKeyProvider.getOrCreateBinding()
        val installId = generateRandomInstallId()
        val now = System.currentTimeMillis()
        val grantLegacy = probe.isEligibleForGrandfathering()

        val record = StoredActivationRecord(
            schemaVersion = 1,
            migrationV5Evaluated = true,
            installId = installId,
            deviceFp = binding.deviceFingerprint,
            isActivated = grantLegacy,
            activationSource = if (grantLegacy) {
                ActivationSource.LEGACY_V4_MIGRATION.name
            } else {
                ActivationSource.NONE.name
            },
            licenseKey = null,
            activatedAtMillis = if (grantLegacy) now else null,
            issuedAtMillis = if (grantLegacy) now else null,
            applicationId = expectedAppId
        )

        persistSealedRecord(record)
        return grantLegacy
    }

    /**
     * Tente d'activer l'application hors ligne avec la clé signée fournie par le propriétaire.
     */
    suspend fun activateWithLicenseKey(
        rawKey: String,
        ownerPublicKey: PublicKey? = null
    ): ActivationVerificationResult {
        val binding = runCatching { deviceKeyProvider.getOrCreateBinding() }.getOrElse {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.KEYSTORE_BINDING_ERROR,
                "Impossible d'accéder au module de sécurité Android Keystore du téléphone."
            )
        }
        if (!deviceKeyProvider.verifyLocalPrivateKeyUsable()) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.KEYSTORE_BINDING_ERROR,
                "La clé de liaison matérielle de ce téléphone est indisponible ou corrompue."
            )
        }

        val currentInstallId = ensureCurrentInstallId(binding)
        val verification = ActivationCrypto.verifyLicenseKey(
            rawLicenseKey = rawKey,
            expectedAppId = expectedAppId,
            expectedInstallId = currentInstallId,
            expectedDeviceFingerprint = binding.deviceFingerprint,
            ownerPublicKey = ownerPublicKey ?: defaultOwnerPublicKey
        )

        if (verification is ActivationVerificationResult.Valid) {
            val now = System.currentTimeMillis()
            val updated = StoredActivationRecord(
                schemaVersion = 1,
                migrationV5Evaluated = true,
                installId = currentInstallId,
                deviceFp = binding.deviceFingerprint,
                isActivated = true,
                activationSource = ActivationSource.OWNER_LICENSE.name,
                licenseKey = verification.normalizedKey,
                activatedAtMillis = now,
                issuedAtMillis = verification.payload.issuedAt,
                applicationId = expectedAppId
            )
            persistSealedRecord(updated)
        }
        return verification
    }

    private suspend fun ensureCurrentInstallId(binding: DeviceKeyBinding): String {
        val prefs = dataStore.data.first()
        val sealedB64 = prefs[Keys.SEALED_RECORD_B64]
        if (!sealedB64.isNullOrBlank()) {
            val decoded = unsealRecordOrNull(sealedB64)
            if (decoded != null && decoded.installId.isNotBlank()) {
                return decoded.installId
            }
        }
        val newInstallId = generateRandomInstallId()
        persistSealedRecord(
            StoredActivationRecord(
                schemaVersion = 1,
                migrationV5Evaluated = true,
                installId = newInstallId,
                deviceFp = binding.deviceFingerprint,
                isActivated = false,
                activationSource = ActivationSource.NONE.name,
                applicationId = expectedAppId
            )
        )
        return newInstallId
    }

    private suspend fun persistSealedRecord(record: StoredActivationRecord) {
        val rawJson = json.encodeToString(StoredActivationRecord.serializer(), record)
            .toByteArray(Charsets.UTF_8)
        val sealed = sealCipher.seal(rawJson)
        val sealedB64 = Base64.getEncoder().encodeToString(sealed)
        dataStore.edit { prefs ->
            prefs[Keys.MIGRATION_V5_EVALUATED] = true
            prefs[Keys.SEALED_RECORD_B64] = sealedB64
        }
    }

    private fun unsealRecordOrNull(sealedB64: String): StoredActivationRecord? {
        return runCatching {
            val cipherBytes = Base64.getDecoder().decode(sealedB64)
            val plain = sealCipher.unseal(cipherBytes)
            json.decodeFromString(StoredActivationRecord.serializer(), String(plain, Charsets.UTF_8))
        }.getOrNull()
    }

    private fun decodeAndValidateSealedRecord(
        sealedB64: String,
        ownerPublicKey: PublicKey? = null
    ): ActivationState {
        val binding = runCatching { deviceKeyProvider.getOrCreateBinding() }.getOrNull()
            ?: return ActivationState(
                isInitialized = true,
                isActivated = false,
                statusMessage = "Liaison matérielle Android Keystore inaccessible."
            )

        val record = unsealRecordOrNull(sealedB64)
            ?: return ActivationState(
                isInitialized = true,
                isActivated = false,
                installId = "",
                deviceFingerprint = binding.deviceFingerprint,
                statusMessage = "Enregistrement d'activation non valide pour cet appareil."
            )

        if (record.applicationId != expectedAppId || record.deviceFp != binding.deviceFingerprint) {
            return ActivationState(
                isInitialized = true,
                isActivated = false,
                installId = record.installId,
                deviceFingerprint = binding.deviceFingerprint,
                statusMessage = "L'empreinte de licence ne correspond pas à ce téléphone."
            )
        }

        if (!record.isActivated) {
            return ActivationState(
                isInitialized = true,
                isActivated = false,
                activationSource = ActivationSource.NONE,
                installId = record.installId,
                deviceFingerprint = binding.deviceFingerprint
            )
        }

        val source = runCatching { ActivationSource.valueOf(record.activationSource) }
            .getOrDefault(ActivationSource.NONE)

        return when (source) {
            ActivationSource.LEGACY_V4_MIGRATION -> {
                if (!deviceKeyProvider.verifyLocalPrivateKeyUsable()) {
                    ActivationState(
                        isInitialized = true,
                        isActivated = false,
                        installId = record.installId,
                        deviceFingerprint = binding.deviceFingerprint,
                        statusMessage = "Clé matérielle de l'installation indisponible."
                    )
                } else {
                    ActivationState(
                        isInitialized = true,
                        isActivated = true,
                        activationSource = ActivationSource.LEGACY_V4_MIGRATION,
                        installId = record.installId,
                        deviceFingerprint = binding.deviceFingerprint,
                        activatedAtMillis = record.activatedAtMillis,
                        issuedAtMillis = record.issuedAtMillis,
                        licenseType = "PERMANENT"
                    )
                }
            }
            ActivationSource.OWNER_LICENSE -> {
                val key = record.licenseKey.orEmpty()
                val recheck = ActivationCrypto.verifyLicenseKey(
                    rawLicenseKey = key,
                    expectedAppId = expectedAppId,
                    expectedInstallId = record.installId,
                    expectedDeviceFingerprint = binding.deviceFingerprint,
                    ownerPublicKey = ownerPublicKey
                )
                if (recheck is ActivationVerificationResult.Valid && deviceKeyProvider.verifyLocalPrivateKeyUsable()) {
                    ActivationState(
                        isInitialized = true,
                        isActivated = true,
                        activationSource = ActivationSource.OWNER_LICENSE,
                        installId = record.installId,
                        deviceFingerprint = binding.deviceFingerprint,
                        activatedAtMillis = record.activatedAtMillis,
                        issuedAtMillis = recheck.payload.issuedAt,
                        licenseType = recheck.payload.licenseType
                    )
                } else {
                    ActivationState(
                        isInitialized = true,
                        isActivated = false,
                        activationSource = ActivationSource.NONE,
                        installId = record.installId,
                        deviceFingerprint = binding.deviceFingerprint,
                        statusMessage = (recheck as? ActivationVerificationResult.Invalid)?.message
                            ?: "Licence locale invalide."
                    )
                }
            }
            ActivationSource.NONE -> ActivationState(
                isInitialized = true,
                isActivated = false,
                activationSource = ActivationSource.NONE,
                installId = record.installId,
                deviceFingerprint = binding.deviceFingerprint
            )
        }
    }

    private fun inspectLegacyStateBeforeDbOpen(isPinConfigured: Boolean): LegacyInstallProbe {
        val dbFile = context.getDatabasePath(TangaryDatabase.DB_NAME)
        val hasPreexistingDb = dbFile.exists() &&
            dbFile.length() > 0L &&
            DatabaseSafetyBackup.readSqliteUserVersion(dbFile) >= 1
        val upgradePrefs = context.getSharedPreferences("tangary_upgrade_state", Context.MODE_PRIVATE)
        val lastSeenVersionCode = upgradePrefs.getInt("last_seen_app_version_code", 0)
        return LegacyInstallProbe(
            hasPreexistingDatabase = hasPreexistingDb,
            lastSeenAppVersionCode = lastSeenVersionCode,
            hasConfiguredPin = isPinConfigured
        )
    }

    companion object {
        private const val ID_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

        /**
         * Génère un identifiant aléatoire lisible (TNG-XXXX-XXXX-XXXX) sans aucune donnée matérielle ni PII.
         */
        fun generateRandomInstallId(random: SecureRandom = SecureRandom()): String {
            fun block(): String = buildString(4) {
                repeat(4) {
                    append(ID_ALPHABET[random.nextInt(ID_ALPHABET.length)])
                }
            }
            return "TNG-${block()}-${block()}-${block()}"
        }
    }
}
