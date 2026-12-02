package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.TangaryApplication
import com.example.core.activation.ActivationState
import com.example.core.activation.ActivationVerificationResult
import com.example.core.dashboard.DashboardConfig
import com.example.core.dashboard.DashboardPeriod
import com.example.core.date.TangaryDate
import com.example.core.date.TangaryDateUtil
import com.example.core.export.BackupManager
import com.example.core.export.ReportExporter
import com.example.core.export.ReportPayload
import com.example.core.export.ReportTableSection
import com.example.core.notifications.NotificationHelper
import com.example.core.notifications.ReminderWorker
import com.example.core.security.SecurityManager
import com.example.core.security.SecuritySettings
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateManifest
import com.example.core.update.UpdateCheckResult
import com.example.core.update.UpdateSettings
import com.example.data.local.entity.*
import com.example.data.repository.PlanComparisonResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class TangaryUiState(
    val owner: OwnerEntity? = null,
    val organizations: List<OrganizationEntity> = emptyList(),
    val selectedOrgId: Long? = null, // null = Vue globale consolidée (Tableau de bord / Rapports)
    val activeFinanceOrgId: Long? = null, // Toujours strictement une seule organisation dans Finances
    val selectedYear: Int = TangaryDateUtil.currentYear(),
    val selectedCalendarDate: TangaryDate = TangaryDateUtil.initialCalendarDate(),
    val accounts: List<FinancialAccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val transfers: List<TransferEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val receivables: List<ReceivableEntity> = emptyList(),
    val annualBudgets: List<AnnualBudgetEntity> = emptyList(),
    val financialPlans: List<FinancialPlanEntity> = emptyList(),
    val actionPlans: List<ActionPlanEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val projectActivities: List<ProjectActivityEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val events: List<EventEntity> = emptyList(),
    val contacts: List<ContactEntity> = emptyList(),
    val locations: List<LocationEntity> = emptyList(),
    val meetings: List<MeetingEntity> = emptyList(),
    val participants: List<ParticipantEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val documents: List<DocumentEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val securitySettings: SecuritySettings = SecuritySettings(),
    val activationState: ActivationState = ActivationState(),
    val dashboardConfig: DashboardConfig = DashboardConfig(),
    val updateSettings: UpdateSettings = UpdateSettings(),
    val availableAutoUpdate: AppUpdateManifest? = null,
    val pendingFinanceTab: Int? = null,
    val pendingFinanceTxFilter: String? = null,
    val pendingTaskStatusFilter: String? = null,
    val isUnlocked: Boolean = false,
    val lastBackgroundedAtMillis: Long = 0L,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class TangaryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TangaryApplication
    private val repo = app.repository
    private val prefs = app.securityPreferences
    private val activationPrefs = app.activationPreferences
    private val dashboardPrefs = app.dashboardPreferences
    private val updatePrefs = app.updatePreferences
    private val db = app.database

    private val _selectedOrgId = MutableStateFlow<Long?>(null)
    private val _activeFinanceOrgId = MutableStateFlow<Long?>(null)
    private val _selectedYear = MutableStateFlow(TangaryDateUtil.currentYear())
    private val _selectedDate = MutableStateFlow(TangaryDateUtil.initialCalendarDate())
    private var hasManualDateSelection = false
    private val _isUnlocked = MutableStateFlow(false)
    private val _lastBackgrounded = MutableStateFlow(0L)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _availableAutoUpdate = MutableStateFlow<AppUpdateManifest?>(null)
    private val _pendingFinanceNav = MutableStateFlow<Pair<Int?, String?>>(null to null)
    private val _pendingTaskFilter = MutableStateFlow<String?>(null)
    private var startupUpdateChecked = false

    private val coreDataFlow = combine(
        repo.ownerFlow,
        repo.organizationsFlow,
        repo.categoriesFlow,
        repo.auditLogsFlow,
        prefs.settingsFlow
    ) { owner, orgs, cats, logs, sec ->
        CoreBundle(owner, orgs, cats, logs, sec)
    }

    private val financeDataFlow = combine(
        repo.accountsFlow,
        repo.transactionsFlow,
        repo.transfersFlow,
        repo.debtsFlow,
        repo.receivablesFlow
    ) { accounts, txs, transfers, debts, recs ->
        FinanceBundle(accounts, txs, transfers, debts, recs)
    }

    private val planningWorkDataFlow = combine(
        repo.annualBudgetsFlow,
        repo.financialPlansFlow,
        repo.actionPlansFlow,
        repo.projectsFlow,
        repo.projectActivitiesFlow
    ) { budgets, plans, actions, projects, activities ->
        PlanningWorkBundle(budgets, plans, actions, projects, activities)
    }

    private val agendaDirectoryFlow = combine(
        repo.tasksFlow,
        repo.eventsFlow,
        repo.contactsFlow,
        repo.locationsFlow,
        repo.meetingsFlow
    ) { tasks, events, contacts, locs, meetings ->
        AgendaDirectoryBundle(tasks, events, contacts, locs, meetings)
    }

    private val docsRemindersFlow = combine(
        repo.participantsFlow,
        repo.notesFlow,
        repo.documentsFlow,
        repo.remindersFlow
    ) { parts, notes, docs, reminders ->
        DocsRemindersBundle(parts, notes, docs, reminders)
    }

    private val selectionFlow = combine(
        _selectedOrgId,
        _activeFinanceOrgId,
        _selectedYear,
        _selectedDate,
        _isUnlocked
    ) { selOrg, finOrg, year, date, unlocked ->
        SelectionBundle(selOrg, finOrg, year, date, unlocked)
    }

    private val configAndFeedbackFlow = combine(
        dashboardPrefs.configFlow,
        updatePrefs.settingsFlow,
        _availableAutoUpdate,
        _pendingFinanceNav,
        _pendingTaskFilter
    ) { dashCfg, updCfg, availUpd, finNav, taskFilter ->
        ConfigBundle(dashCfg, updCfg, availUpd, finNav, taskFilter)
    }

    private val feedbackFlow = combine(
        _lastBackgrounded,
        _statusMessage,
        _errorMessage,
        configAndFeedbackFlow,
        activationPrefs.activationStateFlow
    ) { bg, status, err, cfg, activation ->
        FeedbackAndConfigBundle(bg, status, err, cfg, activation)
    }

    val uiState: StateFlow<TangaryUiState> = combine(
        coreDataFlow,
        financeDataFlow,
        planningWorkDataFlow,
        agendaDirectoryFlow,
        docsRemindersFlow,
        selectionFlow,
        feedbackFlow
    ) { args ->
        val core = args[0] as CoreBundle
        val fin = args[1] as FinanceBundle
        val pw = args[2] as PlanningWorkBundle
        val ad = args[3] as AgendaDirectoryBundle
        val dr = args[4] as DocsRemindersBundle
        val sel = args[5] as SelectionBundle
        val fb = args[6] as FeedbackAndConfigBundle

        val defaultFinOrg = sel.activeFinanceOrgId ?: core.orgs.firstOrNull()?.id

        TangaryUiState(
            owner = core.owner,
            organizations = core.orgs,
            selectedOrgId = sel.selectedOrgId,
            activeFinanceOrgId = defaultFinOrg,
            selectedYear = sel.selectedYear,
            selectedCalendarDate = sel.selectedDate,
            accounts = fin.accounts,
            transactions = fin.transactions,
            transfers = fin.transfers,
            debts = fin.debts,
            receivables = fin.receivables,
            annualBudgets = pw.budgets,
            financialPlans = pw.plans,
            actionPlans = pw.actions,
            projects = pw.projects,
            projectActivities = pw.activities,
            tasks = ad.tasks,
            events = ad.events,
            contacts = ad.contacts,
            locations = ad.locations,
            meetings = ad.meetings,
            participants = dr.participants,
            notes = dr.notes,
            documents = dr.documents,
            reminders = dr.reminders,
            categories = core.categories,
            auditLogs = core.auditLogs,
            securitySettings = core.security,
            activationState = fb.activationState,
            dashboardConfig = fb.config.dashConfig,
            updateSettings = fb.config.updateSettings,
            availableAutoUpdate = fb.config.availableAutoUpdate,
            pendingFinanceTab = fb.config.pendingFinanceNav.first,
            pendingFinanceTxFilter = fb.config.pendingFinanceNav.second,
            pendingTaskStatusFilter = fb.config.pendingTaskFilter,
            isUnlocked = sel.isUnlocked,
            lastBackgroundedAtMillis = fb.lastBackgrounded,
            statusMessage = fb.statusMessage,
            errorMessage = fb.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TangaryUiState()
    )

    // --- Navigation & Filtres ---
    fun selectGlobalOrgFilter(orgId: Long?) {
        _selectedOrgId.value = orgId
    }

    fun selectActiveFinanceOrg(orgId: Long) {
        _activeFinanceOrgId.value = orgId
    }

    fun selectYear(year: Int) {
        hasManualDateSelection = year != TangaryDateUtil.currentYear()
        _selectedYear.value = year
        val cur = _selectedDate.value
        val maxDay = TangaryDateUtil.daysInMonth(year, cur.month)
        _selectedDate.value = TangaryDate(year, cur.month, cur.day.coerceAtMost(maxDay))
    }

    fun selectCalendarDate(date: TangaryDate) {
        hasManualDateSelection = date != TangaryDateUtil.today()
        _selectedDate.value = date
        _selectedYear.value = date.year
    }

    fun clearFeedback() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    // --- Personnalisation Dashboard & Navigation contextuelle ---
    fun toggleDashboardKpi(key: String) {
        viewModelScope.launch { dashboardPrefs.toggleKpiVisibility(key) }
    }

    fun toggleDashboardSection(key: String) {
        viewModelScope.launch { dashboardPrefs.toggleSectionVisibility(key) }
    }

    fun moveDashboardSection(key: String, direction: Int) {
        viewModelScope.launch { dashboardPrefs.moveSection(key, direction) }
    }

    fun setDashboardPeriod(period: DashboardPeriod, customStart: Long? = null, customEnd: Long? = null) {
        viewModelScope.launch { dashboardPrefs.setSelectedPeriod(period, customStart, customEnd) }
    }

    fun setDashboardConsolidation(consolidate: Boolean) {
        viewModelScope.launch { dashboardPrefs.setConsolidateAllOrgs(consolidate) }
    }

    fun resetDashboardCustomization() {
        viewModelScope.launch { dashboardPrefs.resetCustomization() }
    }

    fun prepareFinanceDrillDown(tabIndex: Int, txTypeFilter: String? = null, orgId: Long? = null) {
        if (orgId != null) _activeFinanceOrgId.value = orgId
        _pendingFinanceNav.value = tabIndex to txTypeFilter
    }

    fun consumeFinanceDrillDown() {
        _pendingFinanceNav.value = null to null
    }

    fun prepareTasksDrillDown(statusFilter: String? = null) {
        _pendingTaskFilter.value = statusFilter
    }

    fun consumeTasksDrillDown() {
        _pendingTaskFilter.value = null
    }

    // --- Mises à jour semi-automatiques ---
    fun saveUpdateManifestUrl(url: String) {
        viewModelScope.launch { updatePrefs.setManifestUrl(url) }
    }

    fun setUpdateAutoCheck(enabled: Boolean) {
        viewModelScope.launch { updatePrefs.setAutoCheckEnabled(enabled) }
    }

    fun recordUpdateCheckResult(code: Int, name: String, notes: String) {
        viewModelScope.launch {
            updatePrefs.recordCheckResult(System.currentTimeMillis(), code, name, notes)
        }
    }

    fun dismissAutoUpdateBanner() {
        _availableAutoUpdate.value = null
    }

    fun runStartupUpdateCheckIfDue() {
        if (startupUpdateChecked) return
        startupUpdateChecked = true
        viewModelScope.launch {
            val settings = updatePrefs.settingsFlow.first()
            if (!AppUpdateManager.shouldRunAutoCheck(settings)) return@launch
            val res = withContext(Dispatchers.IO) {
                AppUpdateManager.checkForUpdateOnline(settings.manifestUrl, BuildConfig.VERSION_CODE)
            }
            when (res) {
                is UpdateCheckResult.Available -> {
                    _availableAutoUpdate.value = res.manifest
                    updatePrefs.recordCheckResult(
                        System.currentTimeMillis(),
                        res.manifest.versionCode,
                        res.manifest.versionName,
                        res.manifest.releaseNotes
                    )
                }
                is UpdateCheckResult.UpToDate -> {
                    updatePrefs.recordCheckResult(
                        System.currentTimeMillis(),
                        res.currentVersionCode,
                        res.currentVersionName,
                        ""
                    )
                }
                else -> Unit
            }
        }
    }

    // --- Activation par clé signée du propriétaire ---
    fun activateWithLicenseKey(rawKey: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                activationPrefs.activateWithLicenseKey(rawKey)
            }
            when (result) {
                is ActivationVerificationResult.Valid -> {
                    _errorMessage.value = null
                    _statusMessage.value = "Application activée avec succès (licence permanente)."
                    runCatching {
                        repo.logAction(
                            "ACTIVATION",
                            "Licence",
                            null,
                            "Licence permanente activée pour ID ${result.payload.installId}",
                            null
                        )
                    }
                }
                is ActivationVerificationResult.Invalid -> {
                    _statusMessage.value = null
                    _errorMessage.value = result.message
                }
            }
        }
    }

    // --- Sécurité & Verrouillage ---
    fun setupInitialPin(pin: String) {
        if (pin.length < 4) {
            _errorMessage.value = "Le code PIN doit contenir au moins 4 chiffres."
            return
        }
        viewModelScope.launch {
            prefs.savePin(pin)
            _isUnlocked.value = true
            repo.logAction("SECURITE", "Code PIN", null, "Code PIN propriétaire configuré", null)
            _statusMessage.value = "Code PIN enregistré avec succès."
        }
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val sec = uiState.value.securitySettings
        val ok = SecurityManager.verifyPin(pin, sec.pinSalt, sec.pinHash)
        if (ok) {
            _isUnlocked.value = true
            _errorMessage.value = null
        } else {
            _errorMessage.value = "Code PIN incorrect."
        }
        return ok
    }

    fun unlockWithBiometric() {
        _isUnlocked.value = true
        _errorMessage.value = null
    }

    fun lockNow() {
        _isUnlocked.value = false
    }

    fun onAppBackgrounded() {
        _lastBackgrounded.value = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        if (!hasManualDateSelection) {
            val today = TangaryDateUtil.today()
            _selectedDate.value = today
            _selectedYear.value = today.year
        }
        val sec = uiState.value.securitySettings
        if (!sec.isPinConfigured) return
        val bgAt = _lastBackgrounded.value
        if (bgAt > 0L && sec.autoLockSeconds >= 0) {
            val elapsedSec = (System.currentTimeMillis() - bgAt) / 1000L
            if (elapsedSec >= sec.autoLockSeconds) {
                _isUnlocked.value = false
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setBiometricEnabled(enabled)
            _statusMessage.value = if (enabled) "Déverrouillage biométrique activé." else "Déverrouillage biométrique désactivé."
        }
    }

    fun setAutoLockSeconds(seconds: Int) {
        viewModelScope.launch {
            prefs.setAutoLockSeconds(seconds)
            _statusMessage.value = "Délai de verrouillage automatique mis à jour."
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    // --- Propriétaire & Organisations ---
    fun updateOwner(fullName: String, title: String, email: String, phone: String) {
        val current = uiState.value.owner ?: OwnerEntity()
        launchSafe("Profil propriétaire mis à jour.") {
            repo.updateOwner(
                current.copy(
                    fullName = fullName.trim().ifEmpty { "Administrateur Principal" },
                    title = title.trim().ifEmpty { "Propriétaire Unique" },
                    email = email.trim(),
                    phone = phone.trim()
                )
            )
        }
    }

    fun createOrganization(name: String, type: String, description: String, colorHex: Long) {
        launchSafe("Organisation « $name » créée avec sa caisse dédiée.") {
            val id = repo.createOrganization(name, type, description, colorHex)
            _activeFinanceOrgId.value = id
        }
    }

    fun addCategory(name: String, scope: String, colorHex: Long, orgId: Long?) {
        launchSafe("Catégorie ajoutée.") {
            repo.addCategory(name, scope, colorHex, orgId)
        }
    }

    // --- Finances ---
    fun createAccount(orgId: Long, name: String, type: String, initialBalanceAr: Long, number: String, notes: String) {
        launchSafe("Compte « $name » créé.") {
            repo.createAccount(orgId, name, type, initialBalanceAr, number, notes)
        }
    }

    fun recordTransaction(tx: TransactionEntity) {
        launchSafe("${if (tx.type == "RECETTE") "Recette" else "Dépense"} enregistrée.") {
            repo.recordTransaction(tx)
        }
    }

    fun deleteTransaction(txId: Long) {
        launchSafe("Opération supprimée et solde recalculé.") {
            repo.deleteTransaction(txId)
        }
    }

    fun executeTransfer(
        sourceAccountId: Long,
        destinationAccountId: Long,
        amountAr: Long,
        dateEpochDay: Long,
        motif: String,
        reference: String,
        crossOrgValidated: Boolean
    ) {
        launchSafe("Transfert exécuté avec succès.") {
            repo.executeTransfer(sourceAccountId, destinationAccountId, amountAr, dateEpochDay, motif, reference, crossOrgValidated)
        }
    }

    fun saveDebt(debt: DebtEntity) {
        launchSafe("Dette enregistrée.") { repo.saveDebt(debt) }
    }

    fun payDebt(debtId: Long, amountAr: Long, accountId: Long?, dateEpochDay: Long) {
        launchSafe("Remboursement enregistré.") { repo.recordDebtPayment(debtId, amountAr, accountId, dateEpochDay) }
    }

    fun deleteDebt(id: Long) {
        launchSafe("Dette supprimée.") { repo.deleteDebt(id) }
    }

    fun saveReceivable(rec: ReceivableEntity) {
        launchSafe("Créance enregistrée.") { repo.saveReceivable(rec) }
    }

    fun collectReceivable(id: Long, amountAr: Long, accountId: Long?, dateEpochDay: Long) {
        launchSafe("Encaissement enregistré.") { repo.recordReceivableCollection(id, amountAr, accountId, dateEpochDay) }
    }

    fun deleteReceivable(id: Long) {
        launchSafe("Créance supprimée.") { repo.deleteReceivable(id) }
    }

    // --- Planification & Plans d'action ---
    fun upsertAnnualBudget(budget: AnnualBudgetEntity) {
        launchSafe("Budget annuel ${budget.year} enregistré.") { repo.upsertAnnualBudget(budget) }
    }

    fun saveFinancialPlan(plan: FinancialPlanEntity) {
        launchSafe("Prévision financière enregistrée.") { repo.saveFinancialPlan(plan) }
    }

    fun deleteFinancialPlan(plan: FinancialPlanEntity) {
        launchSafe("Prévision supprimée.") { repo.deleteFinancialPlan(plan) }
    }

    fun computePlanComparisons(plans: List<FinancialPlanEntity>): List<PlanComparisonResult> {
        return repo.computePlanComparisons(plans, uiState.value.transactions)
    }

    fun saveActionPlan(plan: ActionPlanEntity) {
        launchSafe("Plan d'action enregistré.") { repo.saveActionPlan(plan) }
    }

    fun deleteActionPlan(plan: ActionPlanEntity) {
        launchSafe("Plan d'action supprimé.") { repo.deleteActionPlan(plan) }
    }

    // --- Projets, Tâches, Calendrier ---
    fun saveProject(project: ProjectEntity) {
        launchSafe("Projet enregistré.") { repo.saveProject(project) }
    }

    fun deleteProject(project: ProjectEntity) {
        launchSafe("Projet supprimé.") { repo.deleteProject(project) }
    }

    fun saveProjectActivity(activity: ProjectActivityEntity) {
        launchSafe("Activité ajoutée au projet.") { repo.saveProjectActivity(activity) }
    }

    fun toggleProjectActivity(activity: ProjectActivityEntity) {
        viewModelScope.launch { repo.toggleProjectActivity(activity) }
    }

    fun deleteProjectActivity(activity: ProjectActivityEntity) {
        launchSafe("Activité supprimée.") { repo.deleteProjectActivity(activity) }
    }

    fun saveTask(task: TaskEntity) {
        launchSafe("Tâche enregistrée.") {
            val savedId = repo.saveTask(task)
            val isActive = task.status != "TERMINE" && task.status != "ANNULE"
            if (isActive && task.reminderEpochMillis != null) {
                ReminderWorker.scheduleTaskReminder(app, savedId, task.reminderEpochMillis)
            } else {
                ReminderWorker.cancelTaskReminder(app, savedId)
            }
        }
    }

    fun deleteTask(task: TaskEntity) {
        launchSafe("Tâche supprimée.") {
            ReminderWorker.cancelTaskReminder(app, task.id)
            repo.deleteTask(task)
        }
    }

    fun saveEvent(event: EventEntity) {
        launchSafe("Événement enregistré au calendrier.") { repo.saveEvent(event) }
    }

    fun deleteEvent(event: EventEntity) {
        launchSafe("Événement supprimé.") { repo.deleteEvent(event) }
    }

    fun expandEventsForRange(startDay: Long, endDay: Long): List<Pair<TangaryDate, EventEntity>> {
        return repo.expandEventsForRange(uiState.value.events, startDay, endDay)
    }

    // --- Contacts, Lieux, Réunions, Notes, Documents ---
    fun saveContact(contact: ContactEntity) {
        launchSafe("Contact enregistré.") { repo.saveContact(contact) }
    }

    fun deleteContact(contact: ContactEntity) {
        launchSafe("Contact supprimé.") { repo.deleteContact(contact) }
    }

    fun saveLocation(location: LocationEntity) {
        launchSafe("Lieu enregistré.") { repo.saveLocation(location) }
    }

    fun deleteLocation(location: LocationEntity) {
        launchSafe("Lieu supprimé.") { repo.deleteLocation(location) }
    }

    fun saveMeeting(meeting: MeetingEntity, participants: List<String>) {
        launchSafe("Réunion enregistrée.") { repo.saveMeeting(meeting, participants) }
    }

    fun deleteMeeting(meeting: MeetingEntity) {
        launchSafe("Réunion supprimée.") { repo.deleteMeeting(meeting) }
    }

    fun saveNote(note: NoteEntity) {
        launchSafe("Note enregistrée.") { repo.saveNote(note) }
    }

    fun deleteNote(note: NoteEntity) {
        launchSafe("Note supprimée.") { repo.deleteNote(note) }
    }

    fun importLocalDocument(uri: Uri, title: String, docType: String, notes: String, orgId: Long?, projectId: Long? = null) {
        launchSafe("Document conservé localement.") {
            repo.importLocalDocument(app, uri, title, docType, notes, orgId, projectId)
        }
    }

    fun deleteDocument(doc: DocumentEntity) {
        launchSafe("Document supprimé.") { repo.deleteDocument(doc) }
    }

    fun dismissReminder(id: Long) {
        viewModelScope.launch { repo.dismissReminder(id) }
    }

    fun triggerNotificationTest() {
        val posted = NotificationHelper.showLocalNotification(
            context = app,
            notificationId = 9001,
            title = "TANGARY GESTION.PRO",
            message = "Les rappels locaux hors ligne sont opérationnels."
        )
        ReminderWorker.runImmediateCheck(app)
        if (posted) {
            _statusMessage.value = "Notification de test envoyée."
        } else {
            _errorMessage.value = "Permission de notification requise pour afficher l'alerte."
        }
    }

    // --- Exportation PDF / XLSX / CSV ---
    fun exportReport(
        format: String, // PDF, XLSX, CSV
        payload: ReportPayload,
        fileNameBase: String,
        shareImmediately: Boolean = true
    ) {
        viewModelScope.launch {
            try {
                val file: File = withContext(Dispatchers.IO) {
                    when (format.uppercase()) {
                        "PDF" -> ReportExporter.exportToPdf(app, payload, fileNameBase)
                        "XLSX" -> ReportExporter.exportToXlsx(app, payload, fileNameBase)
                        else -> ReportExporter.exportToCsv(app, payload, fileNameBase)
                    }
                }
                val mime = when (format.uppercase()) {
                    "PDF" -> "application/pdf"
                    "XLSX" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    else -> "text/csv"
                }
                repo.logAction("EXPORT", "Rapport $format", null, "Export $format : ${file.name}", null)
                _statusMessage.value = "Rapport $format généré : ${file.name}"
                if (shareImmediately) {
                    ReportExporter.shareFile(app, file, mime)
                }
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Erreur lors de la génération du rapport."
            }
        }
    }

    // --- Sauvegarde & Restauration chiffrée ---
    fun createLocalEncryptedBackup(passphrase: String) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    BackupManager.createEncryptedBackupFile(app, db, passphrase)
                }
                prefs.recordBackupTimestamp()
                _statusMessage.value = "Sauvegarde chiffrée créée : ${file.name}"
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Échec de la sauvegarde."
            }
        }
    }

    fun exportBackupToUri(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    BackupManager.exportEncryptedBackupToUri(app, db, passphrase, uri)
                }
                prefs.recordBackupTimestamp()
                _statusMessage.value = "Sauvegarde chiffrée exportée avec succès."
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Échec de l'exportation de sauvegarde."
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            try {
                val snap = withContext(Dispatchers.IO) {
                    BackupManager.restoreFromUri(app, db, uri, passphrase)
                }
                _statusMessage.value = "Restauration réussie (${snap.organizations.size} organisations, ${snap.transactions.size} opérations)."
            } catch (e: Exception) {
                _errorMessage.value = "Échec de restauration : mot de passe invalide ou fichier corrompu."
            }
        }
    }

    fun restoreBackupFromLocalFile(file: File, passphrase: String) {
        viewModelScope.launch {
            try {
                val snap = withContext(Dispatchers.IO) {
                    BackupManager.restoreFromEncryptedBytes(db, file.readBytes(), passphrase)
                }
                _statusMessage.value = "Restauration réussie depuis ${file.name} (${snap.transactions.size} opérations)."
            } catch (e: Exception) {
                _errorMessage.value = "Échec de restauration : mot de passe incorrect ou archive invalide."
            }
        }
    }

    fun listLocalBackups(): List<File> = BackupManager.listLocalBackups(app)

    fun verifyLocalBackupIntegrity(file: File, passphrase: String) {
        viewModelScope.launch {
            try {
                val report = withContext(Dispatchers.IO) {
                    BackupManager.verifyBackupIntegrity(file.readBytes(), passphrase)
                }
                _statusMessage.value = "Archive valide (schéma v${report.schemaVersion}) : ${report.organizationsCount} orgs, ${report.transactionsCount} opérations, ${report.documentsCount} documents."
            } catch (_: Exception) {
                _errorMessage.value = "Vérification échouée : mot de passe incorrect ou archive corrompue."
            }
        }
    }

    fun verifyBackupIntegrityFromUri(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            try {
                val report = withContext(Dispatchers.IO) {
                    val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Lecture impossible.")
                    BackupManager.verifyBackupIntegrity(bytes, passphrase)
                }
                _statusMessage.value = "Archive externe intègre (schéma v${report.schemaVersion}) : ${report.transactionsCount} opérations, ${report.documentsCount} documents."
            } catch (_: Exception) {
                _errorMessage.value = "Vérification échouée : mot de passe incorrect ou fichier incompatible."
            }
        }
    }

    private fun launchSafe(successMsg: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                _statusMessage.value = successMsg
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Erreur lors de l'opération."
            }
        }
    }

    private data class CoreBundle(
        val owner: OwnerEntity?,
        val orgs: List<OrganizationEntity>,
        val categories: List<CategoryEntity>,
        val auditLogs: List<AuditLogEntity>,
        val security: SecuritySettings
    )

    private data class FinanceBundle(
        val accounts: List<FinancialAccountEntity>,
        val transactions: List<TransactionEntity>,
        val transfers: List<TransferEntity>,
        val debts: List<DebtEntity>,
        val receivables: List<ReceivableEntity>
    )

    private data class PlanningWorkBundle(
        val budgets: List<AnnualBudgetEntity>,
        val plans: List<FinancialPlanEntity>,
        val actions: List<ActionPlanEntity>,
        val projects: List<ProjectEntity>,
        val activities: List<ProjectActivityEntity>
    )

    private data class AgendaDirectoryBundle(
        val tasks: List<TaskEntity>,
        val events: List<EventEntity>,
        val contacts: List<ContactEntity>,
        val locations: List<LocationEntity>,
        val meetings: List<MeetingEntity>
    )

    private data class DocsRemindersBundle(
        val participants: List<ParticipantEntity>,
        val notes: List<NoteEntity>,
        val documents: List<DocumentEntity>,
        val reminders: List<ReminderEntity>
    )

    private data class SelectionBundle(
        val selectedOrgId: Long?,
        val activeFinanceOrgId: Long?,
        val selectedYear: Int,
        val selectedDate: TangaryDate,
        val isUnlocked: Boolean
    )

    private data class ConfigBundle(
        val dashConfig: DashboardConfig,
        val updateSettings: UpdateSettings,
        val availableAutoUpdate: AppUpdateManifest?,
        val pendingFinanceNav: Pair<Int?, String?>,
        val pendingTaskFilter: String?
    )

    private data class FeedbackAndConfigBundle(
        val lastBackgrounded: Long,
        val statusMessage: String?,
        val errorMessage: String?,
        val config: ConfigBundle,
        val activationState: ActivationState
    )
}
