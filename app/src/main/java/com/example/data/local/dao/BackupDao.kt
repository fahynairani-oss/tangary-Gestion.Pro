package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.*
import kotlinx.serialization.Serializable

@Serializable
data class FullBackupSnapshot(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val appName: String = "TANGARY GESTION.PRO",
    val owner: List<OwnerEntity> = emptyList(),
    val organizations: List<OrganizationEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val financialAccounts: List<FinancialAccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val transfers: List<TransferEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val receivables: List<ReceivableEntity> = emptyList(),
    val annualBudgets: List<AnnualBudgetEntity> = emptyList(),
    val financialPlans: List<FinancialPlanEntity> = emptyList(),
    val actionPlans: List<ActionPlanEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val projectActivities: List<ProjectActivityEntity> = emptyList(),
    val contacts: List<ContactEntity> = emptyList(),
    val locations: List<LocationEntity> = emptyList(),
    val events: List<EventEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val meetings: List<MeetingEntity> = emptyList(),
    val participants: List<ParticipantEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val documents: List<DocumentEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList()
)

@Dao
interface BackupDao {
    @Query("SELECT * FROM owner") suspend fun dumpOwners(): List<OwnerEntity>
    @Query("SELECT * FROM organizations") suspend fun dumpOrganizations(): List<OrganizationEntity>
    @Query("SELECT * FROM categories") suspend fun dumpCategories(): List<CategoryEntity>
    @Query("SELECT * FROM financial_accounts") suspend fun dumpAccounts(): List<FinancialAccountEntity>
    @Query("SELECT * FROM transactions") suspend fun dumpTransactions(): List<TransactionEntity>
    @Query("SELECT * FROM transfers") suspend fun dumpTransfers(): List<TransferEntity>
    @Query("SELECT * FROM debts") suspend fun dumpDebts(): List<DebtEntity>
    @Query("SELECT * FROM receivables") suspend fun dumpReceivables(): List<ReceivableEntity>
    @Query("SELECT * FROM annual_budgets") suspend fun dumpAnnualBudgets(): List<AnnualBudgetEntity>
    @Query("SELECT * FROM financial_plans") suspend fun dumpFinancialPlans(): List<FinancialPlanEntity>
    @Query("SELECT * FROM action_plans") suspend fun dumpActionPlans(): List<ActionPlanEntity>
    @Query("SELECT * FROM projects") suspend fun dumpProjects(): List<ProjectEntity>
    @Query("SELECT * FROM project_activities") suspend fun dumpProjectActivities(): List<ProjectActivityEntity>
    @Query("SELECT * FROM contacts") suspend fun dumpContacts(): List<ContactEntity>
    @Query("SELECT * FROM locations") suspend fun dumpLocations(): List<LocationEntity>
    @Query("SELECT * FROM events") suspend fun dumpEvents(): List<EventEntity>
    @Query("SELECT * FROM tasks") suspend fun dumpTasks(): List<TaskEntity>
    @Query("SELECT * FROM meetings") suspend fun dumpMeetings(): List<MeetingEntity>
    @Query("SELECT * FROM participants") suspend fun dumpParticipants(): List<ParticipantEntity>
    @Query("SELECT * FROM notes") suspend fun dumpNotes(): List<NoteEntity>
    @Query("SELECT * FROM documents") suspend fun dumpDocuments(): List<DocumentEntity>
    @Query("SELECT * FROM reminders") suspend fun dumpReminders(): List<ReminderEntity>
    @Query("SELECT * FROM audit_logs") suspend fun dumpAuditLogs(): List<AuditLogEntity>

    @Query("DELETE FROM audit_logs") suspend fun clearAuditLogs()
    @Query("DELETE FROM reminders") suspend fun clearReminders()
    @Query("DELETE FROM documents") suspend fun clearDocuments()
    @Query("DELETE FROM notes") suspend fun clearNotes()
    @Query("DELETE FROM participants") suspend fun clearParticipants()
    @Query("DELETE FROM meetings") suspend fun clearMeetings()
    @Query("DELETE FROM tasks") suspend fun clearTasks()
    @Query("DELETE FROM events") suspend fun clearEvents()
    @Query("DELETE FROM locations") suspend fun clearLocations()
    @Query("DELETE FROM contacts") suspend fun clearContacts()
    @Query("DELETE FROM action_plans") suspend fun clearActionPlans()
    @Query("DELETE FROM project_activities") suspend fun clearProjectActivities()
    @Query("DELETE FROM projects") suspend fun clearProjects()
    @Query("DELETE FROM financial_plans") suspend fun clearFinancialPlans()
    @Query("DELETE FROM annual_budgets") suspend fun clearAnnualBudgets()
    @Query("DELETE FROM receivables") suspend fun clearReceivables()
    @Query("DELETE FROM debts") suspend fun clearDebts()
    @Query("DELETE FROM transfers") suspend fun clearTransfers()
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM financial_accounts") suspend fun clearAccounts()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM organizations") suspend fun clearOrganizations()
    @Query("DELETE FROM owner") suspend fun clearOwner()

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreOwners(items: List<OwnerEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreOrganizations(items: List<OrganizationEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreCategories(items: List<CategoryEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreAccounts(items: List<FinancialAccountEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreTransactions(items: List<TransactionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreTransfers(items: List<TransferEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreDebts(items: List<DebtEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreReceivables(items: List<ReceivableEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreAnnualBudgets(items: List<AnnualBudgetEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreFinancialPlans(items: List<FinancialPlanEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreActionPlans(items: List<ActionPlanEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreProjects(items: List<ProjectEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreProjectActivities(items: List<ProjectActivityEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreContacts(items: List<ContactEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreLocations(items: List<LocationEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreEvents(items: List<EventEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreTasks(items: List<TaskEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreMeetings(items: List<MeetingEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreParticipants(items: List<ParticipantEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreNotes(items: List<NoteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreDocuments(items: List<DocumentEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreReminders(items: List<ReminderEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreAuditLogs(items: List<AuditLogEntity>)

    @Transaction
    suspend fun exportSnapshot(): FullBackupSnapshot {
        return FullBackupSnapshot(
            owner = dumpOwners(),
            organizations = dumpOrganizations(),
            categories = dumpCategories(),
            financialAccounts = dumpAccounts(),
            transactions = dumpTransactions(),
            transfers = dumpTransfers(),
            debts = dumpDebts(),
            receivables = dumpReceivables(),
            annualBudgets = dumpAnnualBudgets(),
            financialPlans = dumpFinancialPlans(),
            actionPlans = dumpActionPlans(),
            projects = dumpProjects(),
            projectActivities = dumpProjectActivities(),
            contacts = dumpContacts(),
            locations = dumpLocations(),
            events = dumpEvents(),
            tasks = dumpTasks(),
            meetings = dumpMeetings(),
            participants = dumpParticipants(),
            notes = dumpNotes(),
            documents = dumpDocuments(),
            reminders = dumpReminders(),
            auditLogs = dumpAuditLogs()
        )
    }

    @Transaction
    suspend fun restoreSnapshotAtomically(snapshot: FullBackupSnapshot) {
        // Clear child tables first due to ForeignKey.RESTRICT
        clearAuditLogs()
        clearReminders()
        clearDocuments()
        clearNotes()
        clearParticipants()
        clearMeetings()
        clearTasks()
        clearEvents()
        clearLocations()
        clearContacts()
        clearActionPlans()
        clearProjectActivities()
        clearProjects()
        clearFinancialPlans()
        clearAnnualBudgets()
        clearReceivables()
        clearDebts()
        clearTransfers()
        clearTransactions()
        clearAccounts()
        clearCategories()
        clearOrganizations()
        clearOwner()

        // Restore parent tables first
        restoreOwners(snapshot.owner)
        restoreOrganizations(snapshot.organizations)
        restoreCategories(snapshot.categories)
        restoreAccounts(snapshot.financialAccounts)
        restoreTransactions(snapshot.transactions)
        restoreTransfers(snapshot.transfers)
        restoreDebts(snapshot.debts)
        restoreReceivables(snapshot.receivables)
        restoreAnnualBudgets(snapshot.annualBudgets)
        restoreFinancialPlans(snapshot.financialPlans)
        restoreActionPlans(snapshot.actionPlans)
        restoreProjects(snapshot.projects)
        restoreProjectActivities(snapshot.projectActivities)
        restoreContacts(snapshot.contacts)
        restoreLocations(snapshot.locations)
        restoreEvents(snapshot.events)
        restoreTasks(snapshot.tasks)
        restoreMeetings(snapshot.meetings)
        restoreParticipants(snapshot.participants)
        restoreNotes(snapshot.notes)
        restoreDocuments(snapshot.documents)
        restoreReminders(snapshot.reminders)
        restoreAuditLogs(snapshot.auditLogs)
    }
}
