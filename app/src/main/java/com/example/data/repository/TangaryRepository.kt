package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.date.TangaryDate
import com.example.core.date.TangaryDateUtil
import com.example.data.local.TangaryDatabase
import com.example.data.local.entity.*
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.FileOutputStream

data class PlanComparisonResult(
    val plan: FinancialPlanEntity,
    val realizedAmountAr: Long,
    val varianceAr: Long,
    val realizationPercent: Int
)

class TangaryRepository(
    private val database: TangaryDatabase
) {
    private val coreDao = database.coreDao()
    private val financeDao = database.financeDao()
    private val planningDao = database.planningDao()
    private val workDao = database.workDao()
    private val directoryDao = database.directoryDao()

    // --- Flux réactifs ---
    val ownerFlow: Flow<OwnerEntity?> = coreDao.observeOwner()
    val organizationsFlow: Flow<List<OrganizationEntity>> = coreDao.observeActiveOrganizations()
    val categoriesFlow: Flow<List<CategoryEntity>> = coreDao.observeAllCategories()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = coreDao.observeRecentAuditLogs()

    val accountsFlow: Flow<List<FinancialAccountEntity>> = financeDao.observeAllAccounts()
    val transactionsFlow: Flow<List<TransactionEntity>> = financeDao.observeAllTransactions()
    val transfersFlow: Flow<List<TransferEntity>> = financeDao.observeAllTransfers()
    val debtsFlow: Flow<List<DebtEntity>> = financeDao.observeAllDebts()
    val receivablesFlow: Flow<List<ReceivableEntity>> = financeDao.observeAllReceivables()

    val annualBudgetsFlow: Flow<List<AnnualBudgetEntity>> = planningDao.observeAllBudgets()
    val financialPlansFlow: Flow<List<FinancialPlanEntity>> = planningDao.observeAllFinancialPlans()
    val actionPlansFlow: Flow<List<ActionPlanEntity>> = planningDao.observeAllActionPlans()

    val projectsFlow: Flow<List<ProjectEntity>> = workDao.observeActiveProjects()
    val projectActivitiesFlow: Flow<List<ProjectActivityEntity>> = workDao.observeAllProjectActivities()
    val tasksFlow: Flow<List<TaskEntity>> = workDao.observeAllTasks()
    val eventsFlow: Flow<List<EventEntity>> = workDao.observeAllEvents()
    val remindersFlow: Flow<List<ReminderEntity>> = workDao.observeActiveReminders()

    val contactsFlow: Flow<List<ContactEntity>> = directoryDao.observeAllContacts()
    val locationsFlow: Flow<List<LocationEntity>> = directoryDao.observeAllLocations()
    val meetingsFlow: Flow<List<MeetingEntity>> = directoryDao.observeAllMeetings()
    val participantsFlow: Flow<List<ParticipantEntity>> = directoryDao.observeAllParticipants()
    val notesFlow: Flow<List<NoteEntity>> = directoryDao.observeActiveNotes()
    val documentsFlow: Flow<List<DocumentEntity>> = directoryDao.observeAllDocuments()

    // --- Propriétaire & Organisations ---
    suspend fun updateOwner(owner: OwnerEntity) {
        coreDao.upsertOwner(owner)
        logAction("MODIFICATION", "Propriétaire", owner.id, "Mise à jour du profil propriétaire", null)
    }

    suspend fun createOrganization(name: String, type: String, description: String, colorHex: Long): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Le nom de l'organisation est requis." }
        val code = cleanName.uppercase()
            .replace(Regex("[^A-Z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "ORG" } + "_" + (System.currentTimeMillis() % 10000)

        val orgId = coreDao.insertOrganization(
            OrganizationEntity(
                code = code,
                name = cleanName,
                type = type,
                description = description.trim(),
                colorHex = colorHex,
                isDefaultSystem = false
            )
        )
        // Créer une caisse initiale dédiée à 0 Ar
        financeDao.insertAccount(
            FinancialAccountEntity(
                organizationId = orgId,
                name = "Caisse Principale ($cleanName)",
                accountType = "CAISSE",
                initialBalanceAr = 0L,
                currentBalanceAr = 0L
            )
        )
        logAction("CREATION", "Organisation", orgId, "Nouvel espace créé : $cleanName", orgId)
        return orgId
    }

    suspend fun addCategory(name: String, scope: String, colorHex: Long, orgId: Long?) {
        val id = coreDao.insertCategory(
            CategoryEntity(name = name.trim(), scope = scope, colorHex = colorHex, organizationId = orgId)
        )
        logAction("CREATION", "Catégorie", id, "Catégorie $scope ajoutée : $name", orgId)
    }

    // --- Gestion financière multi-organisations ---
    suspend fun createAccount(
        organizationId: Long,
        name: String,
        accountType: String,
        initialBalanceAr: Long,
        accountNumber: String = "",
        notes: String = ""
    ): Long {
        require(name.isNotBlank()) { "Le nom du compte est obligatoire." }
        require(initialBalanceAr >= 0L) { "Le solde initial ne peut pas être négatif." }
        val id = financeDao.insertAccount(
            FinancialAccountEntity(
                organizationId = organizationId,
                name = name.trim(),
                accountType = accountType,
                initialBalanceAr = initialBalanceAr,
                currentBalanceAr = initialBalanceAr,
                accountNumber = accountNumber.trim(),
                notes = notes.trim()
            )
        )
        logAction("CREATION", "Compte", id, "Compte créé : $name (${initialBalanceAr} Ar)", organizationId)
        return id
    }

    suspend fun recordTransaction(tx: TransactionEntity): Long {
        val id = financeDao.recordTransactionAtomically(tx)
        logAction(
            "CREATION",
            tx.type,
            id,
            "${tx.type} de ${tx.amountAr} Ar : ${tx.motif}",
            tx.organizationId
        )
        return id
    }

    suspend fun deleteTransaction(txId: Long) {
        val existing = financeDao.getTransactionById(txId) ?: return
        financeDao.deleteTransactionAtomically(txId)
        logAction(
            "SUPPRESSION",
            existing.type,
            txId,
            "Suppression ${existing.type} (${existing.amountAr} Ar) : ${existing.motif}",
            existing.organizationId
        )
    }

    suspend fun executeTransfer(
        sourceAccountId: Long,
        destinationAccountId: Long,
        amountAr: Long,
        dateEpochDay: Long,
        motif: String,
        reference: String = "",
        crossOrgValidated: Boolean = false
    ): Long {
        val src = financeDao.getAccountById(sourceAccountId)
            ?: throw IllegalArgumentException("Compte source introuvable.")
        val dst = financeDao.getAccountById(destinationAccountId)
            ?: throw IllegalArgumentException("Compte destinataire introuvable.")
        val isCross = src.organizationId != dst.organizationId
        if (isCross && !crossOrgValidated) {
            throw IllegalStateException("Validation explicite requise pour un transfert inter-organisations.")
        }
        val transfer = TransferEntity(
            sourceOrganizationId = src.organizationId,
            destinationOrganizationId = dst.organizationId,
            sourceAccountId = src.id,
            destinationAccountId = dst.id,
            amountAr = amountAr,
            dateEpochDay = dateEpochDay,
            motif = motif.trim().ifEmpty { "Transfert de fonds" },
            reference = reference.trim(),
            isCrossOrganization = isCross,
            isExplicitlyValidated = true
        )
        val id = financeDao.executeTransferAtomically(transfer)
        logAction(
            "TRANSFERT",
            "Transfert",
            id,
            "Transfert de $amountAr Ar (${src.name} -> ${dst.name})",
            src.organizationId
        )
        return id
    }

    suspend fun saveDebt(debt: DebtEntity): Long {
        val id = financeDao.insertDebt(debt)
        logAction("CREATION", "Dette", id, "Dette : ${debt.creditorName} (${debt.totalDueAr} Ar)", debt.organizationId)
        scheduleReminder(
            title = "Échéance dette : ${debt.creditorName}",
            message = "Remboursement prévu de ${debt.remainingAr} Ar (${debt.motif})",
            type = "REMBOURSEMENT",
            epochDay = debt.dueEpochDay,
            targetModule = "FINANCE",
            targetId = id,
            orgId = debt.organizationId
        )
        return id
    }

    suspend fun recordDebtPayment(debtId: Long, paymentAr: Long, accountId: Long?, dateEpochDay: Long) {
        require(paymentAr > 0L) { "Le montant du remboursement doit être positif." }
        val debt = financeDao.getDebtById(debtId) ?: return
        val newPaid = (debt.paidAmountAr + paymentAr).coerceAtMost(debt.totalDueAr)
        val newStatus = if (newPaid >= debt.totalDueAr) "SOLDE" else "PARTIEL"
        financeDao.updateDebt(debt.copy(paidAmountAr = newPaid, status = newStatus))
        if (accountId != null) {
            recordTransaction(
                TransactionEntity(
                    organizationId = debt.organizationId,
                    accountId = accountId,
                    type = "DEPENSE",
                    dateEpochDay = dateEpochDay,
                    amountAr = paymentAr,
                    category = "Remboursement dette",
                    counterparty = debt.creditorName,
                    motif = "Remboursement : ${debt.motif}",
                    justification = "Remboursement dette #$debtId"
                )
            )
        }
        logAction("MODIFICATION", "Dette", debtId, "Remboursement de $paymentAr Ar à ${debt.creditorName}", debt.organizationId)
    }

    suspend fun deleteDebt(id: Long) {
        val debt = financeDao.getDebtById(id) ?: return
        financeDao.deleteDebt(id)
        logAction("SUPPRESSION", "Dette", id, "Suppression dette : ${debt.creditorName}", debt.organizationId)
    }

    suspend fun saveReceivable(receivable: ReceivableEntity): Long {
        val id = financeDao.insertReceivable(receivable)
        logAction("CREATION", "Créance", id, "Créance : ${receivable.debtorName} (${receivable.totalExpectedAr} Ar)", receivable.organizationId)
        scheduleReminder(
            title = "Échéance créance : ${receivable.debtorName}",
            message = "Encaissement attendu : ${receivable.remainingAr} Ar (${receivable.motif})",
            type = "REMBOURSEMENT",
            epochDay = receivable.dueEpochDay,
            targetModule = "FINANCE",
            targetId = id,
            orgId = receivable.organizationId
        )
        return id
    }

    suspend fun recordReceivableCollection(receivableId: Long, collectedAr: Long, accountId: Long?, dateEpochDay: Long) {
        require(collectedAr > 0L) { "Le montant encaissé doit être positif." }
        val rec = financeDao.getReceivableById(receivableId) ?: return
        val newCollected = (rec.collectedAmountAr + collectedAr).coerceAtMost(rec.totalExpectedAr)
        val newStatus = if (newCollected >= rec.totalExpectedAr) "RECOUVRE" else "PARTIEL"
        financeDao.updateReceivable(rec.copy(collectedAmountAr = newCollected, status = newStatus))
        if (accountId != null) {
            recordTransaction(
                TransactionEntity(
                    organizationId = rec.organizationId,
                    accountId = accountId,
                    type = "RECETTE",
                    dateEpochDay = dateEpochDay,
                    amountAr = collectedAr,
                    category = "Recouvrement créance",
                    counterparty = rec.debtorName,
                    motif = "Recouvrement : ${rec.motif}",
                    justification = "Recouvrement créance #$receivableId"
                )
            )
        }
        logAction("MODIFICATION", "Créance", receivableId, "Encaissement de $collectedAr Ar de ${rec.debtorName}", rec.organizationId)
    }

    suspend fun deleteReceivable(id: Long) {
        val rec = financeDao.getReceivableById(id) ?: return
        financeDao.deleteReceivable(id)
        logAction("SUPPRESSION", "Créance", id, "Suppression créance : ${rec.debtorName}", rec.organizationId)
    }

    // --- Planification financière annuelle & Budgets ---
    suspend fun upsertAnnualBudget(budget: AnnualBudgetEntity): Long {
        val id = planningDao.upsertAnnualBudget(budget)
        logAction("MODIFICATION", "Budget annuel", id, "Budget ${budget.year} : ${budget.title}", budget.organizationId)
        return id
    }

    suspend fun saveFinancialPlan(plan: FinancialPlanEntity): Long {
        val id = planningDao.insertFinancialPlan(plan)
        logAction("CREATION", "Prévision", id, "Prévision ${plan.year} : ${plan.name} (${plan.plannedAmountAr} Ar)", plan.organizationId)
        return id
    }

    suspend fun deleteFinancialPlan(plan: FinancialPlanEntity) {
        planningDao.deleteFinancialPlan(plan.id)
        logAction("SUPPRESSION", "Prévision", plan.id, "Suppression prévision : ${plan.name}", plan.organizationId)
    }

    /**
     * Calcule la comparaison prévision vs réalisation sans double comptabilisation :
     * chaque transaction liée via `financialPlanId` est sommée exactement une fois.
     */
    fun computePlanComparisons(
        plans: List<FinancialPlanEntity>,
        transactions: List<TransactionEntity>
    ): List<PlanComparisonResult> {
        val groupedByPlan = transactions
            .filter { it.financialPlanId != null }
            .groupBy { it.financialPlanId!! }

        return plans.map { plan ->
            val linkedTx = groupedByPlan[plan.id].orEmpty()
            // Vérification de cohérence organisationnelle stricte
            val realized = linkedTx
                .filter { it.organizationId == plan.organizationId }
                .distinctBy { it.id }
                .sumOf { it.amountAr }
            val variance = realized - plan.plannedAmountAr
            val pct = if (plan.plannedAmountAr > 0L) {
                ((realized * 100L) / plan.plannedAmountAr).toInt()
            } else 0
            PlanComparisonResult(
                plan = plan,
                realizedAmountAr = realized,
                varianceAr = variance,
                realizationPercent = pct
            )
        }
    }

    // --- Plans d'action ---
    suspend fun saveActionPlan(plan: ActionPlanEntity): Long {
        val id = planningDao.insertActionPlan(plan)
        logAction("CREATION", "Plan d'action", id, "Plan d'action : ${plan.title}", plan.organizationId)
        return id
    }

    suspend fun deleteActionPlan(plan: ActionPlanEntity) {
        planningDao.deleteActionPlan(plan.id)
        logAction("SUPPRESSION", "Plan d'action", plan.id, "Suppression plan d'action : ${plan.title}", plan.organizationId)
    }

    // --- Projets & Activités ---
    suspend fun saveProject(project: ProjectEntity): Long {
        val id = workDao.insertProject(project)
        logAction("CREATION", "Projet", id, "Projet : ${project.name}", project.organizationId)
        return id
    }

    suspend fun deleteProject(project: ProjectEntity) {
        workDao.deleteProject(project.id)
        logAction("SUPPRESSION", "Projet", project.id, "Suppression projet : ${project.name}", project.organizationId)
    }

    suspend fun saveProjectActivity(activity: ProjectActivityEntity): Long {
        val id = workDao.insertProjectActivity(activity)
        recalculateProjectProgress(activity.projectId)
        return id
    }

    suspend fun toggleProjectActivity(activity: ProjectActivityEntity) {
        workDao.updateProjectActivity(activity.copy(isCompleted = !activity.isCompleted))
        recalculateProjectProgress(activity.projectId)
    }

    suspend fun deleteProjectActivity(activity: ProjectActivityEntity) {
        workDao.deleteProjectActivity(activity.id)
        recalculateProjectProgress(activity.projectId)
    }

    private suspend fun recalculateProjectProgress(projectId: Long) {
        // Calculé à la demande via les activités ou mis à jour explicitement
        val project = workDao.getProjectById(projectId) ?: return
        val snapshot = database.backupDao().dumpProjectActivities().filter { it.projectId == projectId }
        if (snapshot.isNotEmpty()) {
            val done = snapshot.count { it.isCompleted }
            val pct = (done * 100) / snapshot.size
            val newStatus = if (pct == 100) "TERMINE" else if (done > 0 && project.status == "PLANIFIE") "EN_COURS" else project.status
            workDao.updateProject(project.copy(progressionPercent = pct, status = newStatus))
        }
    }

    // --- Tâches & Événements ---
    suspend fun saveTask(task: TaskEntity): Long {
        val id = workDao.insertTask(task)
        logAction("CREATION", "Tâche", id, "Tâche : ${task.title} (${task.status})", task.organizationId)
        workDao.deleteRemindersForTask(id)
        val isActive = task.status != "TERMINE" && task.status != "ANNULE"
        if (isActive && task.reminderEpochMillis != null) {
            val startDateStr = TangaryDateUtil.fromEpochDay(task.startEpochDay).toFrenchShort()
            workDao.insertReminder(
                ReminderEntity(
                    title = "Rappel J-7 : ${task.title}",
                    message = "Exécution prévue le $startDateStr (dans 1 semaine) • Priorité ${task.priority}",
                    reminderType = "TACHE",
                    triggerAtMillis = task.reminderEpochMillis,
                    targetModule = "TASKS",
                    targetId = id,
                    organizationId = task.organizationId
                )
            )
        }
        return id
    }

    suspend fun deleteTask(task: TaskEntity) {
        workDao.deleteRemindersForTask(task.id)
        workDao.deleteTask(task.id)
        logAction("SUPPRESSION", "Tâche", task.id, "Suppression tâche : ${task.title}", task.organizationId)
    }

    suspend fun saveEvent(event: EventEntity): Long {
        val id = workDao.insertEvent(event)
        logAction("CREATION", "Événement", id, "Événement : ${event.title}", event.organizationId)
        scheduleReminder(
            title = event.title,
            message = "Rappel calendrier à ${formatMinutes(event.startTimeMinutes)}",
            type = "RDV",
            epochDay = event.dateEpochDay,
            minutesOfDay = (event.startTimeMinutes - event.reminderMinutesBefore).coerceAtLeast(0),
            targetModule = "CALENDAR",
            targetId = id,
            orgId = event.organizationId
        )
        return id
    }

    suspend fun deleteEvent(event: EventEntity) {
        workDao.deleteEvent(event.id)
        logAction("SUPPRESSION", "Événement", event.id, "Suppression événement : ${event.title}", event.organizationId)
    }

    /**
     * Développe les occurrences d'un événement récurrent sur une fenêtre [startDay..endDay].
     */
    fun expandEventsForRange(
        events: List<EventEntity>,
        startDay: Long,
        endDay: Long
    ): List<Pair<TangaryDate, EventEntity>> {
        val result = mutableListOf<Pair<TangaryDate, EventEntity>>()
        events.forEach { ev ->
            val origin = TangaryDateUtil.fromEpochDay(ev.dateEpochDay)
            val recEnd = ev.recurrenceEndEpochDay ?: endDay
            val effectiveEnd = minOf(endDay, recEnd)

            if (ev.recurrenceRule == "AUCUNE") {
                if (ev.dateEpochDay in startDay..endDay) {
                    result.add(origin to ev)
                }
            } else {
                var current = origin
                var guard = 0
                while (current.toEpochDay() <= effectiveEnd && guard < 1500) {
                    if (current.toEpochDay() >= startDay) {
                        result.add(current to ev)
                    }
                    current = when (ev.recurrenceRule) {
                        "QUOTIDIEN" -> current.plusDays(1)
                        "HEBDOMADAIRE" -> current.plusDays(7)
                        "MENSUEL" -> current.plusMonths(1)
                        "ANNUEL" -> current.plusYears(1)
                        else -> break
                    }
                    guard++
                }
            }
        }
        return result.sortedWith(compareBy({ it.first.toEpochDay() }, { it.second.startTimeMinutes }))
    }

    // --- Contacts, Lieux, Réunions, Notes, Documents ---
    suspend fun saveContact(contact: ContactEntity): Long {
        val id = directoryDao.insertContact(contact)
        logAction("CREATION", "Contact", id, "Contact : ${contact.fullName}", contact.organizationId)
        return id
    }

    suspend fun deleteContact(contact: ContactEntity) {
        directoryDao.deleteContact(contact.id)
        logAction("SUPPRESSION", "Contact", contact.id, "Suppression contact : ${contact.fullName}", contact.organizationId)
    }

    suspend fun saveLocation(location: LocationEntity): Long {
        val id = directoryDao.insertLocation(location)
        logAction("CREATION", "Lieu", id, "Lieu : ${location.name}", location.organizationId)
        return id
    }

    suspend fun deleteLocation(location: LocationEntity) {
        directoryDao.deleteLocation(location.id)
    }

    suspend fun saveMeeting(meeting: MeetingEntity, participantNames: List<String> = emptyList()): Long {
        val id = directoryDao.insertMeeting(meeting)
        val existingParticipants = directoryDao.getParticipantsForMeeting(id)
        existingParticipants.forEach { directoryDao.deleteParticipant(it.id) }
        participantNames.filter { it.isNotBlank() }.forEach { name ->
            directoryDao.insertParticipant(
                ParticipantEntity(meetingId = id, fullName = name.trim())
            )
        }
        logAction("CREATION", "Réunion", id, "Réunion : ${meeting.title}", meeting.organizationId)
        scheduleReminder(
            title = "Réunion : ${meeting.title}",
            message = "Lieu : ${meeting.locationName.ifBlank { meeting.address }}",
            type = "REUNION",
            epochDay = meeting.dateEpochDay,
            minutesOfDay = (meeting.timeMinutes - 30).coerceAtLeast(0),
            targetModule = "MEETINGS",
            targetId = id,
            orgId = meeting.organizationId
        )
        return id
    }

    suspend fun deleteMeeting(meeting: MeetingEntity) {
        directoryDao.deleteMeeting(meeting.id)
        logAction("SUPPRESSION", "Réunion", meeting.id, "Suppression réunion : ${meeting.title}", meeting.organizationId)
    }

    suspend fun saveNote(note: NoteEntity): Long {
        val id = directoryDao.insertNote(note.copy(updatedAtMillis = System.currentTimeMillis()))
        logAction("MODIFICATION", "Note", id, "Note : ${note.title}", note.organizationId)
        return id
    }

    suspend fun deleteNote(note: NoteEntity) {
        directoryDao.deleteNote(note.id)
    }

    suspend fun importLocalDocument(
        context: Context,
        sourceUri: Uri,
        title: String,
        docType: String,
        notes: String,
        organizationId: Long?,
        projectId: Long? = null
    ): Long {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(sourceUri) ?: "application/octet-stream"
        var originalName = "document_${System.currentTimeMillis()}"
        resolver.query(sourceUri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                originalName = cursor.getString(idx) ?: originalName
            }
        }
        val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
        val safeFileName = "${System.currentTimeMillis()}_${originalName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
        val destFile = File(docsDir, safeFileName)
        resolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Impossible de lire le document sélectionné.")

        val id = directoryDao.insertDocument(
            DocumentEntity(
                title = title.ifBlank { originalName },
                docType = docType,
                localFilePath = destFile.absolutePath,
                mimeType = mimeType,
                fileSizeBytes = destFile.length(),
                notes = notes,
                organizationId = organizationId,
                projectId = projectId
            )
        )
        logAction("CREATION", "Document", id, "Document importé localement : $title", organizationId)
        return id
    }

    suspend fun deleteDocument(doc: DocumentEntity) {
        runCatching { File(doc.localFilePath).delete() }
        directoryDao.deleteDocument(doc.id)
    }

    suspend fun insertReminder(reminder: ReminderEntity): Long = workDao.insertReminder(reminder)

    suspend fun dismissReminder(id: Long) = workDao.dismissReminder(id)

    suspend fun logAction(
        actionType: String,
        entityName: String,
        entityId: Long?,
        summary: String,
        organizationId: Long?
    ) {
        coreDao.insertAuditLog(
            AuditLogEntity(
                actionType = actionType,
                entityName = entityName,
                entityId = entityId,
                summary = summary,
                organizationId = organizationId
            )
        )
    }

    private suspend fun scheduleReminder(
        title: String,
        message: String,
        type: String,
        epochDay: Long,
        minutesOfDay: Int = 540,
        targetModule: String,
        targetId: Long,
        orgId: Long?
    ) {
        val date = TangaryDateUtil.fromEpochDay(epochDay)
        val cal = java.util.GregorianCalendar(date.year, date.month - 1, date.day, minutesOfDay / 60, minutesOfDay % 60)
        workDao.insertReminder(
            ReminderEntity(
                title = title,
                message = message,
                reminderType = type,
                triggerAtMillis = cal.timeInMillis,
                targetModule = targetModule,
                targetId = targetId,
                organizationId = orgId
            )
        )
    }

    private fun formatMinutes(mins: Int): String = String.format("%02d:%02d", mins / 60, mins % 60)

    companion object {
        /**
         * Résout un fichier document local en conservant la compatibilité exacte avec les chemins
         * enregistrés en v1.0 tout en supportant un repli relatif vers filesDir/documents.
         */
        fun resolveLocalDocumentFile(context: Context, storedPath: String): File {
            val direct = File(storedPath)
            if (direct.exists()) return direct
            val docsDir = File(context.filesDir, "documents")
            val fallback = File(docsDir, direct.name)
            return if (fallback.exists()) fallback else direct
        }
    }
}
