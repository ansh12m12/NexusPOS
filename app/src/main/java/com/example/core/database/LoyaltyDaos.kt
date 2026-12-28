package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class CustomerPointsSummary(
    @ColumnInfo(name = "customer_id") val customerId: String,
    val balance: Int,
    @ColumnInfo(name = "lifetime_earned") val lifetimeEarned: Int
)

data class LoyaltyTodaySummary(
    @ColumnInfo(name = "issued_today") val issuedToday: Int = 0,
    @ColumnInfo(name = "redeemed_today") val redeemedToday: Int = 0
)

@Dao
interface LoyaltyConfigDao {
    @Query("SELECT * FROM loyalty_config WHERE org_id = :orgId LIMIT 1")
    fun observeConfig(orgId: String): Flow<LoyaltyConfigEntity?>

    @Query("SELECT * FROM loyalty_config WHERE org_id = :orgId LIMIT 1")
    suspend fun getConfig(orgId: String): LoyaltyConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: LoyaltyConfigEntity)
}

@Dao
interface LoyaltyCardDao {
    @Query("SELECT * FROM loyalty_cards WHERE org_id = :orgId ORDER BY issued_at_ms DESC LIMIT 300")
    fun observeAll(orgId: String): Flow<List<LoyaltyCardEntity>>

    @Query("SELECT * FROM loyalty_cards WHERE org_id = :orgId AND status = 'ACTIVE' ORDER BY issued_at_ms DESC LIMIT 300")
    fun observeActive(orgId: String): Flow<List<LoyaltyCardEntity>>

    @Query("SELECT * FROM loyalty_cards WHERE org_id = :orgId AND customer_id = :customerId ORDER BY version DESC")
    fun observeByCustomer(orgId: String, customerId: String): Flow<List<LoyaltyCardEntity>>

    @Query("SELECT * FROM loyalty_cards WHERE org_id = :orgId AND customer_id = :customerId AND status = 'ACTIVE' ORDER BY version DESC LIMIT 1")
    suspend fun getActiveForCustomer(orgId: String, customerId: String): LoyaltyCardEntity?

    @Query("SELECT COALESCE(MAX(version), 0) FROM loyalty_cards WHERE org_id = :orgId AND customer_id = :customerId")
    suspend fun getMaxVersionForCustomer(orgId: String, customerId: String): Int

    @Query("SELECT * FROM loyalty_cards WHERE id = :cardId LIMIT 1")
    suspend fun getById(cardId: String): LoyaltyCardEntity?

    @Query("SELECT * FROM loyalty_cards WHERE token_id = :tokenId LIMIT 1")
    suspend fun getByTokenId(tokenId: String): LoyaltyCardEntity?

    @Query("SELECT COUNT(*) FROM loyalty_cards WHERE org_id = :orgId")
    suspend fun countByOrg(orgId: String): Int

    @Query("SELECT card_number FROM loyalty_cards WHERE org_id = :orgId")
    suspend fun getCardNumbersByOrg(orgId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(card: LoyaltyCardEntity)

    @Query("UPDATE loyalty_cards SET status = :status, revoked_at_ms = :revokedAtMs, revoke_reason = :reason WHERE id = :cardId")
    suspend fun updateStatus(cardId: String, status: String, revokedAtMs: Long, reason: String)
}

@Dao
interface LoyaltyLedgerDao {
    @Query("SELECT * FROM loyalty_ledger WHERE org_id = :orgId ORDER BY created_at_ms DESC LIMIT :limit")
    fun observeRecent(orgId: String, limit: Int = 250): Flow<List<LoyaltyLedgerEntity>>

    @Query("SELECT * FROM loyalty_ledger WHERE org_id = :orgId AND customer_id = :customerId ORDER BY created_at_ms DESC LIMIT 200")
    fun observeByCustomer(orgId: String, customerId: String): Flow<List<LoyaltyLedgerEntity>>

    @Query("SELECT * FROM loyalty_ledger WHERE org_id = :orgId AND customer_id = :customerId ORDER BY created_at_ms ASC")
    suspend fun getByCustomerAsc(orgId: String, customerId: String): List<LoyaltyLedgerEntity>

    @Query("SELECT COALESCE(SUM(points_delta), 0) FROM loyalty_ledger WHERE org_id = :orgId AND customer_id = :customerId")
    suspend fun getCustomerBalance(orgId: String, customerId: String): Int

    @Query("""
        SELECT COALESCE(SUM(points_delta), 0)
        FROM loyalty_ledger
        WHERE org_id = :orgId AND customer_id = :customerId AND points_delta > 0 AND entry_type = 'EARN'
    """)
    suspend fun getCustomerLifetimeEarned(orgId: String, customerId: String): Int

    @Query("""
        SELECT
            customer_id,
            COALESCE(SUM(points_delta), 0) AS balance,
            COALESCE(SUM(CASE WHEN entry_type = 'EARN' AND points_delta > 0 THEN points_delta ELSE 0 END), 0) AS lifetime_earned
        FROM loyalty_ledger
        WHERE org_id = :orgId
        GROUP BY customer_id
    """)
    fun observeCustomerSummaries(orgId: String): Flow<List<CustomerPointsSummary>>

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN entry_type = 'EARN' AND points_delta > 0 THEN points_delta ELSE 0 END), 0) AS issued_today,
            COALESCE(SUM(CASE WHEN entry_type = 'REDEEM' AND points_delta < 0 THEN -points_delta ELSE 0 END), 0) AS redeemed_today
        FROM loyalty_ledger
        WHERE org_id = :orgId AND created_at_ms >= :startMs
    """)
    fun observeTodaySummary(orgId: String, startMs: Long): Flow<LoyaltyTodaySummary>

    @Query("SELECT EXISTS(SELECT 1 FROM loyalty_ledger WHERE idempotency_key = :key)")
    suspend fun existsByIdempotencyKey(key: String): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun append(entry: LoyaltyLedgerEntity)
}

@Dao
interface LoyaltyRewardDao {
    @Query("SELECT * FROM loyalty_rewards WHERE org_id = :orgId ORDER BY points_cost ASC")
    fun observeAll(orgId: String): Flow<List<LoyaltyRewardEntity>>

    @Query("SELECT * FROM loyalty_rewards WHERE org_id = :orgId AND active = 1 ORDER BY points_cost ASC")
    fun observeActive(orgId: String): Flow<List<LoyaltyRewardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reward: LoyaltyRewardEntity)

    @Query("UPDATE loyalty_rewards SET active = :active WHERE id = :id")
    suspend fun setActive(id: String, active: Boolean)
}
