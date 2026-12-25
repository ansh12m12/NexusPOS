package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "loyalty_config")
data class LoyaltyConfigEntity(
    @PrimaryKey @ColumnInfo(name = "org_id") val orgId: String,
    val enabled: Boolean = true,
    @ColumnInfo(name = "spend_unit_amount") val spendUnitAmount: Double = 100.0,
    @ColumnInfo(name = "points_per_unit") val pointsPerUnit: Int = 1,
    @ColumnInfo(name = "redeem_value_per_point") val redeemValuePerPoint: Double = 1.0,
    @ColumnInfo(name = "min_redeem_points") val minRedeemPoints: Int = 10,
    @ColumnInfo(name = "max_redeem_percent_of_bill") val maxRedeemPercentOfBill: Double = 50.0,
    @ColumnInfo(name = "point_expiry_days") val pointExpiryDays: Int = 365,
    @ColumnInfo(name = "silver_min_points") val silverMinPoints: Int = 500,
    @ColumnInfo(name = "gold_min_points") val goldMinPoints: Int = 1500,
    @ColumnInfo(name = "platinum_min_points") val platinumMinPoints: Int = 4000,
    @ColumnInfo(name = "silver_multiplier") val silverMultiplier: Double = 1.25,
    @ColumnInfo(name = "gold_multiplier") val goldMultiplier: Double = 1.5,
    @ColumnInfo(name = "platinum_multiplier") val platinumMultiplier: Double = 2.0,
    @ColumnInfo(name = "hmac_secret_b64") val hmacSecretB64: String,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

/**
 * Opaque HMAC-SHA256 signed QR membership cards.
 * Zero customer PII is embedded in the QR payload.
 */
@Entity(
    tableName = "loyalty_cards",
    indices = [
        Index(value = ["token_id"], unique = true),
        Index(value = ["org_id", "customer_id", "status"])
    ]
)
data class LoyaltyCardEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "token_id") val tokenId: String,
    @ColumnInfo(name = "card_number") val cardNumber: String,
    val version: Int = 1,
    val status: String = "ACTIVE", // ACTIVE, REVOKED, REPLACED
    @ColumnInfo(name = "qr_payload") val qrPayload: String,
    @ColumnInfo(name = "issued_at_ms") val issuedAtMs: Long,
    @ColumnInfo(name = "revoked_at_ms") val revokedAtMs: Long = 0L,
    @ColumnInfo(name = "revoke_reason") val revokeReason: String = ""
)

/**
 * STRICT APPEND-ONLY loyalty points ledger.
 * Customer points balance is always SUM(points_delta).
 * Idempotency key prevents duplicate scan/earn/redeem posting.
 */
@Entity(
    tableName = "loyalty_ledger",
    indices = [
        Index(value = ["idempotency_key"], unique = true),
        Index(value = ["org_id", "customer_id", "created_at_ms"]),
        Index(value = ["org_id", "created_at_ms"])
    ]
)
data class LoyaltyLedgerEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    @ColumnInfo(name = "branch_id") val branchId: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "card_token_id") val cardTokenId: String = "",
    @ColumnInfo(name = "entry_type") val entryType: String, // EARN, REDEEM, ADJUST, RETURN_REVERSAL, EXPIRE
    @ColumnInfo(name = "ref_id") val refId: String = "",
    @ColumnInfo(name = "points_delta") val pointsDelta: Int,
    @ColumnInfo(name = "balance_after") val balanceAfter: Int,
    @ColumnInfo(name = "bill_amount") val billAmount: Double = 0.0,
    val note: String = "",
    @ColumnInfo(name = "employee_id") val employeeId: String,
    @ColumnInfo(name = "employee_name") val employeeName: String,
    @ColumnInfo(name = "expires_at_ms") val expiresAtMs: Long = 0L,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "loyalty_rewards",
    indices = [Index(value = ["org_id", "active"])]
)
data class LoyaltyRewardEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "org_id") val orgId: String,
    val title: String,
    val description: String = "",
    @ColumnInfo(name = "points_cost") val pointsCost: Int,
    @ColumnInfo(name = "reward_type") val rewardType: String = "DISCOUNT_FIXED", // DISCOUNT_FIXED, DISCOUNT_PERCENT, FREE_ITEM
    @ColumnInfo(name = "reward_value") val rewardValue: Double = 0.0,
    val active: Boolean = true,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)
