package tangary.licensetool

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class SignedLicensePayload(
    val v: Int,
    val appId: String,
    val installId: String,
    val deviceFp: String,
    val status: String,
    val licenseType: String,
    val issuedAt: Long,
    val expiresAt: Long? = null
)

@Serializable
data class EncryptedOwnerVaultFile(
    val format: String = "TANGARY_OWNER_VAULT_V1",
    val curve: String = "secp256r1",
    val publicKeySpkiBase64: String,
    val publicKeySha256: String,
    val kdfIterations: Int = 120_000,
    val saltBase64: String,
    val ivBase64: String,
    val encryptedPrivateKeyPkcs8Base64: String,
    val createdAtMillis: Long
)

data class LoadedOwnerVault(
    val publicKey: PublicKey,
    val privateKey: PrivateKey,
    val publicKeySpkiBase64: String,
    val publicKeySha256: String,
    val createdAtMillis: Long
)

data class ParsedActivationRequest(
    val installId: String,
    val deviceFingerprint: String
)

/**
 * Cryptographie propriétaire ECDSA P-256 (secp256r1) / SHA256withECDSA
 * strictement alignée avec ActivationCrypto.kt côté Android.
 */
object OwnerVaultCrypto {
    const val DEFAULT_APPLICATION_ID = "com.aistudio.tangarygestion.ktgpvw"
    const val LICENSE_PREFIX = "TNG1"
    const val SIGNATURE_ALGORITHM = "SHA256withECDSA"
    const val CURVE_NAME = "secp256r1"
    private const val PBKDF2_ITERATIONS = 120_000

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    private val compactJson = Json {
        prettyPrint = false
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    fun generateOwnerKeyPair(): KeyPair {
        val gen = KeyPairGenerator.getInstance("EC")
        gen.initialize(ECGenParameterSpec(CURVE_NAME), SecureRandom())
        return gen.generateKeyPair()
    }

    fun encodePublicKeySpkiBase64(publicKey: PublicKey): String {
        return Base64.getEncoder().encodeToString(publicKey.encoded)
    }

    fun computePublicKeySha256(publicKey: PublicKey): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKey.encoded)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun saveEncryptedVault(
        targetFile: File,
        keyPair: KeyPair,
        passphrase: String,
        createdAtMillis: Long = System.currentTimeMillis()
    ): LoadedOwnerVault {
        require(passphrase.length >= 8) {
            "La phrase secrète propriétaire doit contenir au moins 8 caractères."
        }
        targetFile.parentFile?.mkdirs()

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val aesKey = deriveAesKey(passphrase, salt, PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(keyPair.private.encoded)

        val pubSpkiB64 = encodePublicKeySpkiBase64(keyPair.public)
        val pubSha = computePublicKeySha256(keyPair.public)

        val vault = EncryptedOwnerVaultFile(
            publicKeySpkiBase64 = pubSpkiB64,
            publicKeySha256 = pubSha,
            kdfIterations = PBKDF2_ITERATIONS,
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            ivBase64 = Base64.getEncoder().encodeToString(iv),
            encryptedPrivateKeyPkcs8Base64 = Base64.getEncoder().encodeToString(ciphertext),
            createdAtMillis = createdAtMillis
        )
        targetFile.writeText(json.encodeToString(EncryptedOwnerVaultFile.serializer(), vault), Charsets.UTF_8)

        return LoadedOwnerVault(
            publicKey = keyPair.public,
            privateKey = keyPair.private,
            publicKeySpkiBase64 = pubSpkiB64,
            publicKeySha256 = pubSha,
            createdAtMillis = createdAtMillis
        )
    }

    fun loadEncryptedVault(sourceFile: File, passphrase: String): LoadedOwnerVault {
        require(sourceFile.exists()) { "Fichier coffre introuvable : ${sourceFile.absolutePath}" }
        val vault = json.decodeFromString(
            EncryptedOwnerVaultFile.serializer(),
            sourceFile.readText(Charsets.UTF_8)
        )
        require(vault.format == "TANGARY_OWNER_VAULT_V1") {
            "Format de coffre non reconnu (${vault.format})."
        }
        val salt = Base64.getDecoder().decode(vault.saltBase64)
        val iv = Base64.getDecoder().decode(vault.ivBase64)
        val ciphertext = Base64.getDecoder().decode(vault.encryptedPrivateKeyPkcs8Base64)
        val aesKey = deriveAesKey(passphrase, salt, vault.kdfIterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val pkcs8Bytes = cipher.doFinal(ciphertext)

        val keyFactory = KeyFactory.getInstance("EC")
        val privateKey = keyFactory.generatePrivate(PKCS8EncodedKeySpec(pkcs8Bytes))
        val publicKey = keyFactory.generatePublic(
            X509EncodedKeySpec(Base64.getDecoder().decode(vault.publicKeySpkiBase64))
        )
        val computedSha = computePublicKeySha256(publicKey)
        require(computedSha == vault.publicKeySha256) {
            "Empreinte de clé publique incohérente dans le fichier de sauvegarde."
        }

        return LoadedOwnerVault(
            publicKey = publicKey,
            privateKey = privateKey,
            publicKeySpkiBase64 = vault.publicKeySpkiBase64,
            publicKeySha256 = computedSha,
            createdAtMillis = vault.createdAtMillis
        )
    }

    fun exportVaultBackup(
        vault: LoadedOwnerVault,
        backupFile: File,
        backupPassphrase: String
    ) {
        saveEncryptedVault(
            targetFile = backupFile,
            keyPair = KeyPair(vault.publicKey, vault.privateKey),
            passphrase = backupPassphrase,
            createdAtMillis = vault.createdAtMillis
        )
    }

    fun signPermanentLicense(
        privateKey: PrivateKey,
        installId: String,
        deviceFingerprint: String,
        applicationId: String = DEFAULT_APPLICATION_ID,
        issuedAtMillis: Long = System.currentTimeMillis()
    ): Pair<String, SignedLicensePayload> {
        val cleanInstallId = installId.trim().uppercase()
        val cleanFp = deviceFingerprint.trim()
        require(cleanInstallId.isNotBlank()) { "L'identifiant d'installation est obligatoire." }
        require(cleanFp.length >= 20) { "L'empreinte cryptographique du téléphone est invalide ou incomplète." }

        val payload = SignedLicensePayload(
            v = 1,
            appId = applicationId.trim(),
            installId = cleanInstallId,
            deviceFp = cleanFp,
            status = "ACTIVE",
            licenseType = "PERMANENT",
            issuedAt = issuedAtMillis,
            expiresAt = null
        )
        val payloadJson = compactJson.encodeToString(SignedLicensePayload.serializer(), payload)
        val payloadB64 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payloadJson.toByteArray(Charsets.UTF_8))

        val signer = Signature.getInstance(SIGNATURE_ALGORITHM)
        signer.initSign(privateKey)
        signer.update(payloadB64.toByteArray(Charsets.UTF_8))
        val sigB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign())

        return "$LICENSE_PREFIX.$payloadB64.$sigB64" to payload
    }

    fun verifyLicenseWithPublicKey(
        licenseKey: String,
        publicKey: PublicKey
    ): SignedLicensePayload {
        val parts = licenseKey.trim().split('.')
        require(parts.size == 3 && parts[0] == LICENSE_PREFIX) { "Format TNG1 invalide." }
        val payloadB64 = parts[1]
        val sigBytes = Base64.getUrlDecoder().decode(parts[2])
        val verifier = Signature.getInstance(SIGNATURE_ALGORITHM)
        verifier.initVerify(publicKey)
        verifier.update(payloadB64.toByteArray(Charsets.UTF_8))
        require(verifier.verify(sigBytes)) { "Signature ECDSA P-256 invalide." }
        val payloadBytes = Base64.getUrlDecoder().decode(payloadB64)
        return compactJson.decodeFromString(SignedLicensePayload.serializer(), String(payloadBytes, Charsets.UTF_8))
    }

    fun parseActivationRequestText(rawMessage: String): ParsedActivationRequest? {
        val idRegex = Regex("""(?:ID\s*d['’]installation\s*:?\s*)(TNG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4})""", RegexOption.IGNORE_CASE)
        val fpRegex = Regex("""(?:Empreinte\s*t[ée]l[ée]phone\s*:?\s*)([A-Za-z0-9_-]{20,})""", RegexOption.IGNORE_CASE)
        val idMatch = idRegex.find(rawMessage)?.groupValues?.getOrNull(1)?.uppercase() ?: return null
        val fpMatch = fpRegex.find(rawMessage)?.groupValues?.getOrNull(1) ?: return null
        return ParsedActivationRequest(idMatch, fpMatch)
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(encoded, "AES")
    }
}
