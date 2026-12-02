package com.example

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import com.example.core.activation.ActivationPreferences
import com.example.core.activation.ActivationSealCipher
import com.example.core.activation.ActivationSource
import com.example.core.activation.ActivationVerificationResult
import com.example.core.activation.AndroidKeyStoreDeviceKeyProvider
import com.example.core.activation.DeviceKeyBinding
import com.example.core.activation.DeviceKeyProvider
import com.example.core.activation.LegacyInstallProbe
import com.example.core.activation.SignedLicensePayload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ActivationRobolectricTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeDeviceKeyProvider(var keyPair: KeyPair, var usable: Boolean = true) : DeviceKeyProvider {
        override fun getOrCreateBinding(): DeviceKeyBinding {
            val encoded = keyPair.public.encoded
            return DeviceKeyBinding(
                alias = "test_device_key",
                publicKeyEncodedBase64 = Base64.getUrlEncoder().withoutPadding().encodeToString(encoded),
                deviceFingerprint = AndroidKeyStoreDeviceKeyProvider.computePublicKeyFingerprint(encoded)
            )
        }

        override fun verifyLocalPrivateKeyUsable(): Boolean = usable
    }

    private class TestXorSealCipher(private val secretTag: Byte = 0x5A) : ActivationSealCipher {
        override fun seal(plainBytes: ByteArray): ByteArray =
            plainBytes.map { (it.toInt() xor secretTag.toInt()).toByte() }.toByteArray()

        override fun unseal(cipherBytes: ByteArray): ByteArray =
            cipherBytes.map { (it.toInt() xor secretTag.toInt()).toByte() }.toByteArray()
    }

    private fun isolatedDataStore(): DataStore<Preferences> {
        val file = File(tempFolder.root, "act_${UUID.randomUUID()}.preferences_pb")
        return PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { file }
        )
    }

    private fun newEcKeyPair(): KeyPair {
        val gen = KeyPairGenerator.getInstance("EC")
        gen.initialize(ECGenParameterSpec("secp256r1"), SecureRandom())
        return gen.generateKeyPair()
    }

    private fun signPayload(ownerKeyPair: KeyPair, payload: SignedLicensePayload): String {
        val json = Json { prettyPrint = false; encodeDefaults = true }
        val payloadB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(
            json.encodeToString(SignedLicensePayload.serializer(), payload).toByteArray(Charsets.UTF_8)
        )
        val sig = Signature.getInstance("SHA256withECDSA").apply {
            initSign(ownerKeyPair.private)
            update(payloadB64.toByteArray(Charsets.UTF_8))
        }.sign()
        return "TNG1.$payloadB64.${Base64.getUrlEncoder().withoutPadding().encodeToString(sig)}"
    }

    @Test
    fun `installation neuve bloque acces et ne peut jamais declencher migration grandfathering ensuite`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val deviceProvider = FakeDeviceKeyProvider(newEcKeyPair())
        val prefs = ActivationPreferences(
            context = context,
            deviceKeyProvider = deviceProvider,
            sealCipher = TestXorSealCipher(),
            expectedAppId = BuildConfig.APPLICATION_ID,
            dataStore = isolatedDataStore()
        )

        val firstMigrated = prefs.initializeOrMigrateBeforeDbOpen(
            isPinConfigured = false,
            customProbe = LegacyInstallProbe(
                hasPreexistingDatabase = false,
                lastSeenAppVersionCode = 0,
                hasConfiguredPin = false
            )
        )
        assertFalse(firstMigrated)
        val initialState = prefs.activationStateFlow.first()
        assertTrue(initialState.isInitialized)
        assertFalse(initialState.isActivated)
        assertEquals(ActivationSource.NONE, initialState.activationSource)
        assertTrue(initialState.installId.startsWith("TNG-"))

        // Même si des données ou un PIN existent par la suite, une deuxième évaluation ne doit JAMAIS migrer
        val secondMigrated = prefs.initializeOrMigrateBeforeDbOpen(
            isPinConfigured = true,
            customProbe = LegacyInstallProbe(
                hasPreexistingDatabase = true,
                lastSeenAppVersionCode = 4,
                hasConfiguredPin = true
            )
        )
        assertFalse(secondMigrated)
        assertFalse(prefs.activationStateFlow.first().isActivated)
    }

    @Test
    fun `mise a jour depuis version 1_2 build 4 accorde licence permanente de transition sans blocage`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val deviceProvider = FakeDeviceKeyProvider(newEcKeyPair())
        val prefs = ActivationPreferences(
            context = context,
            deviceKeyProvider = deviceProvider,
            sealCipher = TestXorSealCipher(),
            expectedAppId = BuildConfig.APPLICATION_ID,
            dataStore = isolatedDataStore()
        )

        val migrated = prefs.initializeOrMigrateBeforeDbOpen(
            isPinConfigured = true,
            customProbe = LegacyInstallProbe(
                hasPreexistingDatabase = true,
                lastSeenAppVersionCode = 4,
                hasConfiguredPin = true
            )
        )
        assertTrue(migrated)

        val state = prefs.activationStateFlow.first()
        assertTrue(state.isInitialized)
        assertTrue(state.isActivated)
        assertEquals(ActivationSource.LEGACY_V4_MIGRATION, state.activationSource)
        assertEquals("PERMANENT", state.licenseType)
    }

    @Test
    fun `activation par cle signee du proprietaire reste liee au telephone et echoue si cle telephone change`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ownerKp = newEcKeyPair()
        val phone1Kp = newEcKeyPair()
        val phone2Kp = newEcKeyPair()

        val deviceProvider = FakeDeviceKeyProvider(phone1Kp)
        val prefs = ActivationPreferences(
            context = context,
            deviceKeyProvider = deviceProvider,
            sealCipher = TestXorSealCipher(),
            expectedAppId = BuildConfig.APPLICATION_ID,
            dataStore = isolatedDataStore(),
            defaultOwnerPublicKey = ownerKp.public
        )

        prefs.initializeOrMigrateBeforeDbOpen(
            isPinConfigured = false,
            customProbe = LegacyInstallProbe(false, 0, false)
        )
        val before = prefs.activationStateFlow.first()
        assertFalse(before.isActivated)

        val licenseKey = signPayload(
            ownerKp,
            SignedLicensePayload(
                v = 1,
                appId = BuildConfig.APPLICATION_ID,
                installId = before.installId,
                deviceFp = before.deviceFingerprint,
                status = "ACTIVE",
                licenseType = "PERMANENT",
                issuedAt = System.currentTimeMillis(),
                expiresAt = null
            )
        )

        val res = prefs.activateWithLicenseKey(licenseKey, ownerPublicKey = ownerKp.public)
        assertTrue(res is ActivationVerificationResult.Valid)

        val activated = prefs.activationStateFlow.first()
        assertTrue(activated.isActivated)
        assertEquals(ActivationSource.OWNER_LICENSE, activated.activationSource)

        // Simule le transfert de données vers un autre téléphone ayant une autre clé AndroidKeyStore
        deviceProvider.keyPair = phone2Kp
        val onOtherPhone = prefs.activationStateFlow.first()
        assertFalse(onOtherPhone.isActivated)
    }
}
