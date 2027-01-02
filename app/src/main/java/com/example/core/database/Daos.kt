package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OrganisationDao {
    @Query("SELECT * FROM organisations WHERE owner_uid = :ownerUid ORDER BY created_at_ms ASC LIMIT 1")
    fun observeByOwner(ownerUid: String): Flow<OrganisationEntity?>

    @Query("SELECT * FROM organisations WHERE owner_uid = :ownerUid ORDER BY created_at_ms ASC")
    fun observeAllByOwner(ownerUid: String): Flow<List<OrganisationEntity>>

    @Query("SELECT * FROM organisations WHERE owner_uid = :ownerUid ORDER BY created_at_ms ASC")
    suspend fun getAllByOwner(ownerUid: String): List<OrganisationEntity>

    @Query("SELECT * FROM organisations WHERE owner_uid = :ownerUid ORDER BY created_at_ms ASC LIMIT 1")
    suspend fun getByOwner(ownerUid: String): OrganisationEntity?

    @Query("SELECT * FROM organisations WHERE id = :orgId LIMIT 1")
    suspend fun getById(orgId: String): OrganisationEntity?

    @Query("SELECT * FROM organisations WHERE id = :orgId LIMIT 1")
    fun observeById(orgId: String): Flow<OrganisationEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(org: OrganisationEntity)

    @Update
    suspend fun update(org: OrganisationEntity)

    @Query("UPDATE organisations SET sync_state = :syncState, updated_at_ms = :updatedAtMs WHERE id = :orgId")
    suspend fun markSyncState(orgId: String, syncState: String, updatedAtMs: Long)

    @Query("DELETE FROM organisations WHERE id = :orgId")
    suspend fun deleteById(orgId: String)
}

@Dao
interface BranchDao {
    @Query("SELECT * FROM branches WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    fun observeByOrg(orgId: String): Flow<List<BranchEntity>>

    @Query("SELECT * FROM branches WHERE org_id = :orgId ORDER BY created_at_ms ASC LIMIT 1")
    suspend fun getPrimaryBranch(orgId: String): BranchEntity?

    @Query("SELECT * FROM branches WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllByOrg(orgId: String): List<BranchEntity>

    @Query("SELECT * FROM branches WHERE id = :branchId LIMIT 1")
    suspend fun getById(branchId: String): BranchEntity?

    @Query("SELECT * FROM branches WHERE org_id = :orgId AND branch_code = :branchCode LIMIT 1")
    suspend fun getByCode(orgId: String, branchCode: String): BranchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(branch: BranchEntity)

    @Query("UPDATE branches SET active = :active, updated_at_ms = :updatedAtMs WHERE id = :branchId")
    suspend fun setActive(branchId: String, active: Boolean, updatedAtMs: Long)

    @Query("UPDATE branches SET sync_state = :syncState WHERE id = :branchId")
    suspend fun markSyncState(branchId: String, syncState: String)
}

@Dao
interface EmployeeDao {
    @Query("SELECT * FROM employees WHERE org_id = :orgId ORDER BY CASE role WHEN 'OWNER' THEN 0 WHEN 'MANAGER' THEN 1 WHEN 'CASHIER' THEN 2 ELSE 3 END, display_name ASC")
    fun observeByOrg(orgId: String): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM employees WHERE id = :employeeId LIMIT 1")
    suspend fun getById(employeeId: String): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllByOrg(orgId: String): List<EmployeeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(employee: EmployeeEntity)

    @Query("UPDATE employees SET active = :active, updated_at_ms = :updatedAtMs WHERE id = :employeeId")
    suspend fun setActive(employeeId: String, active: Boolean, updatedAtMs: Long)

    @Query("SELECT COUNT(*) FROM employees WHERE org_id = :orgId AND active = 1")
    suspend fun countActive(orgId: String): Int
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs WHERE org_id = :orgId ORDER BY created_at_ms DESC LIMIT :limit")
    fun observeRecent(orgId: String, limit: Int = 200): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs WHERE id = :logId LIMIT 1")
    suspend fun getById(logId: String): AuditLogEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun append(entry: AuditLogEntity)

    @Query("UPDATE audit_logs SET sync_state = :syncState WHERE id = :logId")
    suspend fun markSyncState(logId: String, syncState: String)
}

@Dao
interface SyncQueueDao {
    @Query("SELECT COUNT(*) FROM sync_queue WHERE org_id = :orgId AND status IN ('PENDING', 'FAILED')")
    fun observePendingCount(orgId: String): Flow<Int>

    @Query("SELECT * FROM sync_queue WHERE org_id = :orgId ORDER BY CASE status WHEN 'FAILED' THEN 0 WHEN 'PENDING' THEN 1 ELSE 2 END, created_at_ms DESC LIMIT 150")
    fun observeAll(orgId: String): Flow<List<SyncQueueEntity>>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE org_id = :orgId AND status = 'SYNCED'")
    fun observeSyncedCount(orgId: String): Flow<Int>

    @Query("SELECT * FROM sync_queue WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SyncQueueEntity?

    @Query("SELECT * FROM sync_queue WHERE org_id = :orgId AND status IN ('PENDING', 'FAILED') ORDER BY created_at_ms ASC LIMIT :limit")
    suspend fun getPendingBatch(orgId: String, limit: Int = 50): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue WHERE org_id = :orgId AND status IN ('PENDING', 'FAILED') AND next_retry_ms <= :nowMs ORDER BY next_retry_ms ASC, created_at_ms ASC LIMIT :limit")
    suspend fun getReadyPendingBatch(orgId: String, nowMs: Long, limit: Int = 50): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(item: SyncQueueEntity)

    @Query("UPDATE sync_queue SET status = :status, retry_count = :retryCount, last_error = :lastError, next_retry_ms = :nextRetryMs WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, retryCount: Int, lastError: String, nextRetryMs: Long)

    @Query("SELECT COUNT(*) FROM sync_queue WHERE org_id = :orgId AND status IN ('PENDING', 'FAILED')")
    suspend fun countPending(orgId: String): Int

    @Query("DELETE FROM sync_queue WHERE status = 'SYNCED' AND created_at_ms < :olderThanMs")
    suspend fun pruneSyncedOlderThan(olderThanMs: Long): Int
}

@Dao
interface SettingDao {
    @Query("SELECT * FROM settings WHERE org_id = :orgId")
    fun observeAll(orgId: String): Flow<List<BusinessSettingEntity>>

    @Query("SELECT setting_value FROM settings WHERE org_id = :orgId AND setting_key = :key LIMIT 1")
    suspend fun getValue(orgId: String, key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(setting: BusinessSettingEntity)
}
