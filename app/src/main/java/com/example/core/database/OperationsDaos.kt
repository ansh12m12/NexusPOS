package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BranchTransferDao {
    @Query("SELECT * FROM branch_transfers WHERE org_id = :orgId ORDER BY created_at_ms DESC LIMIT 200")
    fun observeAll(orgId: String): Flow<List<BranchTransferEntity>>

    @Query("SELECT * FROM branch_transfers WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllForBackup(orgId: String): List<BranchTransferEntity>

    @Query("SELECT COUNT(*) FROM branch_transfers WHERE org_id = :orgId")
    suspend fun countByOrg(orgId: String): Int

    @Query("SELECT transfer_no FROM branch_transfers WHERE org_id = :orgId AND transfer_no LIKE :prefix || '%'")
    suspend fun getTransferNumbersWithPrefix(orgId: String, prefix: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transfer: BranchTransferEntity)
}

@Dao
interface BackupRecordDao {
    @Query("SELECT * FROM backup_records WHERE org_id = :orgId ORDER BY created_at_ms DESC LIMIT 100")
    fun observeAll(orgId: String): Flow<List<BackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: BackupRecordEntity)
}

@Dao
interface SyncConflictDao {
    @Query("SELECT * FROM sync_conflicts WHERE org_id = :orgId ORDER BY CASE status WHEN 'OPEN' THEN 0 ELSE 1 END, created_at_ms DESC LIMIT 100")
    fun observeAll(orgId: String): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE org_id = :orgId AND status = 'OPEN' ORDER BY created_at_ms DESC")
    fun observeOpen(orgId: String): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SyncConflictEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conflict: SyncConflictEntity)

    @Query("UPDATE sync_conflicts SET status = :status, resolved_at_ms = :resolvedAtMs WHERE id = :id")
    suspend fun resolve(id: String, status: String, resolvedAtMs: Long)

    @Query("SELECT COUNT(*) FROM sync_conflicts WHERE org_id = :orgId AND status = 'OPEN'")
    suspend fun countOpen(orgId: String): Int

    @Query("DELETE FROM sync_conflicts WHERE org_id = :orgId AND status != 'OPEN' AND resolved_at_ms > 0 AND resolved_at_ms < :olderThanMs")
    suspend fun pruneResolvedOlderThan(orgId: String, olderThanMs: Long): Int
}

@Dao
interface PharmacyDispenseDao {
    @Query("SELECT * FROM pharmacy_dispense_logs WHERE org_id = :orgId ORDER BY created_at_ms DESC LIMIT 200")
    fun observeAll(orgId: String): Flow<List<PharmacyDispenseLogEntity>>

    @Query("SELECT * FROM pharmacy_dispense_logs WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllForBackup(orgId: String): List<PharmacyDispenseLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: PharmacyDispenseLogEntity)
}
