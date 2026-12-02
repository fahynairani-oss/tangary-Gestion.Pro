package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.entity.ReceivableEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    // --- Comptes & Caisses ---
    @Query("SELECT * FROM financial_accounts WHERE isArchived = 0 ORDER BY organizationId ASC, name ASC")
    fun observeAllAccounts(): Flow<List<FinancialAccountEntity>>

    @Query("SELECT * FROM financial_accounts WHERE organizationId = :orgId AND isArchived = 0 ORDER BY name ASC")
    fun observeAccountsByOrganization(orgId: Long): Flow<List<FinancialAccountEntity>>

    @Query("SELECT * FROM financial_accounts WHERE id = :accountId")
    suspend fun getAccountById(accountId: Long): FinancialAccountEntity?

    @Query("SELECT * FROM financial_accounts WHERE organizationId = :orgId")
    suspend fun getAccountsByOrgOnce(orgId: Long): List<FinancialAccountEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: FinancialAccountEntity): Long

    @Update
    suspend fun updateAccount(account: FinancialAccountEntity)

    @Query("UPDATE financial_accounts SET currentBalanceAr = currentBalanceAr + :deltaAr WHERE id = :accountId")
    suspend fun adjustAccountBalance(accountId: Long, deltaAr: Long)

    // --- Transactions (Recettes & Dépenses) ---
    @Query("SELECT * FROM transactions WHERE isArchived = 0 ORDER BY dateEpochDay DESC, id DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE organizationId = :orgId AND isArchived = 0 ORDER BY dateEpochDay DESC, id DESC")
    fun observeTransactionsByOrganization(orgId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE organizationId = :orgId AND dateEpochDay BETWEEN :startDay AND :endDay AND isArchived = 0")
    suspend fun getTransactionsForOrgInPeriod(orgId: Long, startDay: Long, endDay: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE financialPlanId = :planId AND isArchived = 0")
    suspend fun getTransactionsForPlan(planId: Long): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransactionRaw(tx: TransactionEntity): Long

    @Update
    suspend fun updateTransactionRaw(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionRaw(id: Long)

    @Transaction
    suspend fun recordTransactionAtomically(tx: TransactionEntity): Long {
        val account = getAccountById(tx.accountId)
            ?: throw IllegalStateException("Compte introuvable (${tx.accountId})")
        require(account.organizationId == tx.organizationId) {
            "Isolation financière violée : le compte appartient à l'organisation ${account.organizationId}, pas ${tx.organizationId}."
        }
        require(tx.amountAr > 0L) { "Le montant doit être strictement positif." }
        val delta = if (tx.type == "RECETTE") tx.amountAr else -tx.amountAr
        adjustAccountBalance(tx.accountId, delta)
        return insertTransactionRaw(tx)
    }

    @Transaction
    suspend fun deleteTransactionAtomically(txId: Long) {
        val tx = getTransactionById(txId) ?: return
        val delta = if (tx.type == "RECETTE") -tx.amountAr else tx.amountAr
        adjustAccountBalance(tx.accountId, delta)
        deleteTransactionRaw(txId)
    }

    // --- Transferts ---
    @Query("SELECT * FROM transfers ORDER BY dateEpochDay DESC, id DESC")
    fun observeAllTransfers(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers WHERE sourceOrganizationId = :orgId OR destinationOrganizationId = :orgId ORDER BY dateEpochDay DESC, id DESC")
    fun observeTransfersForOrganization(orgId: Long): Flow<List<TransferEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransferRaw(transfer: TransferEntity): Long

    @Query("SELECT * FROM transfers WHERE id = :id")
    suspend fun getTransferById(id: Long): TransferEntity?

    @Query("DELETE FROM transfers WHERE id = :id")
    suspend fun deleteTransferRaw(id: Long)

    /**
     * Exécute un transfert sans jamais créer de fausse recette ni dépense.
     * Les transferts inter-organisations requièrent une validation explicite.
     */
    @Transaction
    suspend fun executeTransferAtomically(transfer: TransferEntity): Long {
        val src = getAccountById(transfer.sourceAccountId)
            ?: throw IllegalStateException("Compte source introuvable")
        val dst = getAccountById(transfer.destinationAccountId)
            ?: throw IllegalStateException("Compte destinataire introuvable")
        require(src.id != dst.id) { "Les comptes source et destinataire doivent être différents." }
        require(src.organizationId == transfer.sourceOrganizationId) {
            "Le compte source n'appartient pas à l'organisation source."
        }
        require(dst.organizationId == transfer.destinationOrganizationId) {
            "Le compte destinataire n'appartient pas à l'organisation destinataire."
        }
        require(transfer.amountAr > 0L) { "Le montant du transfert doit être positif." }
        val isCross = src.organizationId != dst.organizationId
        if (isCross) {
            require(transfer.isExplicitlyValidated) {
                "Un transfert inter-organisations doit être explicitement validé."
            }
        }
        adjustAccountBalance(src.id, -transfer.amountAr)
        adjustAccountBalance(dst.id, transfer.amountAr)
        return insertTransferRaw(transfer.copy(isCrossOrganization = isCross))
    }

    // --- Dettes & Créances ---
    @Query("SELECT * FROM debts ORDER BY dueEpochDay ASC")
    fun observeAllDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE organizationId = :orgId ORDER BY dueEpochDay ASC")
    fun observeDebtsByOrganization(orgId: Long): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getDebtById(id: Long): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtEntity): Long

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteDebt(id: Long)

    @Query("SELECT * FROM receivables ORDER BY dueEpochDay ASC")
    fun observeAllReceivables(): Flow<List<ReceivableEntity>>

    @Query("SELECT * FROM receivables WHERE organizationId = :orgId ORDER BY dueEpochDay ASC")
    fun observeReceivablesByOrganization(orgId: Long): Flow<List<ReceivableEntity>>

    @Query("SELECT * FROM receivables WHERE id = :id")
    suspend fun getReceivableById(id: Long): ReceivableEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceivable(receivable: ReceivableEntity): Long

    @Update
    suspend fun updateReceivable(receivable: ReceivableEntity)

    @Query("DELETE FROM receivables WHERE id = :id")
    suspend fun deleteReceivable(id: Long)
}
