package tangary.licensetool

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

enum class RegistryLicenseStatus {
    ACTIVE,
    REVOKED,
    REPLACED
}

@Serializable
data class IssuedLicenseRecord(
    val licenseId: String,
    val installId: String,
    val deviceFingerprint: String,
    val applicationId: String,
    val licenseType: String = "PERMANENT",
    val status: String = RegistryLicenseStatus.ACTIVE.name,
    val clientLabel: String = "",
    val issuedAtMillis: Long,
    val licenseKey: String,
    val statusUpdatedAtMillis: Long? = null,
    val statusReason: String? = null,
    val replacesLicenseId: String? = null,
    val replacedByLicenseId: String? = null
)

@Serializable
data class LicenseRegistryEnvelope(
    val schemaVersion: Int = 1,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val records: List<IssuedLicenseRecord> = emptyList()
)

class LicenseRegistryStore(private val registryFile: File) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadAll(): List<IssuedLicenseRecord> {
        if (!registryFile.exists()) return emptyList()
        val raw = registryFile.readText(Charsets.UTF_8)
        if (raw.isBlank()) return emptyList()
        return json.decodeFromString(LicenseRegistryEnvelope.serializer(), raw).records
            .sortedByDescending { it.issuedAtMillis }
    }

    private fun saveAll(records: List<IssuedLicenseRecord>) {
        registryFile.parentFile?.mkdirs()
        val env = LicenseRegistryEnvelope(
            updatedAtMillis = System.currentTimeMillis(),
            records = records.sortedByDescending { it.issuedAtMillis }
        )
        registryFile.writeText(json.encodeToString(LicenseRegistryEnvelope.serializer(), env), Charsets.UTF_8)
    }

    fun recordNewLicense(
        payload: SignedLicensePayload,
        licenseKey: String,
        clientLabel: String,
        replacesLicenseId: String? = null
    ): IssuedLicenseRecord {
        val current = loadAll().toMutableList()
        val newId = "LIC-${UUID.randomUUID().toString().take(8).uppercase()}"
        val now = System.currentTimeMillis()

        val entry = IssuedLicenseRecord(
            licenseId = newId,
            installId = payload.installId,
            deviceFingerprint = payload.deviceFp,
            applicationId = payload.appId,
            licenseType = payload.licenseType,
            status = RegistryLicenseStatus.ACTIVE.name,
            clientLabel = clientLabel.trim(),
            issuedAtMillis = payload.issuedAt,
            licenseKey = licenseKey,
            replacesLicenseId = replacesLicenseId
        )

        if (!replacesLicenseId.isNullOrBlank()) {
            val idx = current.indexOfFirst { it.licenseId == replacesLicenseId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(
                    status = RegistryLicenseStatus.REPLACED.name,
                    statusUpdatedAtMillis = now,
                    statusReason = "Remplacée par $newId (changement de téléphone autorisé)",
                    replacedByLicenseId = newId
                )
            }
        }

        current.add(0, entry)
        saveAll(current)
        return entry
    }

    fun revokeLicense(licenseId: String, reason: String): IssuedLicenseRecord {
        val cleanReason = reason.trim()
        require(cleanReason.isNotBlank()) { "Un motif de révocation est obligatoire." }
        val current = loadAll().toMutableList()
        val idx = current.indexOfFirst { it.licenseId == licenseId }
        require(idx >= 0) { "Licence introuvable : $licenseId" }
        val updated = current[idx].copy(
            status = RegistryLicenseStatus.REVOKED.name,
            statusUpdatedAtMillis = System.currentTimeMillis(),
            statusReason = cleanReason
        )
        current[idx] = updated
        saveAll(current)
        return updated
    }

    fun exportToJson(targetFile: File) {
        targetFile.parentFile?.mkdirs()
        val env = LicenseRegistryEnvelope(
            updatedAtMillis = System.currentTimeMillis(),
            records = loadAll()
        )
        targetFile.writeText(json.encodeToString(LicenseRegistryEnvelope.serializer(), env), Charsets.UTF_8)
    }

    fun exportToCsv(targetFile: File) {
        targetFile.parentFile?.mkdirs()
        val records = loadAll()
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine(
            "licenseId,installId,deviceFingerprint,applicationId,licenseType,status,clientLabel,issuedAtUtc,statusUpdatedAtUtc,statusReason,replacesLicenseId,replacedByLicenseId,licenseKey"
        )
        records.forEach { rec ->
            sb.appendLine(
                listOf(
                    rec.licenseId,
                    rec.installId,
                    rec.deviceFingerprint,
                    rec.applicationId,
                    rec.licenseType,
                    rec.status,
                    rec.clientLabel,
                    formatUtc(rec.issuedAtMillis),
                    rec.statusUpdatedAtMillis?.let(::formatUtc).orEmpty(),
                    rec.statusReason.orEmpty(),
                    rec.replacesLicenseId.orEmpty(),
                    rec.replacedByLicenseId.orEmpty(),
                    rec.licenseKey
                ).joinToString(",") { csvEscape(it) }
            )
        }
        targetFile.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun formatUtc(millis: Long): String {
        return DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC))
    }
}
