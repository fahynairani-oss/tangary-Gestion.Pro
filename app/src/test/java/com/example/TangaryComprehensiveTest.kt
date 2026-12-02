package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.currency.AriaryFormatter
import com.example.core.date.TangaryDate
import com.example.core.date.TangaryDateUtil
import com.example.core.export.BackupManager
import com.example.core.export.ReportExporter
import com.example.core.export.ReportPayload
import com.example.core.export.ReportTableSection
import com.example.core.notifications.NotificationHelper
import com.example.core.security.SecurityManager
import com.example.data.local.DatabaseInitializer
import com.example.data.local.TangaryDatabase
import com.example.data.local.entity.*
import com.example.data.repository.TangaryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TangaryComprehensiveTest {

    private lateinit var context: Context
    private lateinit var db: TangaryDatabase
    private lateinit var repo: TangaryRepository

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TangaryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        DatabaseInitializer.ensureInitialized(db)
        repo = TangaryRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `calendrier demarre a la date du telephone et gere annees bissextiles et navigation multi-annees`() {
        val initial = TangaryDateUtil.initialCalendarDate()
        assertEquals(TangaryDateUtil.today(), initial)

        assertTrue(TangaryDateUtil.isLeapYear(2024))
        assertTrue(TangaryDateUtil.isLeapYear(2028))
        assertTrue(TangaryDateUtil.isLeapYear(2000))
        assertFalse(TangaryDateUtil.isLeapYear(2027))
        assertFalse(TangaryDateUtil.isLeapYear(2100))

        assertEquals(29, TangaryDateUtil.daysInMonth(2028, 2))
        assertEquals(28, TangaryDateUtil.daysInMonth(2027, 2))
        assertEquals(28, TangaryDateUtil.daysInMonth(2100, 2))

        val leapDay = TangaryDate(2028, 2, 29)
        val nextYear = leapDay.plusYears(1)
        assertEquals(TangaryDate(2029, 2, 28), nextYear)
        val prevYear = leapDay.plusYears(-5)
        assertEquals(TangaryDate(2023, 2, 28), prevYear)
    }

    @Test
    fun `creation evenements et recurrence annuelle sur plusieurs annees`() = runTest {
        val orgs = repo.organizationsFlow.first()
        val personnel = orgs.first { it.code == "PERSONNEL" }

        repo.saveEvent(
            EventEntity(
                title = "Assemblée Générale",
                dateEpochDay = TangaryDate(2027, 3, 15).toEpochDay(),
                recurrenceRule = "ANNUEL",
                organizationId = personnel.id
            )
        )
        val events = repo.eventsFlow.first()
        assertEquals(1, events.size)

        val expanded = repo.expandEventsForRange(
            events,
            TangaryDate(2027, 1, 1).toEpochDay(),
            TangaryDate(2029, 12, 31).toEpochDay()
        )
        assertEquals(3, expanded.size)
        assertEquals(2027, expanded[0].first.year)
        assertEquals(2028, expanded[1].first.year)
        assertEquals(2029, expanded[2].first.year)
    }

    @Test
    fun `isolation stricte des organisations - operations personnelles ne modifient jamais Eglise Ecole ou Associations`() = runTest {
        val orgs = repo.organizationsFlow.first()
        val personnel = orgs.first { it.code == "PERSONNEL" }
        val eglise = orgs.first { it.code == "EGLISE" }
        val ecole = orgs.first { it.code == "ECOLE" }
        val assoc = orgs.first { it.code == "ASSOCIATIONS" }

        val accounts = repo.accountsFlow.first()
        val accPerso = accounts.first { it.organizationId == personnel.id }
        val accEglise = accounts.first { it.organizationId == eglise.id }
        val accEcole = accounts.first { it.organizationId == ecole.id }
        val accAssoc = accounts.first { it.organizationId == assoc.id }

        // Opération personnelle : +500 000 Ar puis -125 000 Ar
        repo.recordTransaction(
            TransactionEntity(
                organizationId = personnel.id,
                accountId = accPerso.id,
                type = "RECETTE",
                dateEpochDay = TangaryDate(2027, 2, 10).toEpochDay(),
                amountAr = 500_000L,
                category = "Salaire",
                motif = "Salaire Février"
            )
        )
        repo.recordTransaction(
            TransactionEntity(
                organizationId = personnel.id,
                accountId = accPerso.id,
                type = "DEPENSE",
                dateEpochDay = TangaryDate(2027, 2, 12).toEpochDay(),
                amountAr = 125_000L,
                category = "Foyer",
                motif = "Courses"
            )
        )

        val updated = repo.accountsFlow.first()
        assertEquals(375_000L, updated.first { it.id == accPerso.id }.currentBalanceAr)
        assertEquals(0L, updated.first { it.id == accEglise.id }.currentBalanceAr)
        assertEquals(0L, updated.first { it.id == accEcole.id }.currentBalanceAr)
        assertEquals(0L, updated.first { it.id == accAssoc.id }.currentBalanceAr)

        // Tentative de mélange inter-organisation doit échouer
        var exceptionThrown = false
        try {
            repo.recordTransaction(
                TransactionEntity(
                    organizationId = eglise.id,
                    accountId = accPerso.id,
                    type = "RECETTE",
                    dateEpochDay = TangaryDate(2027, 2, 14).toEpochDay(),
                    amountAr = 10_000L,
                    category = "Offrande",
                    motif = "Mélange interdit"
                )
            )
        } catch (_: IllegalArgumentException) {
            exceptionThrown = true
        }
        assertTrue("Le mélange de comptes inter-organisations doit être bloqué", exceptionThrown)
    }

    @Test
    fun `transferts internes et inter-organisations sans fausse recette ni depense`() = runTest {
        val orgs = repo.organizationsFlow.first()
        val personnel = orgs.first { it.code == "PERSONNEL" }
        val assoc = orgs.first { it.code == "ASSOCIATIONS" }
        val caissePerso = repo.accountsFlow.first().first { it.organizationId == personnel.id }
        val banquePersoId = repo.createAccount(personnel.id, "Banque BNI", "BANQUE", 1_000_000L)
        val caisseAssoc = repo.accountsFlow.first().first { it.organizationId == assoc.id }

        // Transfert interne : 300 000 Ar de Banque Perso -> Caisse Perso
        repo.executeTransfer(
            sourceAccountId = banquePersoId,
            destinationAccountId = caissePerso.id,
            amountAr = 300_000L,
            dateEpochDay = TangaryDate(2027, 4, 1).toEpochDay(),
            motif = "Retrait pour caisse",
            crossOrgValidated = false
        )

        val accountsAfterInternal = repo.accountsFlow.first()
        assertEquals(700_000L, accountsAfterInternal.first { it.id == banquePersoId }.currentBalanceAr)
        assertEquals(300_000L, accountsAfterInternal.first { it.id == caissePerso.id }.currentBalanceAr)
        assertEquals(0, repo.transactionsFlow.first().size)

        // Transfert inter-organisations non validé doit échouer
        var blocked = false
        try {
            repo.executeTransfer(
                sourceAccountId = caissePerso.id,
                destinationAccountId = caisseAssoc.id,
                amountAr = 50_000L,
                dateEpochDay = TangaryDate(2027, 4, 2).toEpochDay(),
                motif = "Don personnel",
                crossOrgValidated = false
            )
        } catch (_: IllegalStateException) {
            blocked = true
        }
        assertTrue(blocked)

        // Avec validation explicite
        repo.executeTransfer(
            sourceAccountId = caissePerso.id,
            destinationAccountId = caisseAssoc.id,
            amountAr = 50_000L,
            dateEpochDay = TangaryDate(2027, 4, 2).toEpochDay(),
            motif = "Contribution validée",
            crossOrgValidated = true
        )
        val finalAccs = repo.accountsFlow.first()
        assertEquals(250_000L, finalAccs.first { it.id == caissePerso.id }.currentBalanceAr)
        assertEquals(50_000L, finalAccs.first { it.id == caisseAssoc.id }.currentBalanceAr)
    }

    @Test
    fun `dettes et creances mettent a jour les soldes et statuts correctement`() = runTest {
        val ecole = repo.organizationsFlow.first().first { it.code == "ECOLE" }
        val accId = repo.createAccount(ecole.id, "Compte École", "BANQUE", 1_000_000L)

        val debtId = repo.saveDebt(
            DebtEntity(
                organizationId = ecole.id,
                creditorName = "Fournisseur Tables",
                motif = "Achat bancs",
                principalAmountAr = 400_000L,
                interestAmountAr = 20_000L,
                startEpochDay = TangaryDate(2027, 1, 10).toEpochDay(),
                dueEpochDay = TangaryDate(2027, 3, 10).toEpochDay()
            )
        )
        repo.recordDebtPayment(debtId, 420_000L, accId, TangaryDate(2027, 2, 10).toEpochDay())

        val debt = repo.debtsFlow.first().first { it.id == debtId }
        assertEquals("SOLDE", debt.status)
        assertEquals(0L, debt.remainingAr)
        assertEquals(580_000L, repo.accountsFlow.first().first { it.id == accId }.currentBalanceAr)

        val recId = repo.saveReceivable(
            ReceivableEntity(
                organizationId = ecole.id,
                debtorName = "Parent Élève",
                motif = "Écolage T1",
                principalAmountAr = 150_000L,
                startEpochDay = TangaryDate(2027, 1, 5).toEpochDay(),
                dueEpochDay = TangaryDate(2027, 2, 5).toEpochDay()
            )
        )
        repo.recordReceivableCollection(recId, 150_000L, accId, TangaryDate(2027, 2, 1).toEpochDay())
        val rec = repo.receivablesFlow.first().first { it.id == recId }
        assertEquals("RECOUVRE", rec.status)
        assertEquals(730_000L, repo.accountsFlow.first().first { it.id == accId }.currentBalanceAr)
    }

    @Test
    fun `budgets previsions comparaison sans double comptage et plans d action`() = runTest {
        val eglise = repo.organizationsFlow.first().first { it.code == "EGLISE" }
        val acc = repo.accountsFlow.first().first { it.organizationId == eglise.id }
        repo.recordTransaction(
            TransactionEntity(
                organizationId = eglise.id,
                accountId = acc.id,
                type = "RECETTE",
                dateEpochDay = TangaryDate(2027, 1, 1).toEpochDay(),
                amountAr = 2_000_000L,
                category = "Offrandes",
                motif = "Fonds initial"
            )
        )

        repo.upsertAnnualBudget(
            AnnualBudgetEntity(
                organizationId = eglise.id,
                year = 2027,
                title = "Budget Église 2027",
                plannedRevenueAr = 5_000_000L,
                plannedExpenseAr = 3_000_000L
            )
        )

        val planId = repo.saveFinancialPlan(
            FinancialPlanEntity(
                organizationId = eglise.id,
                year = 2027,
                name = "Réfection toiture",
                nature = "DEPENSE",
                motif = "Entretien temple",
                plannedAmountAr = 1_000_000L,
                m01 = 500_000L,
                m04 = 500_000L
            )
        )

        repo.recordTransaction(
            TransactionEntity(
                organizationId = eglise.id,
                accountId = acc.id,
                type = "DEPENSE",
                dateEpochDay = TangaryDate(2027, 1, 20).toEpochDay(),
                amountAr = 600_000L,
                category = "Matériel",
                motif = "Tôles",
                financialPlanId = planId
            )
        )

        val comparisons = repo.computePlanComparisons(
            repo.financialPlansFlow.first(),
            repo.transactionsFlow.first()
        )
        assertEquals(1, comparisons.size)
        assertEquals(600_000L, comparisons[0].realizedAmountAr)
        assertEquals(-400_000L, comparisons[0].varianceAr)
        assertEquals(60, comparisons[0].realizationPercent)

        repo.saveActionPlan(
            ActionPlanEntity(
                organizationId = eglise.id,
                title = "Campagne sociale",
                budgetAr = 250_000L,
                startEpochDay = TangaryDate(2027, 5, 1).toEpochDay(),
                dueEpochDay = TangaryDate(2027, 6, 1).toEpochDay()
            )
        )
        assertEquals(1, repo.actionPlansFlow.first().size)
    }

    @Test
    fun `rapports pdf xlsx csv generes hors ligne et non vides`() {
        val payload = ReportPayload(
            reportTitle = "Bilan Test 2027",
            subtitle = "Test unitaire",
            organizationScope = "PERSONNEL",
            summaryMetrics = listOf("Recettes" to AriaryFormatter.format(500_000L)),
            sections = listOf(
                ReportTableSection(
                    title = "Opérations",
                    headers = listOf("Date", "Motif", "Montant"),
                    rows = listOf(listOf("01/01/2027", "Test Ariary", "500 000 Ar"))
                )
            )
        )

        val pdf = ReportExporter.exportToPdf(context, payload, "test_rapport")
        val csv = ReportExporter.exportToCsv(context, payload, "test_rapport")
        val xlsx = ReportExporter.exportToXlsx(context, payload, "test_rapport")

        assertTrue(pdf.exists() && pdf.length() > 100L)
        assertTrue(csv.exists() && csv.readText().contains("Test Ariary"))
        assertTrue(xlsx.exists() && xlsx.length() > 200L)
    }

    @Test
    fun `sauvegarde chiffree aes256 restauration complete et securite pin`() = runTest {
        // Test PIN PBKDF2
        val salt = SecurityManager.generateSaltBase64()
        val hash = SecurityManager.hashPin("270927", salt)
        assertTrue(SecurityManager.verifyPin("270927", salt, hash))
        assertFalse(SecurityManager.verifyPin("000000", salt, hash))

        // Ajout données + sauvegarde chiffrée
        val perso = repo.organizationsFlow.first().first { it.code == "PERSONNEL" }
        val acc = repo.accountsFlow.first().first { it.organizationId == perso.id }
        repo.recordTransaction(
            TransactionEntity(
                organizationId = perso.id,
                accountId = acc.id,
                type = "RECETTE",
                dateEpochDay = TangaryDate(2027, 7, 1).toEpochDay(),
                amountAr = 990_000L,
                category = "Honoraires",
                motif = "Mission Tangary"
            )
        )

        val backupFile: File = BackupManager.createEncryptedBackupFile(context, db, "MonMotDePasse2027")
        assertTrue(backupFile.exists() && backupFile.length() > 50L)

        // Mauvais mot de passe rejeté
        var wrongPassFailed = false
        try {
            BackupManager.restoreFromEncryptedBytes(db, backupFile.readBytes(), "MauvaisMotDePasse")
        } catch (_: Exception) {
            wrongPassFailed = true
        }
        assertTrue(wrongPassFailed)

        // Effacer la transaction puis restaurer avec le bon mot de passe
        val txId = repo.transactionsFlow.first().first().id
        repo.deleteTransaction(txId)
        assertEquals(0, repo.transactionsFlow.first().size)

        val restoredSnapshot = BackupManager.restoreFromEncryptedBytes(db, backupFile.readBytes(), "MonMotDePasse2027")
        assertEquals(1, restoredSnapshot.transactions.size)
        assertEquals(990_000L, repo.accountsFlow.first().first { it.id == acc.id }.currentBalanceAr)
    }

    @Test
    fun `notifications canaux locaux et rappels room persistent`() = runTest {
        NotificationHelper.createChannels(context)
        val id = repo.insertReminder(
            ReminderEntity(
                title = "Rappel test",
                message = "Échéance 2027",
                reminderType = "RDV",
                triggerAtMillis = 1_000L
            )
        )
        val due = db.workDao().getDueReminders(2_000L)
        assertTrue(due.any { it.id == id })
    }
}
