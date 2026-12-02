package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.OrganizationEntity
import com.example.data.local.entity.OwnerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CoreDao {
    @Query("SELECT * FROM owner WHERE id = 1")
    fun observeOwner(): Flow<OwnerEntity?>

    @Query("SELECT * FROM owner WHERE id = 1")
    suspend fun getOwnerOnce(): OwnerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOwner(owner: OwnerEntity)

    @Query("SELECT * FROM organizations WHERE isArchived = 0 ORDER BY isDefaultSystem DESC, id ASC")
    fun observeActiveOrganizations(): Flow<List<OrganizationEntity>>

    @Query("SELECT * FROM organizations ORDER BY isDefaultSystem DESC, id ASC")
    fun observeAllOrganizations(): Flow<List<OrganizationEntity>>

    @Query("SELECT * FROM organizations ORDER BY id ASC")
    suspend fun getAllOrganizationsOnce(): List<OrganizationEntity>

    @Query("SELECT * FROM organizations WHERE id = :id")
    suspend fun getOrganizationById(id: Long): OrganizationEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrganization(organization: OrganizationEntity): Long

    @Update
    suspend fun updateOrganization(organization: OrganizationEntity)

    @Query("SELECT * FROM categories ORDER BY scope ASC, name ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE scope = :scope ORDER BY name ASC")
    fun observeCategoriesByScope(scope: String): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: Long)

    @Query("SELECT * FROM audit_logs ORDER BY timestampMillis DESC LIMIT 250")
    fun observeRecentAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insertAuditLog(log: AuditLogEntity): Long
}
