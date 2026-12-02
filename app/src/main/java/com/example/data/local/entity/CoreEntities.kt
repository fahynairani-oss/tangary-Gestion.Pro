package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "owner")
data class OwnerEntity(
    @PrimaryKey val id: Long = 1L,
    val fullName: String = "Administrateur Principal",
    val title: String = "Propriétaire Unique",
    val email: String = "",
    val phone: String = "",
    val currencyCode: String = "MGA",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "organizations",
    indices = [Index(value = ["code"], unique = true)]
)
data class OrganizationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val code: String,
    val name: String,
    val type: String, // PERSONNEL, EGLISE, ECOLE, ASSOCIATION, AUTRE
    val description: String = "",
    val colorHex: Long = 0xFF0F8B6D,
    val isDefaultSystem: Boolean = false,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["organizationId"]), Index(value = ["scope"])]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val scope: String, // RECETTE, DEPENSE, EVENEMENT, TACHE
    val colorHex: Long = 0xFF1B3B5A,
    val organizationId: Long? = null // null = disponible partout
)

@Serializable
@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["timestampMillis"]), Index(value = ["organizationId"])]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val actionType: String, // CREATION, MODIFICATION, SUPPRESSION, TRANSFERT, SAUVEGARDE, RESTAURATION, SECURITE
    val entityName: String,
    val entityId: Long? = null,
    val summary: String,
    val organizationId: Long? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)
