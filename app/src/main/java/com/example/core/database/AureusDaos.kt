package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordActivityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RecordActivityEntity)

    @Query("""
        SELECT * FROM record_activities
        WHERE org_id = :orgId AND entity_type = :entityType AND entity_id = :entityId
        ORDER BY created_at_ms DESC
        LIMIT 200
    """)
    fun observeForRecord(orgId: String, entityType: String, entityId: String): Flow<List<RecordActivityEntity>>

    @Query("""
        SELECT * FROM record_activities
        WHERE org_id = :orgId AND activity_type = 'FOLLOW_UP' AND is_done = 0
        ORDER BY CASE WHEN due_at_ms > 0 THEN due_at_ms ELSE 9223372036854775807 END ASC, created_at_ms DESC
        LIMIT 200
    """)
    fun observeOpenFollowUps(orgId: String): Flow<List<RecordActivityEntity>>

    @Query("""
        SELECT COUNT(*) FROM record_activities
        WHERE org_id = :orgId AND activity_type = 'FOLLOW_UP' AND is_done = 0
    """)
    fun observeOpenFollowUpCount(orgId: String): Flow<Int>

    @Query("UPDATE record_activities SET is_done = :done, completed_at_ms = :completedAtMs WHERE id = :id")
    suspend fun setDone(id: String, done: Boolean, completedAtMs: Long)

    @Query("DELETE FROM record_activities WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM record_activities WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecordActivityEntity?
}
