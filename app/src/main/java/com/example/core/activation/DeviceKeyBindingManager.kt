package com.example.core.activation

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

interface DeviceKeyProvider {
    fun getOrCreateBinding(): DeviceKeyBinding
    fun verifyLocalPrivateKeyUsable(): Boolean
}

/**
 * Gère la paire de clés ECDSA P-256 (secp256r1) propre à l'installation dans Android Keystore.
 * La clé privée est non exportable et confinée sur le téléphone (compatible minSdk = 24 / Android 7.0+).
 */
object AndroidKeyStoreDeviceKeyProvider : DeviceKeyProvider {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    const val DEVICE_KEY_ALIAS = "tangary_device_install_ec_key_v1"

    override fun getOrCreateBinding(): DeviceKeyBinding {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existingCert = keyStore.getCertificate(DEVICE_KEY_ALIAS)
        val publicKey = if (existingCert != null && keyStore.containsAlias(DEVICE_KEY_ALIAS)) {
            existingCert.publicKey
        } else {
            val generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                DEVICE_KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            )
                .setAlgorithmParameterSpec(ECGenParameterSpec(OwnerPublicKeyConfig.CURVE_NAME))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build()
            generator.initialize(spec)
            generator.generateKeyPair().public
        }

        val encoded = publicKey.encoded
        val encodedBase64 = Base64.getUrlEncoder().withoutPadding().encodeToString(encoded)
        val fingerprint = computePublicKeyFingerprint(encoded)
        return DeviceKeyBinding(
            alias = DEVICE_KEY_ALIAS,
            publicKeyEncodedBase64 = encodedBase64,
            deviceFingerprint = fingerprint
        )
    }

    override fun verifyLocalPrivateKeyUsable(): Boolean {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val privateKey = keyStore.getKey(DEVICE_KEY_ALIAS, null) as? PrivateKey ?: return false
            val publicKey = keyStore.getCertificate(DEVICE_KEY_ALIAS)?.publicKey ?: return false
            val challenge = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val signer = Signature.getInstance(OwnerPublicKeyConfig.SIGNATURE_ALGORITHM)
            signer.initSign(privateKey)
            signer.update(challenge)
            val sig = signer.sign()

            val verifier = Signature.getInstance(OwnerPublicKeyConfig.SIGNATURE_ALGORITHM)
            verifier.initVerify(publicKey)
            verifier.update(challenge)
            verifier.verify(sig)
        }.getOrDefault(false)
    }

    fun computePublicKeyFingerprint(publicKeyEncoded: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyEncoded)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun shortFingerprintDisplay(fingerprint: String): String {
        return if (fingerprint.length <= 16) fingerprint
        else "${fingerprint.take(8)}…${fingerprint.takeLast(8)}"
    }
}
