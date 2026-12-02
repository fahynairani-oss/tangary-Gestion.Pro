package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ActionPlanEntity
import com.example.data.local.entity.AnnualBudgetEntity
import com.example.data.local.entity.FinancialPlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanningDao {
    @Query("SELECT * FROM annual_budgets ORDER BY year DESC, organizationId ASC")
    fun observeAllBudgets(): Flow<List<AnnualBudgetEntity>>

    @Query("SELECT * FROM annual_budgets WHERE organizationId = :orgId AND year = :year LIMIT 1")
    suspend fun getBudgetForOrgAndYear(orgId: Long, year: Int): AnnualBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnnualBudget(budget: AnnualBudgetEntity): Long

    @Query("DELETE FROM annual_budgets WHERE id = :id")
    suspend fun deleteAnnualBudget(id: Long)

    @Query("SELECT * FROM financial_plans ORDER BY year DESC, id DESC")
    fun observeAllFinancialPlans(): Flow<List<FinancialPlanEntity>>

    @Query("SELECT * FROM financial_plans WHERE organizationId = :orgId AND year = :year ORDER BY id DESC")
    fun observePlansByOrgAndYear(orgId: Long, year: Int): Flow<List<FinancialPlanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinancialPlan(plan: FinancialPlanEntity): Long

    @Update
    suspend fun updateFinancialPlan(plan: FinancialPlanEntity)

    @Query("DELETE FROM financial_plans WHERE id = :id")
    suspend fun deleteFinancialPlan(id: Long)

    @Query("SELECT * FROM action_plans ORDER BY dueEpochDay ASC, id DESC")
    fun observeAllActionPlans(): Flow<List<ActionPlanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActionPlan(actionPlan: ActionPlanEntity): Long

    @Update
    suspend fun updateActionPlan(actionPlan: ActionPlanEntity)

    @Query("DELETE FROM action_plans WHERE id = :id")
    suspend fun deleteActionPlan(id: Long)
}
