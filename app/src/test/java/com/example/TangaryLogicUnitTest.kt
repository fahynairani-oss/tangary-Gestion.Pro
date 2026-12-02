package com.example

import com.example.core.currency.AriaryFormatter
import com.example.core.date.TangaryDate
import com.example.core.date.TangaryDateUtil
import com.example.core.export.ReportExporter
import com.example.core.export.ReportPayload
import com.example.core.export.ReportTableSection
import com.example.core.security.SecurityManager
import com.example.data.local.dao.FullBackupSnapshot
import com.example.data.local.entity.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Tests unitaires complets (100 % hors ligne JVM) couvrant le cahier des charges Section 22.
 */
class TangaryLogicUnitTest {

    @Test
    fun `calendrier demarre a la date du telephone avec annees bissextiles et navigation libre`() {
        val today = TangaryDateUtil.today()
        val initial = TangaryDateUtil.initialCalendarDate()
        assertEquals(today, initial)
        assertEquals(today.year, TangaryDateUtil.currentYear())

        assertTrue(TangaryDateUtil.isLeapYear(2024))
        assertTrue(TangaryDateUtil.isLeapYear(2028))
        assertTrue(TangaryDateUtil.isLeapYear(2000))
        assertFalse(TangaryDateUtil.isLeapYear(2027))
        assertFalse(TangaryDateUtil.isLeapYear(2100))

        assertEquals(29, TangaryDateUtil.daysInMonth(2028, 2))
        assertEquals(28, TangaryDateUtil.daysInMonth(2027, 2))
        assertEquals(28, TangaryDateUtil.daysInMonth(2100, 2))

        // Navigation avant/après 2027
        val d2028 = TangaryDate(2028, 2, 29)
        assertEquals(TangaryDate(2029, 2, 28), d2028.plusYears(1))
        assertEquals(TangaryDate(2020, 2, 29), d2028.plusYears(-8))

        // Vérification round-trip epochDay
        val d = TangaryDate(2027, 11, 27)
        assertEquals(d, TangaryDateUtil.fromEpochDay(d.toEpochDay()))
    }

    @Test
    fun `formatage et parsing entier Ariary sans virgule flottante`() {
        assertEquals("1 250 000 Ar", AriaryFormatter.format(1_250_000L).replace('\u00A0', ' ').replace('\u202F', ' '))
        assertEquals(1250000L, AriaryFormatter.parseToLong("1 250 000 Ar"))
        assertEquals(50000L, AriaryFormatter.parseToLong("50000 MGA"))
        assertNull(AriaryFormatter.parseToLong(""))
    }

    @Test
    fun `securite PIN PBKDF2 et chiffrement AES-256-GCM sauvegarde portable`() {
        val salt = SecurityManager.generateSaltBase64()
        val hash = SecurityManager.hashPin("270927", salt)
        assertTrue(SecurityManager.verifyPin("270927", salt, hash))
        assertFalse(SecurityManager.verifyPin("123456", salt, hash))

        val snapshot = FullBackupSnapshot(
            owner = listOf(OwnerEntity(fullName = "Propriétaire Test")),
            organizations = listOf(
                OrganizationEntity(id = 1L, code = "PERSONNEL", name = "PERSONNEL", type = "PERSONNEL"),
                OrganizationEntity(id = 2L, code = "EGLISE", name = "ÉGLISE", type = "EGLISE")
            ),
            transactions = listOf(
                TransactionEntity(
                    id = 10L,
                    organizationId = 1L,
                    accountId = 1L,
                    type = "RECETTE",
                    dateEpochDay = TangaryDate(2027, 5, 10).toEpochDay(),
                    amountAr = 750_000L,
                    category = "Salaire",
                    motif = "Test sauvegarde"
                )
            )
        )
        val json = Json { encodeDefaults = true }
        val rawBytes = json.encodeToString(FullBackupSnapshot.serializer(), snapshot).toByteArray(Charsets.UTF_8)
        val encrypted = SecurityManager.encryptWithPassphrase(rawBytes, "TangarySecret2027")

        // Vérifie que le mot de passe erroné échoue
        var failed = false
        try {
            SecurityManager.decryptWithPassphrase(encrypted, "MauvaisPass")
        } catch (_: Exception) {
            failed = true
        }
        assertTrue(failed)

        // Vérifie le déchiffrement avec le bon mot de passe
        val decrypted = SecurityManager.decryptWithPassphrase(encrypted, "TangarySecret2027")
        val restored = json.decodeFromString(FullBackupSnapshot.serializer(), String(decrypted, Charsets.UTF_8))
        assertEquals(2, restored.organizations.size)
        assertEquals(750_000L, restored.transactions.first().amountAr)
    }

    @Test
    fun `planification financiere repartition trimestrielle et ecarts`() {
        val plan = FinancialPlanEntity(
            id = 1L,
            organizationId = 2L,
            year = 2027,
            name = "Équipement École",
            nature = "DEPENSE",
            motif = "Tables & chaises",
            plannedAmountAr = 1_200_000L,
            m01 = 100_000L, m02 = 100_000L, m03 = 100_000L,
            m04 = 100_000L, m05 = 100_000L, m06 = 100_000L,
            m07 = 100_000L, m08 = 100_000L, m09 = 100_000L,
            m10 = 100_000L, m11 = 100_000L, m12 = 100_000L
        )
        assertEquals(300_000L, plan.q1PlannedAr)
        assertEquals(300_000L, plan.q2PlannedAr)
        assertEquals(300_000L, plan.q3PlannedAr)
        assertEquals(300_000L, plan.q4PlannedAr)
        assertEquals(12, plan.monthlyValues().size)
    }

    @Test
    fun `dettes et creances calculent correctement les soldes restants`() {
        val debt = DebtEntity(
            organizationId = 1L,
            creditorName = "Banque",
            motif = "Prêt matériel",
            principalAmountAr = 500_000L,
            interestAmountAr = 50_000L,
            paidAmountAr = 200_000L,
            startEpochDay = 20000L,
            dueEpochDay = 20100L
        )
        assertEquals(550_000L, debt.totalDueAr)
        assertEquals(350_000L, debt.remainingAr)

        val rec = ReceivableEntity(
            organizationId = 3L,
            debtorName = "Membre",
            motif = "Avance",
            principalAmountAr = 100_000L,
            collectedAmountAr = 40_000L,
            startEpochDay = 20000L,
            dueEpochDay = 20030L
        )
        assertEquals(60_000L, rec.remainingAr)
    }

    @Test
    fun `rappel tache programme exactement une semaine avant la date d execution`() {
        val cal = java.util.GregorianCalendar()

        // Cas standard : exécution 2027-05-15 -> rappel 2027-05-08 à 08:00
        val startStandard = TangaryDate(2027, 5, 15).toEpochDay()
        cal.timeInMillis = TangaryDateUtil.taskOneWeekBeforeReminderMillis(startStandard)
        assertEquals(2027, cal.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.MAY, cal.get(java.util.Calendar.MONTH))
        assertEquals(8, cal.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(8, cal.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(java.util.Calendar.MINUTE))

        // Cas passage d'année : exécution 2027-01-03 -> rappel 2026-12-27
        val startNewYear = TangaryDate(2027, 1, 3).toEpochDay()
        cal.timeInMillis = TangaryDateUtil.taskOneWeekBeforeReminderMillis(startNewYear)
        assertEquals(2026, cal.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.DECEMBER, cal.get(java.util.Calendar.MONTH))
        assertEquals(27, cal.get(java.util.Calendar.DAY_OF_MONTH))

        // Cas année bissextile : exécution 2028-03-04 -> rappel 2028-02-26 (car Février 2028 a 29 jours)
        val startLeap = TangaryDate(2028, 3, 4).toEpochDay()
        cal.timeInMillis = TangaryDateUtil.taskOneWeekBeforeReminderMillis(startLeap)
        assertEquals(2028, cal.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.FEBRUARY, cal.get(java.util.Calendar.MONTH))
        assertEquals(26, cal.get(java.util.Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `identite applicationId et increment versionCode pour mise a jour v1_2`() {
        assertEquals("com.aistudio.tangarygestion.ktgpvw", BuildConfig.APPLICATION_ID)
        assertEquals(5, BuildConfig.VERSION_CODE)
        assertEquals("1.2", BuildConfig.VERSION_NAME)
    }

    @Test
    fun `sauvegarde tangary v1 reste compatible et preserve les documents locaux`() {
        val v1Snapshot = FullBackupSnapshot(
            schemaVersion = 1,
            owner = listOf(OwnerEntity(fullName = "Propriétaire Existant")),
            organizations = listOf(OrganizationEntity(id = 1L, code = "PERSONNEL", name = "PERSONNEL", type = "PERSONNEL")),
            documents = listOf(
                DocumentEntity(
                    id = 42L,
                    title = "Facture Solaire",
                    docType = "JUSTIFICATIF",
                    localFilePath = "/data/user/0/com.aistudio.tangarygestion.ktgpvw/files/documents/170000_facture.pdf",
                    mimeType = "application/pdf",
                    fileSizeBytes = 12_400L,
                    organizationId = 1L
                )
            )
        )
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val encoded = json.encodeToString(FullBackupSnapshot.serializer(), v1Snapshot).toByteArray(Charsets.UTF_8)
        val encrypted = SecurityManager.encryptWithPassphrase(encoded, "PassV1Compat")

        val decoded = com.example.core.export.BackupManager.decodeAndValidateSnapshot(encrypted, "PassV1Compat")
        assertEquals(1, decoded.schemaVersion)
        assertEquals("Propriétaire Existant", decoded.owner.first().fullName)
        assertEquals(1, decoded.documents.size)
        assertEquals("Facture Solaire", decoded.documents.first().title)

        // Vérification non destructive de l'intégrité
        val report = com.example.core.export.BackupManager.verifyBackupIntegrity(encrypted, "PassV1Compat")
        assertEquals(1, report.schemaVersion)
        assertEquals(1, report.organizationsCount)
        assertEquals(1, report.documentsCount)

        // Un mot de passe incorrect doit échouer sans modifier la base
        var badPassFailed = false
        try {
            com.example.core.export.BackupManager.verifyBackupIntegrity(encrypted, "WrongPass")
        } catch (_: Exception) {
            badPassFailed = true
        }
        assertTrue(badPassFailed)

        // Un schéma futur (> CURRENT_DB_VERSION) est refusé proprement sans écraser la base
        val futureSnapshot = v1Snapshot.copy(schemaVersion = 99)
        val futureEnc = SecurityManager.encryptWithPassphrase(
            json.encodeToString(FullBackupSnapshot.serializer(), futureSnapshot).toByteArray(Charsets.UTF_8),
            "PassV1Compat"
        )
        var rejected = false
        try {
            com.example.core.export.BackupManager.decodeAndValidateSnapshot(futureEnc, "PassV1Compat")
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun `lecture user_version SQLite et enregistrement migrations Room non destructives`() {
        val tempDb = Files.createTempFile("tangary_header_test", ".db").toFile()
        try {
            val header = ByteArray(100)
            "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
            // user_version = 1 en big-endian aux octets 60..63
            header[60] = 0
            header[61] = 0
            header[62] = 0
            header[63] = 1
            tempDb.writeBytes(header)

            assertEquals(1, com.example.data.local.DatabaseSafetyBackup.readSqliteUserVersion(tempDb))
            assertTrue(com.example.data.local.TangaryDatabase.ALL_MIGRATIONS.isNotEmpty())
            assertEquals(1, com.example.data.local.TangaryDatabase.CURRENT_DB_VERSION)
        } finally {
            tempDb.delete()
        }
    }

    @Test
    fun `schema Room exporte contient les 23 tables de tangary_gestion_pro`() {
        val schemaFile = File("schemas/com.example.data.local.TangaryDatabase/1.json")
            .let { if (it.exists()) it else File("app/schemas/com.example.data.local.TangaryDatabase/1.json") }
        assertTrue("Le schéma Room 1.json doit exister", schemaFile.exists())
        val content = schemaFile.readText(Charsets.UTF_8)
        val expectedTables = listOf(
            "owner", "organizations", "categories", "audit_logs",
            "financial_accounts", "transactions", "transfers", "debts", "receivables",
            "annual_budgets", "financial_plans", "action_plans", "projects", "project_activities",
            "contacts", "locations", "events", "tasks", "meetings", "participants",
            "notes", "documents", "reminders"
        )
        expectedTables.forEach { table ->
            assertTrue("Table manquante dans 1.json: $table", content.contains("\"tableName\": \"$table\""))
        }
    }

    @Test
    fun `dashboard analytics calcule KPI reels Ariary et isole strictement les organisations`() {
        val anchor = TangaryDate(2027, 6, 15)
        val today = TangaryDate(2027, 6, 15)
        val accounts = listOf(
            FinancialAccountEntity(id = 1L, organizationId = 1L, name = "Caisse Perso", accountType = "CAISSE", currentBalanceAr = 500_000L),
            FinancialAccountEntity(id = 2L, organizationId = 2L, name = "Banque Église", accountType = "BANQUE", currentBalanceAr = 2_000_000L)
        )
        val txs = listOf(
            TransactionEntity(
                id = 1L, organizationId = 1L, accountId = 1L, type = "RECETTE",
                dateEpochDay = TangaryDate(2027, 6, 5).toEpochDay(), amountAr = 300_000L,
                category = "Salaire", motif = "Paie juin"
            ),
            TransactionEntity(
                id = 2L, organizationId = 1L, accountId = 1L, type = "DEPENSE",
                dateEpochDay = TangaryDate(2027, 6, 10).toEpochDay(), amountAr = 100_000L,
                category = "Alimentation", motif = "Courses"
            ),
            TransactionEntity(
                id = 3L, organizationId = 2L, accountId = 2L, type = "RECETTE",
                dateEpochDay = TangaryDate(2027, 6, 12).toEpochDay(), amountAr = 900_000L,
                category = "Offrandes", motif = "Collecte"
            ),
            TransactionEntity(
                id = 4L, organizationId = 1L, accountId = 1L, type = "RECETTE",
                dateEpochDay = TangaryDate(2027, 5, 10).toEpochDay(), amountAr = 200_000L,
                category = "Salaire", motif = "Paie mai"
            )
        )
        val budgets = listOf(
            AnnualBudgetEntity(id = 1L, organizationId = 1L, year = 2027, title = "Budget 2027", plannedRevenueAr = 3_000_000L, plannedExpenseAr = 1_000_000L)
        )
        val tasks = listOf(
            TaskEntity(id = 1L, organizationId = 1L, title = "T1", startEpochDay = today.toEpochDay(), dueEpochDay = today.toEpochDay() + 2, status = "TERMINE"),
            TaskEntity(id = 2L, organizationId = 1L, title = "T2", startEpochDay = today.toEpochDay(), dueEpochDay = today.toEpochDay() - 1, status = "A_FAIRE"),
            TaskEntity(id = 3L, organizationId = 2L, title = "T3", startEpochDay = today.toEpochDay(), dueEpochDay = today.toEpochDay() + 5, status = "EN_COURS")
        )

        // Vue strictement isolée sur organisation 1
        val org1Metrics = com.example.core.dashboard.DashboardAnalytics.computeMetrics(
            orgScopeId = 1L,
            selectedYear = 2027,
            anchorDate = anchor,
            today = today,
            period = com.example.core.dashboard.DashboardPeriod.MONTH,
            customStartEpochDay = null,
            customEndEpochDay = null,
            accounts = accounts,
            transactions = txs,
            debts = emptyList(),
            receivables = emptyList(),
            annualBudgets = budgets,
            events = emptyList(),
            tasks = tasks,
            projects = emptyList(),
            projectActivities = emptyList(),
            meetings = emptyList()
        )
        assertEquals(500_000L, org1Metrics.totalBalanceAr)
        assertEquals(300_000L, org1Metrics.periodRevenueAr)
        assertEquals(200_000L, org1Metrics.prevPeriodRevenueAr)
        assertEquals(100_000L, org1Metrics.periodExpenseAr)
        assertEquals(200_000L, org1Metrics.netResultAr)
        assertEquals(12, org1Metrics.monthlySeries.size)
        assertEquals(1, org1Metrics.expenseSlices.size)
        assertEquals(100f, org1Metrics.expenseSlices.first().percentage, 0.01f)
        assertEquals(10f, org1Metrics.annualBudgetSummary.executionPercent, 0.01f)
        assertEquals(1, org1Metrics.taskProductivity.completed)
        assertEquals(1, org1Metrics.taskProductivity.overdue)

        // Consolidation explicite uniquement sur demande (orgScopeId == null)
        val consolidated = com.example.core.dashboard.DashboardAnalytics.computeMetrics(
            orgScopeId = null,
            selectedYear = 2027,
            anchorDate = anchor,
            today = today,
            period = com.example.core.dashboard.DashboardPeriod.MONTH,
            customStartEpochDay = null,
            customEndEpochDay = null,
            accounts = accounts,
            transactions = txs,
            debts = emptyList(),
            receivables = emptyList(),
            annualBudgets = budgets,
            events = emptyList(),
            tasks = tasks,
            projects = emptyList(),
            projectActivities = emptyList(),
            meetings = emptyList()
        )
        assertEquals(2_500_000L, consolidated.totalBalanceAr)
        assertEquals(1_200_000L, consolidated.periodRevenueAr)

        // État vide propre
        val emptyMetrics = com.example.core.dashboard.DashboardAnalytics.computeMetrics(
            orgScopeId = 1L,
            selectedYear = 2027,
            anchorDate = anchor,
            today = today,
            period = com.example.core.dashboard.DashboardPeriod.TODAY,
            customStartEpochDay = null,
            customEndEpochDay = null,
            accounts = emptyList(),
            transactions = emptyList(),
            debts = emptyList(),
            receivables = emptyList(),
            annualBudgets = emptyList(),
            events = emptyList(),
            tasks = emptyList(),
            projects = emptyList(),
            projectActivities = emptyList(),
            meetings = emptyList()
        )
        assertEquals(0L, emptyMetrics.totalBalanceAr)
        assertTrue(emptyMetrics.expenseSlices.isEmpty())
        assertFalse(emptyMetrics.annualBudgetSummary.hasPlannedBudget)
    }

    @Test
    fun `update manager verifie manifeste compatibilite signature version et integrite SHA256`() {
        val json = """
            {
              "versionCode": 4,
              "versionName": "1.3",
              "releaseNotes": "Améliorations BI",
              "apkUrl": "https://exemple.org/tangary-1.3.apk",
              "fileSizeBytes": 12345678,
              "sha256Checksum": "abcd",
              "expectedPackageName": "com.aistudio.tangarygestion.ktgpvw"
            }
        """.trimIndent()
        val manifest = com.example.core.update.AppUpdateManager.parseManifest(json)
        assertEquals(4, manifest.versionCode)
        assertTrue(com.example.core.update.AppUpdateManager.isUpdateAvailable(manifest, currentVersionCode = 3))
        assertFalse(com.example.core.update.AppUpdateManager.isUpdateAvailable(manifest, currentVersionCode = 4))

        // Auto-check cadence 24h & URL vide refusée
        assertFalse(com.example.core.update.AppUpdateManager.shouldRunAutoCheck(
            com.example.core.update.UpdateSettings(manifestUrl = "", autoCheckEnabled = true, lastCheckEpochMillis = 0L)
        ))
        assertTrue(com.example.core.update.AppUpdateManager.shouldRunAutoCheck(
            com.example.core.update.UpdateSettings(manifestUrl = "https://exemple.org/m.json", autoCheckEnabled = true, lastCheckEpochMillis = 0L),
            nowMillis = com.example.core.update.AppUpdateManager.AUTO_CHECK_INTERVAL_MILLIS + 1000L
        ))

        val sig = "9E:5F:7E:58:58:D4:75:BF:D5:F7:91:FB:FB:7D:9F:7D:4D:11:D1:10:D3:3C:43:CF:D6:AA:26:2C:BA:F3:10:64"
        // Mise à jour valide
        val (okUp, _) = com.example.core.update.AppUpdateManager.verifyPureCompatibility(
            installedPackage = "com.aistudio.tangarygestion.ktgpvw",
            installedVersionCode = 2L,
            installedSigSha256 = sig,
            candidatePackage = "com.aistudio.tangarygestion.ktgpvw",
            candidateVersionCode = 3L,
            candidateSigSha256 = sig
        )
        assertTrue(okUp)

        // Rétrogradation bloquée
        val (okDowngrade, _) = com.example.core.update.AppUpdateManager.verifyPureCompatibility(
            installedPackage = "com.aistudio.tangarygestion.ktgpvw",
            installedVersionCode = 3L,
            installedSigSha256 = sig,
            candidatePackage = "com.aistudio.tangarygestion.ktgpvw",
            candidateVersionCode = 2L,
            candidateSigSha256 = sig
        )
        assertFalse(okDowngrade)

        // Signature différente bloquée
        val (okSigMismatch, _) = com.example.core.update.AppUpdateManager.verifyPureCompatibility(
            installedPackage = "com.aistudio.tangarygestion.ktgpvw",
            installedVersionCode = 2L,
            installedSigSha256 = sig,
            candidatePackage = "com.aistudio.tangarygestion.ktgpvw",
            candidateVersionCode = 3L,
            candidateSigSha256 = "AA:BB:CC"
        )
        assertFalse(okSigMismatch)

        // SHA-256 mismatch bloqué
        val (okShaMismatch, _) = com.example.core.update.AppUpdateManager.verifyPureCompatibility(
            installedPackage = "com.aistudio.tangarygestion.ktgpvw",
            installedVersionCode = 2L,
            installedSigSha256 = sig,
            candidatePackage = "com.aistudio.tangarygestion.ktgpvw",
            candidateVersionCode = 3L,
            candidateSigSha256 = sig,
            expectedSha256 = "deadbeef",
            actualFileSha256 = "cafebabe"
        )
        assertFalse(okShaMismatch)

        // SHA-256 fichier réel
        val tmp = Files.createTempFile("apk_hash_test", ".bin").toFile()
        try {
            tmp.writeText("tangary-v1.2")
            val hex = com.example.core.update.AppUpdateManager.computeSha256Hex(tmp)
            assertEquals(64, hex.length)
        } finally {
            tmp.delete()
        }
    }

    private fun generateTestEcP256KeyPair(): java.security.KeyPair {
        val gen = java.security.KeyPairGenerator.getInstance("EC")
        gen.initialize(java.security.spec.ECGenParameterSpec("secp256r1"), java.security.SecureRandom())
        return gen.generateKeyPair()
    }

    private fun signTestLicense(
        privateKey: java.security.PrivateKey,
        payload: com.example.core.activation.SignedLicensePayload
    ): String {
        val compact = Json { prettyPrint = false; encodeDefaults = true }
        val payloadJson = compact.encodeToString(com.example.core.activation.SignedLicensePayload.serializer(), payload)
        val payloadB64 = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payloadJson.toByteArray(Charsets.UTF_8))
        val signer = java.security.Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey)
        signer.update(payloadB64.toByteArray(Charsets.UTF_8))
        val sigB64 = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign())
        return "TNG1.$payloadB64.$sigB64"
    }

    @Test
    fun `identifiant installation aleatoire sans donnee materielle et format stable`() {
        val id1 = com.example.core.activation.ActivationPreferences.generateRandomInstallId()
        val id2 = com.example.core.activation.ActivationPreferences.generateRandomInstallId()
        val regex = Regex("^TNG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$")
        assertTrue(regex.matches(id1))
        assertTrue(regex.matches(id2))
        assertNotEquals(id1, id2)
        assertFalse(id1.contains("ktgpvw"))
    }

    @Test
    fun `verification ECDSA P256 hors ligne rejette copie alteration autre telephone et accepte licence valide`() {
        val ownerKp = generateTestEcP256KeyPair()
        val otherOwnerKp = generateTestEcP256KeyPair()
        val deviceKp1 = generateTestEcP256KeyPair()
        val deviceKp2 = generateTestEcP256KeyPair()

        val fp1 = com.example.core.activation.AndroidKeyStoreDeviceKeyProvider
            .computePublicKeyFingerprint(deviceKp1.public.encoded)
        val fp2 = com.example.core.activation.AndroidKeyStoreDeviceKeyProvider
            .computePublicKeyFingerprint(deviceKp2.public.encoded)
        val installId = "TNG-ABCD-2345-WXYZ"
        val appId = "com.aistudio.tangarygestion.ktgpvw"

        val validPayload = com.example.core.activation.SignedLicensePayload(
            v = 1,
            appId = appId,
            installId = installId,
            deviceFp = fp1,
            status = "ACTIVE",
            licenseType = "PERMANENT",
            issuedAt = 1_796_194_128_000L,
            expiresAt = null
        )
        val validKey = signTestLicense(ownerKp.private, validPayload)

        // 1. Cas nominal valide
        val ok = com.example.core.activation.ActivationCrypto.verifyLicenseKey(
            rawLicenseKey = validKey,
            expectedAppId = appId,
            expectedInstallId = installId,
            expectedDeviceFingerprint = fp1,
            ownerPublicKey = ownerKp.public
        )
        assertTrue(ok is com.example.core.activation.ActivationVerificationResult.Valid)

        // 2. Copiée sur un autre téléphone (empreinte Keystore différente) -> REFUSÉE
        val copiedDevice = com.example.core.activation.ActivationCrypto.verifyLicenseKey(
            rawLicenseKey = validKey,
            expectedAppId = appId,
            expectedInstallId = installId,
            expectedDeviceFingerprint = fp2,
            ownerPublicKey = ownerKp.public
        )
        assertTrue(copiedDevice is com.example.core.activation.ActivationVerificationResult.Invalid)
        assertEquals(
            com.example.core.activation.LicenseRejectionReason.WRONG_DEVICE_FINGERPRINT,
            (copiedDevice as com.example.core.activation.ActivationVerificationResult.Invalid).reason
        )

        // 3. Autre installId -> REFUSÉE
        val wrongInstall = com.example.core.activation.ActivationCrypto.verifyLicenseKey(
            rawLicenseKey = validKey,
            expectedAppId = appId,
            expectedInstallId = "TNG-9999-8888-7777",
            expectedDeviceFingerprint = fp1,
            ownerPublicKey = ownerKp.public
        )
        assertEquals(
            com.example.core.activation.LicenseRejectionReason.WRONG_INSTALL_ID,
            (wrongInstall as com.example.core.activation.ActivationVerificationResult.Invalid).reason
        )

        // 4. Autre applicationId -> REFUSÉE
        val wrongApp = com.example.core.activation.ActivationCrypto.verifyLicenseKey(
            rawLicenseKey = validKey,
            expectedAppId = "com.autre.app",
            expectedInstallId = installId,
            expectedDeviceFingerprint = fp1,
            ownerPublicKey = ownerKp.public
        )
        assertEquals(
            com.example.core.activation.LicenseRejectionReason.WRONG_APPLICATION_ID,
            (wrongApp as com.example.core.activation.ActivationVerificationResult.Invalid).reason
        )

        // 5. Signée par une clé privée non propriétaire -> REFUSÉE
        val forgedKey = signTestLicense(otherOwnerKp.private, validPayload)
        val forged = com.example.core.activation.ActivationCrypto.verifyLicenseKey(
            rawLicenseKey = forgedKey,
            expectedAppId = appId,
            expectedInstallId = installId,
            expectedDeviceFingerprint = fp1,
            ownerPublicKey = ownerKp.public
        )
        assertEquals(
            com.example.core.activation.LicenseRejectionReason.INVALID_SIGNATURE,
            (forged as com.example.core.activation.ActivationVerificationResult.Invalid).reason
        )

        // 6. Clé altérée -> REFUSÉE
        val tampered = validKey.dropLast(4) + "AAAA"
        val tamperedRes = com.example.core.activation.ActivationCrypto.verifyLicenseKey(
            rawLicenseKey = tampered,
            expectedAppId = appId,
            expectedInstallId = installId,
            expectedDeviceFingerprint = fp1,
            ownerPublicKey = ownerKp.public
        )
        assertTrue(tamperedRes is com.example.core.activation.ActivationVerificationResult.Invalid)

        // 7. Licence avec expiration ou type non permanent -> REFUSÉE
        val expiringKey = signTestLicense(
            ownerKp.private,
            validPayload.copy(licenseType = "TRIAL", expiresAt = 1_800_000_000_000L)
        )
        val expiringRes = com.example.core.activation.ActivationCrypto.verifyLicenseKey(
            rawLicenseKey = expiringKey,
            expectedAppId = appId,
            expectedInstallId = installId,
            expectedDeviceFingerprint = fp1,
            ownerPublicKey = ownerKp.public
        )
        assertEquals(
            com.example.core.activation.LicenseRejectionReason.NON_PERMANENT_OR_EXPIRED,
            (expiringRes as com.example.core.activation.ActivationVerificationResult.Invalid).reason
        )

        // 8. Clé vide ou malformée -> REFUSÉE
        val emptyRes = com.example.core.activation.ActivationCrypto.verifyLicenseKey(
            rawLicenseKey = "   ",
            expectedAppId = appId,
            expectedInstallId = installId,
            expectedDeviceFingerprint = fp1,
            ownerPublicKey = ownerKp.public
        )
        assertEquals(
            com.example.core.activation.LicenseRejectionReason.EMPTY_KEY,
            (emptyRes as com.example.core.activation.ActivationVerificationResult.Invalid).reason
        )
    }

    @Test
    fun `regles migration grandfathering autorisent uniquement build inferieur ou egal a 4`() {
        assertTrue(
            com.example.core.activation.LegacyInstallProbe(
                hasPreexistingDatabase = true,
                lastSeenAppVersionCode = 4,
                hasConfiguredPin = true
            ).isEligibleForGrandfathering()
        )
        assertTrue(
            com.example.core.activation.LegacyInstallProbe(
                hasPreexistingDatabase = true,
                lastSeenAppVersionCode = 0,
                hasConfiguredPin = false
            ).isEligibleForGrandfathering()
        )
        assertFalse(
            com.example.core.activation.LegacyInstallProbe(
                hasPreexistingDatabase = false,
                lastSeenAppVersionCode = 0,
                hasConfiguredPin = false
            ).isEligibleForGrandfathering()
        )
        // Si le build 5+ a déjà tourné, jamais de grandfathering rétroactif
        assertFalse(
            com.example.core.activation.LegacyInstallProbe(
                hasPreexistingDatabase = true,
                lastSeenAppVersionCode = 5,
                hasConfiguredPin = true
            ).isEligibleForGrandfathering()
        )
    }
}
