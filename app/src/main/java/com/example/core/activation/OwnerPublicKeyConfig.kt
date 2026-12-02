package com.example.core.activation

import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Clé publique ECDSA P-256 (secp256r1) du propriétaire unique de TANGARY GESTION.PRO.
 *
 * SÉCURITÉ :
 * - Seule la CLÉ PUBLIQUE (incapable de signer des licences) est embarquée dans l'application Android.
 * - La CLÉ PRIVÉE correspondante est générée et conservée exclusivement par le propriétaire
 *   dans l'outil Desktop indépendant (/tools/tangary-license-tool), chiffrée hors APK et hors ZIP.
 * - Avant de diffuser un APK de production générant de nouvelles activations, collez ici
 *   la clé publique Base64 (SPKI) affichée par votre outil Desktop propriétaire.
 */
object OwnerPublicKeyConfig {
    const val KEY_ALGORITHM = "EC"
    const val SIGNATURE_ALGORITHM = "SHA256withECDSA"
    const val CURVE_NAME = "secp256r1"
    private const val UNCONFIGURED_MARKER = "REPLACE_WITH_OWNER_PUBLIC_KEY_SPKI_BASE64"

    const val OWNER_PUBLIC_KEY_SPKI_BASE64 = UNCONFIGURED_MARKER

    fun isConfigured(spkiBase64: String = OWNER_PUBLIC_KEY_SPKI_BASE64): Boolean {
        val clean = spkiBase64.trim()
        return clean.isNotEmpty() && clean != UNCONFIGURED_MARKER
    }

    fun decodeOwnerPublicKey(spkiBase64: String = OWNER_PUBLIC_KEY_SPKI_BASE64): PublicKey {
        require(isConfigured(spkiBase64)) {
            "Clé publique propriétaire non encore configurée. Générez votre coffre dans tools/tangary-license-tool et collez la clé publique dans OwnerPublicKeyConfig.kt."
        }
        val clean = spkiBase64
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("\\s+".toRegex(), "")
        val derBytes = Base64.getDecoder().decode(clean)
        val spec = X509EncodedKeySpec(derBytes)
        return KeyFactory.getInstance(KEY_ALGORITHM).generatePublic(spec)
    }
}
