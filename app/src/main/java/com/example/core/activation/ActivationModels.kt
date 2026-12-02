package com.example.core.activation

import kotlinx.serialization.Serializable

enum class ActivationSource {
    NONE,
    OWNER_LICENSE,
    LEGACY_V4_MIGRATION
}

enum class LicenseRejectionReason {
    EMPTY_KEY,
    MALFORMED_FORMAT,
    UNSUPPORTED_VERSION,
    INVALID_SIGNATURE,
    WRONG_APPLICATION_ID,
    WRONG_INSTALL_ID,
    WRONG_DEVICE_FINGERPRINT,
    INVALID_LICENSE_STATUS,
    NON_PERMANENT_OR_EXPIRED,
    KEYSTORE_BINDING_ERROR
}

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

sealed class ActivationVerificationResult {
    data class Valid(
        val payload: SignedLicensePayload,
        val normalizedKey: String
    ) : ActivationVerificationResult()

    data class Invalid(
        val reason: LicenseRejectionReason,
        val message: String
    ) : ActivationVerificationResult()
}

data class DeviceKeyBinding(
    val alias: String,
    val publicKeyEncodedBase64: String,
    val deviceFingerprint: String
)

data class ActivationState(
    val isInitialized: Boolean = false,
    val isActivated: Boolean = false,
    val activationSource: ActivationSource = ActivationSource.NONE,
    val installId: String = "",
    val deviceFingerprint: String = "",
    val activatedAtMillis: Long? = null,
    val issuedAtMillis: Long? = null,
    val licenseType: String = "PERMANENT",
    val statusMessage: String? = null
)

@Serializable
data class StoredActivationRecord(
    val schemaVersion: Int = 1,
    val migrationV5Evaluated: Boolean = true,
    val installId: String,
    val deviceFp: String,
    val isActivated: Boolean,
    val activationSource: String,
    val licenseKey: String? = null,
    val activatedAtMillis: Long? = null,
    val issuedAtMillis: Long? = null,
    val applicationId: String
)
