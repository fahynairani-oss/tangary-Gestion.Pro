package com.example.core.activation

import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.util.Base64

/**
 * Vérification asymétrique hors ligne des licences TANGARY GESTION.PRO.
 * Format canonique partagé avec l'outil Desktop :
 *     TNG1.<payloadBase64UrlNoPad>.<signatureBase64UrlNoPad>
 * Algorithme : ECDSA P-256 (secp256r1) avec SHA256withECDSA sur les octets UTF-8 de <payloadBase64UrlNoPad>.
 */
object ActivationCrypto {
    const val LICENSE_PREFIX = "TNG1"
    const val SUPPORTED_FORMAT_VERSION = 1
    const val EXPECTED_STATUS_ACTIVE = "ACTIVE"
    const val EXPECTED_LICENSE_TYPE_PERMANENT = "PERMANENT"

    private val json = Json {
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    fun normalizeKeyInput(rawKey: String): String {
        return rawKey.trim().replace("\\s+".toRegex(), "")
    }

    fun verifyLicenseKey(
        rawLicenseKey: String,
        expectedAppId: String,
        expectedInstallId: String,
        expectedDeviceFingerprint: String,
        ownerPublicKey: PublicKey? = null
    ): ActivationVerificationResult {
        val clean = normalizeKeyInput(rawLicenseKey)
        if (clean.isBlank()) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.EMPTY_KEY,
                "Veuillez saisir la clé d'activation fournie par le propriétaire."
            )
        }

        val parts = clean.split('.')
        if (parts.size != 3 || parts[0] != LICENSE_PREFIX || parts[1].isBlank() || parts[2].isBlank()) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.MALFORMED_FORMAT,
                "Format de clé invalide. Vérifiez que la clé commence par « $LICENSE_PREFIX. » et qu'elle a été copiée en entier."
            )
        }

        val payloadB64 = parts[1]
        val sigB64 = parts[2]

        val payloadBytes = runCatching {
            Base64.getUrlDecoder().decode(payloadB64)
        }.getOrElse {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.MALFORMED_FORMAT,
                "Clé d'activation corrompue ou malformée (données illisibles)."
            )
        }

        val signatureBytes = runCatching {
            Base64.getUrlDecoder().decode(sigB64)
        }.getOrElse {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.MALFORMED_FORMAT,
                "Signature de la clé malformée."
            )
        }

        val publicKey = ownerPublicKey ?: runCatching {
            OwnerPublicKeyConfig.decodeOwnerPublicKey()
        }.getOrElse {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.INVALID_SIGNATURE,
                "Clé publique de vérification indisponible dans l'application."
            )
        }

        // Vérification cryptographique ECDSA P-256 (SHA256withECDSA) sur les octets exacts du payload encodé
        val signatureValid = runCatching {
            val verifier = Signature.getInstance(OwnerPublicKeyConfig.SIGNATURE_ALGORITHM)
            verifier.initVerify(publicKey)
            verifier.update(payloadB64.toByteArray(Charsets.UTF_8))
            verifier.verify(signatureBytes)
        }.getOrDefault(false)

        if (!signatureValid) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.INVALID_SIGNATURE,
                "Signature cryptographique invalide. Cette clé n'a pas été émise par le propriétaire officiel ou a été modifiée."
            )
        }

        val payload = runCatching {
            json.decodeFromString(
                SignedLicensePayload.serializer(),
                String(payloadBytes, Charsets.UTF_8)
            )
        }.getOrElse {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.MALFORMED_FORMAT,
                "Contenu interne de licence invalide."
            )
        }

        if (payload.v != SUPPORTED_FORMAT_VERSION) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.UNSUPPORTED_VERSION,
                "Version de format de licence non prise en charge (v${payload.v})."
            )
        }

        if (payload.appId != expectedAppId) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.WRONG_APPLICATION_ID,
                "Cette clé n'est pas destinée à TANGARY GESTION.PRO ($expectedAppId)."
            )
        }

        if (!constantTimeEquals(payload.installId, expectedInstallId)) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.WRONG_INSTALL_ID,
                "Cette clé est liée à un autre identifiant d'installation. Copiez votre ID exact pour demander votre propre clé."
            )
        }

        if (!constantTimeEquals(payload.deviceFp, expectedDeviceFingerprint)) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.WRONG_DEVICE_FINGERPRINT,
                "Cette licence est liée à un autre téléphone et ne peut pas être réutilisée sur cet appareil."
            )
        }

        if (payload.status != EXPECTED_STATUS_ACTIVE) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.INVALID_LICENSE_STATUS,
                "Statut de licence refusé (${payload.status})."
            )
        }

        if (payload.licenseType != EXPECTED_LICENSE_TYPE_PERMANENT || payload.expiresAt != null) {
            return ActivationVerificationResult.Invalid(
                LicenseRejectionReason.NON_PERMANENT_OR_EXPIRED,
                "Type de licence invalide ou expiré. Seule une licence permanente officielle est acceptée."
            )
        }

        return ActivationVerificationResult.Valid(
            payload = payload,
            normalizedKey = clean
        )
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(
            a.toByteArray(Charsets.UTF_8),
            b.toByteArray(Charsets.UTF_8)
        )
    }
}
