package com.example.data.local

import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.entity.OrganizationEntity
import com.example.data.local.entity.OwnerEntity

object DatabaseInitializer {
    suspend fun ensureInitialized(database: TangaryDatabase) {
        val coreDao = database.coreDao()
        val financeDao = database.financeDao()

        if (coreDao.getOwnerOnce() == null) {
            coreDao.upsertOwner(
                OwnerEntity(
                    id = 1L,
                    fullName = "Administrateur Principal",
                    title = "Propriétaire Unique",
                    currencyCode = "MGA"
                )
            )
        }

        val existingOrgs = coreDao.getAllOrganizationsOnce()
        if (existingOrgs.isEmpty()) {
            val initialOrgs = listOf(
                OrganizationEntity(
                    code = "PERSONNEL",
                    name = "PERSONNEL",
                    type = "PERSONNEL",
                    description = "Finances, projets et agenda personnels du propriétaire",
                    colorHex = 0xFF1B3B5A,
                    isDefaultSystem = true
                ),
                OrganizationEntity(
                    code = "EGLISE",
                    name = "ÉGLISE",
                    type = "EGLISE",
                    description = "Gestion financière, activités et projets de l'Église",
                    colorHex = 0xFF0F8B6D,
                    isDefaultSystem = true
                ),
                OrganizationEntity(
                    code = "ECOLE",
                    name = "ÉCOLE",
                    type = "ECOLE",
                    description = "Administration, budgets, projets et suivi de l'École",
                    colorHex = 0xFFD4AF37,
                    isDefaultSystem = true
                ),
                OrganizationEntity(
                    code = "ASSOCIATIONS",
                    name = "ASSOCIATIONS",
                    type = "ASSOCIATIONS",
                    description = "Gestion des associations, cotisations et plans d'action",
                    colorHex = 0xFF0A6650,
                    isDefaultSystem = true
                )
            )

            initialOrgs.forEach { org ->
                val orgId = coreDao.insertOrganization(org)
                financeDao.insertAccount(
                    FinancialAccountEntity(
                        organizationId = orgId,
                        name = "Caisse Principale (${org.name})",
                        accountType = "CAISSE",
                        initialBalanceAr = 0L,
                        currentBalanceAr = 0L,
                        notes = "Compte initial créé automatiquement"
                    )
                )
            }

            val defaultCategories = listOf(
                CategoryEntity(name = "Salaire / Honoraires", scope = "RECETTE", colorHex = 0xFF0F8B6D),
                CategoryEntity(name = "Dîmes & Offrandes", scope = "RECETTE", colorHex = 0xFF14B88A),
                CategoryEntity(name = "Frais de scolarité", scope = "RECETTE", colorHex = 0xFFD4AF37),
                CategoryEntity(name = "Cotisations & Dons", scope = "RECETTE", colorHex = 0xFF0A6650),
                CategoryEntity(name = "Subvention / Financement", scope = "RECETTE", colorHex = 0xFF1B3B5A),
                CategoryEntity(name = "Alimentation & Foyer", scope = "DEPENSE", colorHex = 0xFF334155),
                CategoryEntity(name = "Transport & Déplacements", scope = "DEPENSE", colorHex = 0xFF2563EB),
                CategoryEntity(name = "Loyer & Charges", scope = "DEPENSE", colorHex = 0xFF1B3B5A),
                CategoryEntity(name = "Matériel & Équipement", scope = "DEPENSE", colorHex = 0xFFB38F1D),
                CategoryEntity(name = "Actions sociales & Aide", scope = "DEPENSE", colorHex = 0xFF0F8B6D),
                CategoryEntity(name = "Salaires & Indemnités", scope = "DEPENSE", colorHex = 0xFF0D1B2A),
                CategoryEntity(name = "Rendez-vous", scope = "EVENEMENT", colorHex = 0xFF0F8B6D),
                CategoryEntity(name = "Réunion", scope = "EVENEMENT", colorHex = 0xFF1B3B5A),
                CategoryEntity(name = "Échéance financière", scope = "EVENEMENT", colorHex = 0xFFD4AF37),
                CategoryEntity(name = "Administration", scope = "TACHE", colorHex = 0xFF1B3B5A),
                CategoryEntity(name = "Finance", scope = "TACHE", colorHex = 0xFF0F8B6D),
                CategoryEntity(name = "Projet", scope = "TACHE", colorHex = 0xFFD4AF37)
            )
            defaultCategories.forEach { coreDao.insertCategory(it) }

            coreDao.insertAuditLog(
                AuditLogEntity(
                    actionType = "CREATION",
                    entityName = "Système",
                    summary = "Initialisation de TANGARY GESTION.PRO et des 4 espaces financiers séparés"
                )
            )
        }
    }
}
