package com.example.core.data

import androidx.room.withTransaction
import com.example.core.database.AuditLogEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.CustomerPointsSummary
import com.example.core.database.LoyaltyCardEntity
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.LoyaltyLedgerEntity
import com.example.core.database.LoyaltyRewardEntity
import com.example.core.database.LoyaltyTodaySummary
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.ValidationGuards
import com.example.core.security.EmployeeRole
import com.example.core.security.LoyaltyQrEngine
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.floor

enum class LoyaltyTier(val label: String) {
    BRONZE("Bronze"),
    SILVER("Silver"),
    GOLD("Gold"),
    PLATINUM("Platinum")
}

data class TierInfo(
    val tier: LoyaltyTier,
    val multiplier: Double,
    val nextTierLabel: String?,
    val pointsToNextTier: Int
)

sealed class QrVerificationResult {
    data class Valid(
        val card: LoyaltyCardEntity,
        val customer: CustomerEntity,
        val pointsBalance: Int,
        val tierInfo: TierInfo
    ) : QrVerificationResult()

    data class Invalid(val reason: String) : QrVerificationResult()
}

object LoyaltyTierCalculator {
    fun evaluate(lifetimeEarned: Int, config: LoyaltyConfigEntity): TierInfo = when {
        lifetimeEarned >= config.platinumMinPoints -> TierInfo(
            tier = LoyaltyTier.PLATINUM,
            multiplier = config.platinumMultiplier,
            nextTierLabel = null,
            pointsToNextTier = 0
        )
        lifetimeEarned >= config.goldMinPoints -> TierInfo(
            tier = LoyaltyTier.GOLD,
            multiplier = config.goldMultiplier,
            nextTierLabel = LoyaltyTier.PLATINUM.label,
            pointsToNextTier = (config.platinumMinPoints - lifetimeEarned).coerceAtLeast(0)
        )
        lifetimeEarned >= config.silverMinPoints -> TierInfo(
            tier = LoyaltyTier.SILVER,
            multiplier = config.silverMultiplier,
            nextTierLabel = LoyaltyTier.GOLD.label,
            pointsToNextTier = (config.goldMinPoints - lifetimeEarned).coerceAtLeast(0)
        )
        else -> TierInfo(
            tier = LoyaltyTier.BRONZE,
            multiplier = 1.0,
            nextTierLabel = LoyaltyTier.SILVER.label,
            pointsToNextTier = (config.silverMinPoints - lifetimeEarned).coerceAtLeast(0)
        )
    }

    fun calculateEarnedPoints(
        eligibleSpend: Double,
        config: LoyaltyConfigEntity,
        multiplier: Double
    ): Int {
        if (
            !config.enabled ||
            !eligibleSpend.isFinite() || eligibleSpend <= 0.0 ||
            !config.spendUnitAmount.isFinite() || config.spendUnitAmount <= 0.0 ||
            config.pointsPerUnit <= 0
        ) {
            return 0
        }
        val safeMult = if (multiplier.isFinite()) multiplier.coerceAtLeast(1.0) else 1.0
        val base = floor(eligibleSpend / config.spendUnitAmount) * config.pointsPerUnit
        val total = floor(base * safeMult)
        return if (!total.isFinite()) 0 else total.toInt().coerceAtLeast(0)
    }

    fun maxRedeemablePoints(
        availableBalance: Int,
        billAmount: Double,
        config: LoyaltyConfigEntity
    ): Int {
        if (
            !config.enabled ||
            availableBalance < config.minRedeemPoints ||
            !config.redeemValuePerPoint.isFinite() || config.redeemValuePerPoint <= 0.0 ||
            !billAmount.isFinite() || billAmount <= 0.0
        ) {
            return 0
        }
        val maxPct = if (config.maxRedeemPercentOfBill.isFinite()) config.maxRedeemPercentOfBill.coerceIn(0.0, 100.0) else 0.0
        val maxBillValue = billAmount * (maxPct / 100.0)
        val rawCap = floor(maxBillValue / config.redeemValuePerPoint)
        if (!rawCap.isFinite()) return 0
        return minOf(availableBalance, rawCap.toInt()).coerceAtLeast(0)
    }
}

class LoyaltyRepository(private val db: RetailCoreDatabase) {

    fun observeConfig(orgId: String): Flow<LoyaltyConfigEntity?> =
        db.loyaltyConfigDao().observeConfig(orgId)

    fun observeCards(orgId: String): Flow<List<LoyaltyCardEntity>> =
        db.loyaltyCardDao().observeAll(orgId)

    fun observeCustomerCards(orgId: String, customerId: String): Flow<List<LoyaltyCardEntity>> =
        db.loyaltyCardDao().observeByCustomer(orgId, customerId)

    fun observeRecentLedger(orgId: String): Flow<List<LoyaltyLedgerEntity>> =
        db.loyaltyLedgerDao().observeRecent(orgId)

    fun observeCustomerLedger(orgId: String, customerId: String): Flow<List<LoyaltyLedgerEntity>> =
        db.loyaltyLedgerDao().observeByCustomer(orgId, customerId)

    fun observeCustomerSummaries(orgId: String): Flow<List<CustomerPointsSummary>> =
        db.loyaltyLedgerDao().observeCustomerSummaries(orgId)

    fun observeTodaySummary(orgId: String, startMs: Long = PosRepository.startOfTodayMs()): Flow<LoyaltyTodaySummary> =
        db.loyaltyLedgerDao().observeTodaySummary(orgId, startMs)

    fun observeRewards(orgId: String): Flow<List<LoyaltyRewardEntity>> =
        db.loyaltyRewardDao().observeAll(orgId)

    suspend fun getCustomerBalance(orgId: String, customerId: String): Int =
        db.loyaltyLedgerDao().getCustomerBalance(orgId, customerId)

    suspend fun getCustomerLifetimeEarned(orgId: String, customerId: String): Int =
        db.loyaltyLedgerDao().getCustomerLifetimeEarned(orgId, customerId)

    suspend fun ensureConfig(orgId: String): LoyaltyConfigEntity {
        val existing = db.loyaltyConfigDao().getConfig(orgId)
        if (existing != null) return existing
        val created = LoyaltyConfigEntity(
            orgId = orgId,
            hmacSecretB64 = LoyaltyQrEngine.generateSecretHex(),
            updatedAtMs = System.currentTimeMillis()
        )
        db.loyaltyConfigDao().upsert(created)
        return created
    }

    suspend fun saveConfig(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        updated: LoyaltyConfigEntity
    ): Result<LoyaltyConfigEntity> = runGuarded {
        requirePermission(actor.role, Permission.MANAGE_SETTINGS)
        ValidationGuards.requireFinitePositive(updated.spendUnitAmount, "Spend threshold")
        require(updated.pointsPerUnit >= 0) { "Points per unit cannot be negative." }
        ValidationGuards.requireFinitePositive(updated.redeemValuePerPoint, "Point value")
        ValidationGuards.requireFiniteInRange(updated.maxRedeemPercentOfBill, 1.0, 100.0, "Max redemption %")
        require(updated.silverMinPoints <= updated.goldMinPoints && updated.goldMinPoints <= updated.platinumMinPoints) {
            "Tier thresholds must ascend: Silver ≤ Gold ≤ Platinum."
        }
        val now = System.currentTimeMillis()
        val existing = ensureConfig(orgId)
        val saved = updated.copy(
            orgId = orgId,
            hmacSecretB64 = existing.hmacSecretB64, // Preserve signing key so issued cards stay valid
            updatedAtMs = now
        )
        db.loyaltyConfigDao().upsert(saved)
        appendAudit(orgId, branchId, actor, "LOYALTY_RULES_UPDATED", "LOYALTY", orgId, "Updated loyalty earn/redeem rules", now)
        saved
    }

    suspend fun issueOrReissueCard(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customer: CustomerEntity,
        reason: String = "Card issued"
    ): Result<LoyaltyCardEntity> = runGuarded {
        requirePermission(actor.role, Permission.QR_SCAN_AND_EARN)
        ValidationGuards.requireSameOrg(customer.orgId, orgId, "Customer")
        val config = ensureConfig(orgId)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val prevActive = db.loyaltyCardDao().getActiveForCustomer(orgId, customer.id)
            if (prevActive != null) {
                db.loyaltyCardDao().updateStatus(prevActive.id, "REPLACED", now, reason.ifBlank { "Reissued new card" })
            }
            val nextVersion = db.loyaltyCardDao().getMaxVersionForCustomer(orgId, customer.id) + 1
            val cardSeqRegex = Regex("""^MEM-(\d+)-V\d+$""")
            val maxSeq = db.loyaltyCardDao().getCardNumbersByOrg(orgId)
                .mapNotNull { cardSeqRegex.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
                .maxOrNull() ?: 0
            val orgSeq = maxSeq + 1
            val tokenId = LoyaltyQrEngine.generateTokenId()
            val payload = LoyaltyQrEngine.signPayload(orgId, tokenId, config.hmacSecretB64)
            val cardNo = "MEM-${orgSeq.toString().padStart(5, '0')}-V$nextVersion"
            val card = LoyaltyCardEntity(
                id = "lcard_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = orgId,
                customerId = customer.id,
                customerName = customer.name,
                tokenId = tokenId,
                cardNumber = cardNo,
                version = nextVersion,
                status = "ACTIVE",
                qrPayload = payload,
                issuedAtMs = now
            )
            db.loyaltyCardDao().insert(card)
            appendAudit(
                orgId, branchId, actor,
                if (prevActive == null) "LOYALTY_CARD_ISSUED" else "LOYALTY_CARD_REISSUED",
                "LOYALTY_CARD", card.id,
                "${card.cardNumber} issued for ${customer.name}", now
            )
            card
        }
    }

    suspend fun revokeCard(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        cardId: String,
        reason: String
    ): Result<Unit> = runGuarded {
        requirePermission(actor.role, Permission.LOYALTY_ADJUST)
        require(reason.trim().length >= 3) { "Enter a reason to revoke this card." }
        val existing = db.loyaltyCardDao().getById(cardId) ?: error("Loyalty card not found.")
        ValidationGuards.requireSameOrg(existing.orgId, orgId, "Loyalty card")
        val now = System.currentTimeMillis()
        db.loyaltyCardDao().updateStatus(cardId, "REVOKED", now, reason.trim())
        appendAudit(orgId, branchId, actor, "LOYALTY_CARD_REVOKED", "LOYALTY_CARD", cardId, "Revoked: ${reason.trim()}", now)
    }

    suspend fun verifyQrOffline(orgId: String, rawPayload: String): QrVerificationResult {
        val config = ensureConfig(orgId)
        val tokenId = LoyaltyQrEngine.extractTokenId(rawPayload)
            ?: return QrVerificationResult.Invalid("Invalid loyalty QR format.")
        if (!LoyaltyQrEngine.verifyPayload(orgId, rawPayload, config.hmacSecretB64)) {
            return QrVerificationResult.Invalid("Signature verification failed. Card may be tampered or from another store.")
        }
        val card = db.loyaltyCardDao().getByTokenId(tokenId)
            ?: return QrVerificationResult.Invalid("Card token not found on this device.")
        if (card.orgId != orgId) {
            return QrVerificationResult.Invalid("Card belongs to a different store.")
        }
        if (card.status == "REVOKED") {
            return QrVerificationResult.Invalid("Card ${card.cardNumber} was revoked (${card.revokeReason}).")
        }
        if (card.status == "REPLACED") {
            return QrVerificationResult.Invalid("Card ${card.cardNumber} was replaced by a newer card.")
        }
        val customer = db.customerDao().getById(card.customerId)
            ?: return QrVerificationResult.Invalid("Linked customer account not found.")
        if (customer.orgId != orgId) {
            return QrVerificationResult.Invalid("Linked customer belongs to a different store.")
        }
        val balance = db.loyaltyLedgerDao().getCustomerBalance(orgId, customer.id)
        val lifetime = db.loyaltyLedgerDao().getCustomerLifetimeEarned(orgId, customer.id)
        val tierInfo = LoyaltyTierCalculator.evaluate(lifetime, config)
        return QrVerificationResult.Valid(card, customer, balance, tierInfo)
    }

    /**
     * Awards loyalty points idempotently for a completed sale.
     * Duplicate scan/retry calls with the same idempotencyKey safely return 0 without double-crediting.
     */
    suspend fun earnPointsForSale(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        customerName: String,
        billAmount: Double,
        invoiceRef: String,
        cardTokenId: String = "",
        idempotencyKey: String = "earn_$invoiceRef",
        nowMs: Long = System.currentTimeMillis()
    ): Result<Int> = runGuarded {
        requirePermission(actor.role, Permission.QR_SCAN_AND_EARN)
        ValidationGuards.requireFiniteNonNegative(billAmount, "Bill amount")
        val config = ensureConfig(orgId)
        if (!config.enabled) return@runGuarded 0
        db.withTransaction {
            if (db.loyaltyLedgerDao().existsByIdempotencyKey(idempotencyKey)) {
                return@withTransaction 0
            }
            val lifetime = db.loyaltyLedgerDao().getCustomerLifetimeEarned(orgId, customerId)
            val tier = LoyaltyTierCalculator.evaluate(lifetime, config)
            val earned = LoyaltyTierCalculator.calculateEarnedPoints(billAmount, config, tier.multiplier)
            if (earned <= 0) return@withTransaction 0
            val newBal = db.loyaltyLedgerDao().getCustomerBalance(orgId, customerId) + earned
            val expiresAt = if (config.pointExpiryDays > 0) nowMs + config.pointExpiryDays.toLong() * 86_400_000L else 0L
            db.loyaltyLedgerDao().append(
                LoyaltyLedgerEntity(
                    id = "ll_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = idempotencyKey,
                    orgId = orgId,
                    branchId = branchId,
                    customerId = customerId,
                    customerName = customerName,
                    cardTokenId = cardTokenId,
                    entryType = "EARN",
                    refId = invoiceRef,
                    pointsDelta = earned,
                    balanceAfter = newBal,
                    billAmount = billAmount,
                    note = "${tier.tier.label} (${tier.multiplier}x) on $invoiceRef",
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    expiresAtMs = expiresAt,
                    createdAtMs = nowMs
                )
            )
            appendAudit(orgId, branchId, actor, "LOYALTY_EARNED", "LOYALTY", customerId, "+$earned pts for $customerName ($invoiceRef)", nowMs)
            earned
        }
    }

    suspend fun redeemPoints(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        customerName: String,
        pointsToRedeem: Int,
        billAmount: Double,
        invoiceRef: String,
        idempotencyKey: String = "redeem_$invoiceRef",
        nowMs: Long = System.currentTimeMillis()
    ): Result<Double> = runGuarded {
        requirePermission(actor.role, Permission.LOYALTY_REDEEM)
        ValidationGuards.requireFinitePositive(billAmount, "Bill amount")
        val config = ensureConfig(orgId)
        require(config.enabled) { "Loyalty program is currently disabled." }
        require(pointsToRedeem > 0) { "Enter points to redeem." }
        db.withTransaction {
            if (db.loyaltyLedgerDao().existsByIdempotencyKey(idempotencyKey)) {
                return@withTransaction 0.0
            }
            expireOverdueInternal(orgId, branchId, actor, customerId, customerName, nowMs)
            val bal = db.loyaltyLedgerDao().getCustomerBalance(orgId, customerId)
            val maxAllowed = LoyaltyTierCalculator.maxRedeemablePoints(bal, billAmount, config)
            require(pointsToRedeem >= config.minRedeemPoints) {
                "Minimum ${config.minRedeemPoints} points required to redeem."
            }
            require(pointsToRedeem <= maxAllowed) {
                "Maximum redeemable on this bill is $maxAllowed pts (balance $bal pts, max ${config.maxRedeemPercentOfBill}% of bill)."
            }
            val discountValue = round2(pointsToRedeem * config.redeemValuePerPoint)
            val newBal = bal - pointsToRedeem
            db.loyaltyLedgerDao().append(
                LoyaltyLedgerEntity(
                    id = "ll_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = idempotencyKey,
                    orgId = orgId,
                    branchId = branchId,
                    customerId = customerId,
                    customerName = customerName,
                    entryType = "REDEEM",
                    refId = invoiceRef,
                    pointsDelta = -pointsToRedeem,
                    balanceAfter = newBal,
                    billAmount = billAmount,
                    note = "Redeemed $pointsToRedeem pts on $invoiceRef",
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    createdAtMs = nowMs
                )
            )
            appendAudit(orgId, branchId, actor, "LOYALTY_REDEEMED", "LOYALTY", customerId, "-$pointsToRedeem pts (disc $discountValue) for $customerName ($invoiceRef)", nowMs)
            discountValue
        }
    }

    suspend fun reversePointsForReturn(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        customerName: String,
        invoiceRef: String,
        returnedBillAmount: Double,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Int> = runGuarded {
        ValidationGuards.requireFiniteNonNegative(returnedBillAmount, "Returned bill amount")
        val config = ensureConfig(orgId)
        val lifetime = db.loyaltyLedgerDao().getCustomerLifetimeEarned(orgId, customerId)
        val tier = LoyaltyTierCalculator.evaluate(lifetime, config)
        val clawback = LoyaltyTierCalculator.calculateEarnedPoints(returnedBillAmount, config, tier.multiplier)
        if (clawback <= 0) return@runGuarded 0
        db.withTransaction {
            val bal = db.loyaltyLedgerDao().getCustomerBalance(orgId, customerId)
            val actualClawback = minOf(clawback, bal.coerceAtLeast(0))
            if (actualClawback <= 0) return@withTransaction 0
            val newBal = bal - actualClawback
            db.loyaltyLedgerDao().append(
                LoyaltyLedgerEntity(
                    id = "ll_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = "lrev_${invoiceRef}_${nowMs}_${UUID.randomUUID().toString().take(8)}",
                    orgId = orgId,
                    branchId = branchId,
                    customerId = customerId,
                    customerName = customerName,
                    entryType = "RETURN_REVERSAL",
                    refId = invoiceRef,
                    pointsDelta = -actualClawback,
                    balanceAfter = newBal,
                    billAmount = returnedBillAmount,
                    note = "Reversed on return of $invoiceRef",
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    createdAtMs = nowMs
                )
            )
            actualClawback
        }
    }

    suspend fun adjustPoints(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customer: CustomerEntity,
        delta: Int,
        reason: String
    ): Result<Int> = runGuarded {
        requirePermission(actor.role, Permission.LOYALTY_ADJUST)
        ValidationGuards.requireSameOrg(customer.orgId, orgId, "Customer")
        require(delta != 0) { "Adjustment cannot be zero." }
        require(reason.trim().length >= 3) { "Enter an audit reason for manual point adjustments." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val bal = db.loyaltyLedgerDao().getCustomerBalance(orgId, customer.id)
            val newBal = (bal + delta).coerceAtLeast(0)
            val appliedDelta = newBal - bal
            db.loyaltyLedgerDao().append(
                LoyaltyLedgerEntity(
                    id = "ll_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    idempotencyKey = "ladj_${customer.id}_${now}_${UUID.randomUUID().toString().take(8)}",
                    orgId = orgId,
                    branchId = branchId,
                    customerId = customer.id,
                    customerName = customer.name,
                    entryType = "ADJUST",
                    refId = "MANUAL",
                    pointsDelta = appliedDelta,
                    balanceAfter = newBal,
                    note = reason.trim(),
                    employeeId = actor.id,
                    employeeName = actor.displayName,
                    createdAtMs = now
                )
            )
            appendAudit(orgId, branchId, actor, "LOYALTY_ADJUSTED", "LOYALTY", customer.id, "Adjusted $appliedDelta pts for ${customer.name}: ${reason.trim()}", now)
            newBal
        }
    }

    suspend fun saveReward(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        existingId: String? = null,
        title: String,
        description: String,
        pointsCost: Int,
        rewardType: String,
        rewardValue: Double
    ): Result<LoyaltyRewardEntity> = runGuarded {
        requirePermission(actor.role, Permission.LOYALTY_ADJUST)
        require(title.trim().length >= 2) { "Reward title required." }
        require(pointsCost > 0) { "Points cost must be greater than zero." }
        ValidationGuards.requireFiniteNonNegative(rewardValue, "Reward value")
        val now = System.currentTimeMillis()
        val reward = LoyaltyRewardEntity(
            id = existingId ?: "rew_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            orgId = orgId,
            title = title.trim(),
            description = description.trim(),
            pointsCost = pointsCost,
            rewardType = rewardType.uppercase(),
            rewardValue = rewardValue.coerceAtLeast(0.0),
            active = true,
            createdAtMs = now
        )
        db.loyaltyRewardDao().upsert(reward)
        appendAudit(orgId, branchId, actor, "LOYALTY_REWARD_SAVED", "LOYALTY", reward.id, "Saved reward '${reward.title}' (${reward.pointsCost} pts)", now)
        reward
    }

    suspend fun toggleReward(id: String, active: Boolean) {
        db.loyaltyRewardDao().setActive(id, active)
    }

    suspend fun expireOverduePoints(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        customerName: String,
        nowMs: Long = System.currentTimeMillis()
    ): Int = db.withTransaction {
        expireOverdueInternal(orgId, branchId, actor, customerId, customerName, nowMs)
    }

    private suspend fun expireOverdueInternal(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        customerId: String,
        customerName: String,
        nowMs: Long
    ): Int {
        val entries = db.loyaltyLedgerDao().getByCustomerAsc(orgId, customerId)
        val totalOut = entries.filter { it.pointsDelta < 0 }.sumOf { -it.pointsDelta }
        var consumed = totalOut
        var expiredToPost = 0
        for (e in entries) {
            if (e.pointsDelta <= 0) continue
            val covered = minOf(e.pointsDelta, consumed)
            consumed -= covered
            val unspent = e.pointsDelta - covered
            if (unspent > 0 && e.expiresAtMs > 0L && nowMs > e.expiresAtMs) {
                expiredToPost += unspent
            }
        }
        if (expiredToPost <= 0) return 0
        val currentBal = entries.sumOf { it.pointsDelta }
        val expireAmt = minOf(expiredToPost, currentBal.coerceAtLeast(0))
        if (expireAmt <= 0) return 0
        db.loyaltyLedgerDao().append(
            LoyaltyLedgerEntity(
                id = "ll_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                idempotencyKey = "lexp_${customerId}_${nowMs / 86_400_000L}",
                orgId = orgId,
                branchId = branchId,
                customerId = customerId,
                customerName = customerName,
                entryType = "EXPIRE",
                refId = "EXPIRY",
                pointsDelta = -expireAmt,
                balanceAfter = currentBal - expireAmt,
                note = "Expired unused points",
                employeeId = actor.id,
                employeeName = actor.displayName,
                createdAtMs = nowMs
            )
        )
        return expireAmt
    }

    private suspend fun appendAudit(
        orgId: String,
        branchId: String,
        actor: EmployeeEntityProxy,
        action: String,
        entityType: String,
        entityId: String,
        details: String,
        now: Long
    ) {
        db.auditLogDao().append(
            AuditLogEntity(
                id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                idempotencyKey = ValidationGuards.uniqueAuditKey(action, entityId, now),
                orgId = orgId,
                branchId = branchId,
                employeeId = actor.id,
                employeeName = actor.displayName,
                action = action,
                entityType = entityType,
                entityId = entityId,
                details = details,
                syncState = "LOCAL",
                createdAtMs = now
            )
        )
    }

    private fun requirePermission(roleRaw: String, perm: Permission) {
        val role = EmployeeRole.fromRaw(roleRaw)
        check(RbacPolicy.hasPermission(role, perm)) {
            "Role ${role.label} does not have permission for this action."
        }
    }

    private suspend fun <T> runGuarded(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
