package tangary.licensetool

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LicenseToolUnitTest {

    @Test
    fun `generation coffre chiffre sauvegardes et restauration tkey`() {
        val tempDir = Files.createTempDirectory("tangary_vault_test").toFile()
        try {
            val vaultFile = File(tempDir, "owner-key.tkey")
            val backupFile = File(tempDir, "backup-owner.tkey")

            val keyPair = OwnerVaultCrypto.generateOwnerKeyPair()
            val saved = OwnerVaultCrypto.saveEncryptedVault(vaultFile, keyPair, "TangaryMaster#2027")
            assertTrue(vaultFile.exists())
            assertTrue(saved.publicKeySpkiBase64.isNotBlank())
            assertTrue(saved.publicKeySha256.length >= 40)

            // Mauvaise phrase secrète refusée
            var wrongPassRejected = false
            try {
                OwnerVaultCrypto.loadEncryptedVault(vaultFile, "MauvaisePhrase")
            } catch (_: Exception) {
                wrongPassRejected = true
            }
            assertTrue(wrongPassRejected)

            // Sauvegarde + restauration avec empreinte identique
            OwnerVaultCrypto.exportVaultBackup(saved, backupFile, "BackupPass#2027")
            val restored = OwnerVaultCrypto.loadEncryptedVault(backupFile, "BackupPass#2027")
            assertEquals(saved.publicKeySpkiBase64, restored.publicKeySpkiBase64)
            assertEquals(saved.publicKeySha256, restored.publicKeySha256)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `signature licence TNG1 permanente verification et parsing demande`() {
        val kp = OwnerVaultCrypto.generateOwnerKeyPair()
        val installId = "TNG-7K9P-M2XQ-4R8B"
        val deviceFp = "AbCdEfGhIjKlMnOpQrStUvWxYz0123456789-_ABCD"

        val (licenseKey, payload) = OwnerVaultCrypto.signPermanentLicense(
            privateKey = kp.private,
            installId = installId,
            deviceFingerprint = deviceFp
        )

        assertTrue(licenseKey.startsWith("TNG1."))
        assertEquals(OwnerVaultCrypto.DEFAULT_APPLICATION_ID, payload.appId)
        assertEquals("ACTIVE", payload.status)
        assertEquals("PERMANENT", payload.licenseType)
        assertNull(payload.expiresAt)

        val verified = OwnerVaultCrypto.verifyLicenseWithPublicKey(licenseKey, kp.public)
        assertEquals(installId, verified.installId)
        assertEquals(deviceFp, verified.deviceFp)

        // Vérifie que la signature d'un autre propriétaire est refusée
        val otherKp = OwnerVaultCrypto.generateOwnerKeyPair()
        var otherRejected = false
        try {
            OwnerVaultCrypto.verifyLicenseWithPublicKey(licenseKey, otherKp.public)
        } catch (_: Exception) {
            otherRejected = true
        }
        assertTrue(otherRejected)

        // Parsing automatique du message WhatsApp / SMS reçu de l'utilisateur
        val rawMsg = """
            Demande d'activation - TANGARY GESTION.PRO
            Application : com.aistudio.tangarygestion.ktgpvw
            ID d'installation : $installId
            Empreinte téléphone : $deviceFp
            Merci de me transmettre ma clé d'activation permanente.
        """.trimIndent()
        val parsed = OwnerVaultCrypto.parseActivationRequestText(rawMsg)
        assertNotNull(parsed)
        assertEquals(installId, parsed?.installId)
        assertEquals(deviceFp, parsed?.deviceFingerprint)
    }

    @Test
    fun `historique revocation remplacement et exports CSV JSON`() {
        val tempDir = Files.createTempDirectory("tangary_registry_test").toFile()
        try {
            val store = LicenseRegistryStore(File(tempDir, "licenses-registry.json"))
            val kp = OwnerVaultCrypto.generateOwnerKeyPair()

            val (key1, p1) = OwnerVaultCrypto.signPermanentLicense(
                kp.private,
                "TNG-1111-2222-3333",
                "DeviceFingerprintOne12345678901234567890"
            )
            val rec1 = store.recordNewLicense(p1, key1, "Téléphone A")
            assertEquals("ACTIVE", rec1.status)

            val (key2, p2) = OwnerVaultCrypto.signPermanentLicense(
                kp.private,
                "TNG-4444-5555-6666",
                "DeviceFingerprintTwo12345678901234567890"
            )
            val rec2 = store.recordNewLicense(p2, key2, "Téléphone B", replacesLicenseId = rec1.licenseId)
            assertEquals(rec1.licenseId, rec2.replacesLicenseId)

            val allAfterReplace = store.loadAll()
            val updatedRec1 = allAfterReplace.first { it.licenseId == rec1.licenseId }
            assertEquals("REPLACED", updatedRec1.status)
            assertEquals(rec2.licenseId, updatedRec1.replacedByLicenseId)

            val revokedRec2 = store.revokeLicense(rec2.licenseId, "Téléphone perdu")
            assertEquals("REVOKED", revokedRec2.status)
            assertEquals("Téléphone perdu", revokedRec2.statusReason)

            val csvFile = File(tempDir, "export.csv")
            val jsonFile = File(tempDir, "export.json")
            store.exportToCsv(csvFile)
            store.exportToJson(jsonFile)

            assertTrue(csvFile.exists())
            assertTrue(csvFile.readText(Charsets.UTF_8).contains("REVOKED"))
            assertTrue(csvFile.readText(Charsets.UTF_8).contains("REPLACED"))
            assertTrue(jsonFile.exists())
            assertTrue(jsonFile.readText(Charsets.UTF_8).contains(rec2.licenseId))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
