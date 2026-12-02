package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "financial_accounts",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["organizationId"])]
)
data class FinancialAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val organizationId: Long,
    val name: String,
    val accountType: String, // CAISSE, BANQUE, EPARGNE, MOBILE_MONEY
    val initialBalanceAr: Long = 0L,
    val currentBalanceAr: Long = 0L,
    val accountNumber: String = "",
    val notes: String = "",
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = FinancialAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["organizationId"]),
        Index(value = ["accountId"]),
        Index(value = ["dateEpochDay"]),
        Index(value = ["projectId"]),
        Index(value = ["financialPlanId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val organizationId: Long,
    val accountId: Long,
    val type: String, // RECETTE, DEPENSE
    val dateEpochDay: Long,
    val amountAr: Long,
    val category: String,
    val counterparty: String = "", // Source (recette) ou Bénéficiaire (dépense)
    val motif: String,
    val justification: String = "",
    val description: String = "",
    val reference: String = "",
    val receiptPath: String = "",
    val projectId: Long? = null,
    val financialPlanId: Long? = null,
    val responsibleContactId: Long? = null,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "transfers",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceOrganizationId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["destinationOrganizationId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = FinancialAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceAccountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = FinancialAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["destinationAccountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["sourceOrganizationId"]),
        Index(value = ["destinationOrganizationId"]),
        Index(value = ["sourceAccountId"]),
        Index(value = ["destinationAccountId"]),
        Index(value = ["dateEpochDay"])
    ]
)
data class TransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceOrganizationId: Long,
    val destinationOrganizationId: Long,
    val sourceAccountId: Long,
    val destinationAccountId: Long,
    val amountAr: Long,
    val dateEpochDay: Long,
    val motif: String,
    val reference: String = "",
    val isCrossOrganization: Boolean = false,
    val isExplicitlyValidated: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["organizationId"]), Index(value = ["dueEpochDay"])]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val organizationId: Long,
    val accountId: Long? = null,
    val creditorName: String,
    val motif: String,
    val principalAmountAr: Long,
    val interestAmountAr: Long = 0L,
    val paidAmountAr: Long = 0L,
    val startEpochDay: Long,
    val dueEpochDay: Long,
    val status: String = "EN_COURS", // EN_COURS, PARTIEL, SOLDE, EN_RETARD
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val totalDueAr: Long get() = principalAmountAr + interestAmountAr
    val remainingAr: Long get() = (totalDueAr - paidAmountAr).coerceAtLeast(0L)
}

@Serializable
@Entity(
    tableName = "receivables",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["organizationId"]), Index(value = ["dueEpochDay"])]
)
data class ReceivableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val organizationId: Long,
    val accountId: Long? = null,
    val debtorName: String,
    val motif: String,
    val principalAmountAr: Long,
    val interestAmountAr: Long = 0L,
    val collectedAmountAr: Long = 0L,
    val startEpochDay: Long,
    val dueEpochDay: Long,
    val status: String = "EN_COURS", // EN_COURS, PARTIEL, RECOUVRE, EN_RETARD
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val totalExpectedAr: Long get() = principalAmountAr + interestAmountAr
    val remainingAr: Long get() = (totalExpectedAr - collectedAmountAr).coerceAtLeast(0L)
}

@Serializable
@Entity(
    tableName = "annual_budgets",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["organizationId", "year"], unique = true)]
)
data class AnnualBudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val organizationId: Long,
    val year: Int,
    val title: String,
    val plannedRevenueAr: Long = 0L,
    val plannedExpenseAr: Long = 0L,
    val plannedInvestmentAr: Long = 0L,
    val plannedSavingsAr: Long = 0L,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "financial_plans",
    foreignKeys = [
        ForeignKey(
            entity = OrganizationEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizationId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["organizationId"]),
        Index(value = ["year"]),
        Index(value = ["projectId"])
    ]
)
data class FinancialPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val organizationId: Long,
    val year: Int,
    val name: String,
    val nature: String, // RECETTE, DEPENSE, INVESTISSEMENT, ECONOMIE, FINANCEMENT
    val motif: String,
    val justification: String = "",
    val objective: String = "",
    val plannedAmountAr: Long,
    val m01: Long = 0L,
    val m02: Long = 0L,
    val m03: Long = 0L,
    val m04: Long = 0L,
    val m05: Long = 0L,
    val m06: Long = 0L,
    val m07: Long = 0L,
    val m08: Long = 0L,
    val m09: Long = 0L,
    val m10: Long = 0L,
    val m11: Long = 0L,
    val m12: Long = 0L,
    val actionsToTake: String = "",
    val responsibleName: String = "",
    val dueEpochDay: Long? = null,
    val expectedResult: String = "",
    val actualResultNote: String = "",
    val projectId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val q1PlannedAr: Long get() = m01 + m02 + m03
    val q2PlannedAr: Long get() = m04 + m05 + m06
    val q3PlannedAr: Long get() = m07 + m08 + m09
    val q4PlannedAr: Long get() = m10 + m11 + m12

    fun monthlyValues(): List<Long> = listOf(m01, m02, m03, m04, m05, m06, m07, m08, m09, m10, m11, m12)
}
