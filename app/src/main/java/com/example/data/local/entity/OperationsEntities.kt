package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "projects",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["organizationId"]), Index(value = ["status"])]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val organizationId: Long,
    val name: String,
    val description: String = "",
    val objectives: String = "",
    val justification: String = "",
    val plannedBudgetAr: Long = 0L,
    val fundingSource: String = "",
    val responsibleName: String = "",
    val responsibleContactId: Long? = null,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val status: String = "EN_COURS", // PLANIFIE, EN_COURS, EN_PAUSE, TERMINE, ANNULE
    val progressionPercent: Int = 0,
    val resultsSummary: String = "",
    val finalReport: String = "",
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "project_activities",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ProjectActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val title: String,
    val description: String = "",
    val budgetAllocatedAr: Long = 0L,
    val realizedCostAr: Long = 0L,
    val responsibleName: String = "",
    val dueEpochDay: Long? = null,
    val isCompleted: Boolean = false
)

@Serializable
@Entity(
    tableName = "action_plans",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["organizationId"]), Index(value = ["projectId"])]
)
data class ActionPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val organizationId: Long,
    val title: String,
    val context: String = "",
    val problemStatement: String = "",
    val motif: String = "",
    val justification: String = "",
    val generalObjective: String = "",
    val specificObjectives: String = "",
    val activities: String = "",
    val requiredResources: String = "",
    val budgetAr: Long = 0L,
    val responsibleName: String = "",
    val scheduleText: String = "",
    val startEpochDay: Long,
    val dueEpochDay: Long,
    val successIndicators: String = "",
    val expectedResults: String = "",
    val obtainedResults: String = "",
    val evaluationNotes: String = "",
    val status: String = "EN_COURS", // PLANIFIE, EN_COURS, EVALUE, TERMINE
    val projectId: Long? = null,
    val financialPlanId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "contacts",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["organizationId"]), Index(value = ["fullName"])]
)
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fullName: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val organizationId: Long? = null,
    val roleFunction: String = "",
    val responsibility: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "locations",
    indices = [Index(value = ["name"])]
)
data class LocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val address: String,
    val description: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val organizationId: Long? = null
)

@Serializable
@Entity(
    tableName = "events",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["organizationId"]),
        Index(value = ["projectId"]),
        Index(value = ["meetingId"])
    ]
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val dateEpochDay: Long,
    val startTimeMinutes: Int = 540, // 09:00
    val endTimeMinutes: Int = 600,   // 10:00
    val category: String = "Général",
    val colorHex: Long = 0xFF0F8B6D,
    val recurrenceRule: String = "AUCUNE", // AUCUNE, QUOTIDIEN, HEBDOMADAIRE, MENSUEL, ANNUEL
    val recurrenceEndEpochDay: Long? = null,
    val organizationId: Long? = null,
    val projectId: Long? = null,
    val meetingId: Long? = null,
    val contactId: Long? = null,
    val locationId: Long? = null,
    val reminderMinutesBefore: Int = 30,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["organizationId"]),
        Index(value = ["projectId"]),
        Index(value = ["dueEpochDay"]),
        Index(value = ["status"])
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val category: String = "Général",
    val startEpochDay: Long,
    val dueEpochDay: Long,
    val priority: String = "MOYENNE", // BASSE, MOYENNE, HAUTE, URGENTE
    val status: String = "A_FAIRE", // A_FAIRE, EN_COURS, TERMINE, EN_RETARD, ANNULE
    val organizationId: Long? = null,
    val projectId: Long? = null,
    val actionPlanId: Long? = null,
    val responsibleContactId: Long? = null,
    val responsibleName: String = "",
    val notes: String = "",
    val reminderEpochMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "meetings",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["organizationId"]), Index(value = ["dateEpochDay"])]
)
data class MeetingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val dateEpochDay: Long,
    val timeMinutes: Int = 540,
    val organizationId: Long? = null,
    val projectId: Long? = null,
    val responsibleContactId: Long? = null,
    val responsibleName: String = "",
    val locationId: Long? = null,
    val locationName: String = "",
    val address: String = "",
    val objective: String = "",
    val agenda: String = "",
    val budgetAr: Long = 0L,
    val minutesReport: String = "", // Compte rendu
    val decisions: String = "",
    val followUpActions: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "participants",
    indices = [
        Index(value = ["meetingId"]),
        Index(value = ["projectId"]),
        Index(value = ["contactId"])
    ]
)
data class ParticipantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val meetingId: Long? = null,
    val projectId: Long? = null,
    val contactId: Long? = null,
    val fullName: String,
    val roleInContext: String = "Participant",
    val attendanceStatus: String = "CONVOQUE" // CONVOQUE, PRESENT, EXCUSE, ABSENT
)

@Serializable
@Entity(
    tableName = "notes",
    indices = [Index(value = ["organizationId"]), Index(value = ["projectId"])]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val content: String,
    val category: String = "PERSONNELLE", // PERSONNELLE, COMPTE_RENDU, PROJET, IDEE
    val organizationId: Long? = null,
    val projectId: Long? = null,
    val meetingId: Long? = null,
    val isArchived: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "documents",
    indices = [
        Index(value = ["organizationId"]),
        Index(value = ["projectId"]),
        Index(value = ["transactionId"])
    ]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val docType: String = "DOCUMENT", // JUSTIFICATIF, COMPTE_RENDU, PROJET, NOTE, RAPPORT, DOCUMENT
    val localFilePath: String,
    val mimeType: String = "application/octet-stream",
    val fileSizeBytes: Long = 0L,
    val notes: String = "",
    val organizationId: Long? = null,
    val projectId: Long? = null,
    val transactionId: Long? = null,
    val meetingId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "reminders",
    indices = [Index(value = ["triggerAtMillis"]), Index(value = ["isDismissed"])]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val message: String,
    val reminderType: String, // RDV, REUNION, ECHEANCE, TACHE, DEPENSE, REMBOURSEMENT, OBJECTIF, PROJET, SAUVEGARDE
    val triggerAtMillis: Long,
    val isTriggered: Boolean = false,
    val isDismissed: Boolean = false,
    val targetModule: String = "DASHBOARD",
    val targetId: Long? = null,
    val organizationId: Long? = null
)
