package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.LoyaltyRepository
import com.example.core.data.LoyaltyTier
import com.example.core.data.LoyaltyTierCalculator
import com.example.core.data.QrVerificationResult
import com.example.core.database.BranchEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.security.LoyaltyQrEngine
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5LoyaltyTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var custRepo: CustomerRepository
    private lateinit var loyaltyRepo: LoyaltyRepository

    private val orgId = "org_loy"
    private val branchId = "br_loy"
    private val owner = EmployeeEntityProxy("emp_owner", "Owner", "OWNER")
    private val cashier = EmployeeEntityProxy("emp_cashier", "Cashier", "CASHIER")

    @Before
    fun setup() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.organisationDao().upsert(
            OrganisationEntity(
                id = orgId,
                ownerUid = "local_device_owner",
                businessName = "NexusPOS Store",
                businessType = "GROCERY",
                currencyCode = "INR",
                taxScheme = "GST",
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )
        db.branchDao().upsert(
            BranchEntity(id = branchId, orgId = orgId, branchCode = "BR01", name = "Main", createdAtMs = 1L, updatedAtMs = 1L)
        )
        custRepo = CustomerRepository(db)
        loyaltyRepo = LoyaltyRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun opaqueQrHmacSignVerifyTamperAndReissueRevoke() = runTest {
        val cust = custRepo.saveCustomer(
            orgId, branchId, owner,
            CustomerInput(name = "Priya Sharma", phone = "9876543210")
        ).getOrThrow()

        val card1 = loyaltyRepo.issueOrReissueCard(orgId, branchId, cashier, cust, "Welcome").getOrThrow()
        assertTrue(card1.qrPayload.startsWith(LoyaltyQrEngine.QR_PREFIX))
        // Zero PII inside QR payload
        assertFalse(card1.qrPayload.contains("Priya"))
        assertFalse(card1.qrPayload.contains("9876543210"))

        // Offline valid verification
        val valid1 = loyaltyRepo.verifyQrOffline(orgId, card1.qrPayload)
        assertTrue(valid1 is QrVerificationResult.Valid)

        // Tampered HMAC tag MUST fail
        val tampered = card1.qrPayload.dropLast(1) + if (card1.qrPayload.last() == 'a') 'b' else 'a'
        assertTrue(loyaltyRepo.verifyQrOffline(orgId, tampered) is QrVerificationResult.Invalid)

        // Reissue marks old card REPLACED and new card ACTIVE
        val card2 = loyaltyRepo.issueOrReissueCard(orgId, branchId, owner, cust, "Lost old card").getOrThrow()
        assertEquals(2, card2.version)
        val oldCheck = loyaltyRepo.verifyQrOffline(orgId, card1.qrPayload)
        assertTrue(oldCheck is QrVerificationResult.Invalid && oldCheck.reason.contains("replaced", true))
        assertTrue(loyaltyRepo.verifyQrOffline(orgId, card2.qrPayload) is QrVerificationResult.Valid)

        // Cashier cannot revoke; Owner can revoke
        assertTrue(loyaltyRepo.revokeCard(orgId, branchId, cashier, card2.id, "Fraud").isFailure)
        loyaltyRepo.revokeCard(orgId, branchId, owner, card2.id, "Fraud").getOrThrow()
        val revokedCheck = loyaltyRepo.verifyQrOffline(orgId, card2.qrPayload)
        assertTrue(revokedCheck is QrVerificationResult.Invalid && revokedCheck.reason.contains("revoked", true))
    }

    @Test
    fun duplicateScanPreventionTiersRedeemClawbackAndExpiryWorkOffline() = runTest {
        val cust = custRepo.saveCustomer(orgId, branchId, owner, CustomerInput(name = "Arjun Mehta")).getOrThrow()
        val cfg = loyaltyRepo.ensureConfig(orgId).copy(
            spendUnitAmount = 100.0,
            pointsPerUnit = 10,
            redeemValuePerPoint = 1.0,
            minRedeemPoints = 20,
            maxRedeemPercentOfBill = 50.0,
            pointExpiryDays = 30,
            silverMinPoints = 100,
            goldMinPoints = 300,
            platinumMinPoints = 600,
            silverMultiplier = 1.5
        )
        loyaltyRepo.saveConfig(orgId, branchId, owner, cfg).getOrThrow()

        val day1 = 1_700_000_000_000L
        // Earn 100 pts on 1000 bill (Bronze 1x)
        val first = loyaltyRepo.earnPointsForSale(
            orgId, branchId, cashier, cust.id, cust.name, 1000.0, "BR01-2026-000001",
            idempotencyKey = "earn_inv_1", nowMs = day1
        ).getOrThrow()
        assertEquals(100, first)

        // Duplicate scan/retry MUST return 0 and NOT double-credit
        val dup = loyaltyRepo.earnPointsForSale(
            orgId, branchId, cashier, cust.id, cust.name, 1000.0, "BR01-2026-000001",
            idempotencyKey = "earn_inv_1", nowMs = day1
        ).getOrThrow()
        assertEquals(0, dup)
        assertEquals(100, loyaltyRepo.getCustomerBalance(orgId, cust.id))

        // Customer is now Silver (1.5x multiplier!)
        val tier = LoyaltyTierCalculator.evaluate(loyaltyRepo.getCustomerLifetimeEarned(orgId, cust.id), cfg)
        assertEquals(LoyaltyTier.SILVER, tier.tier)

        val second = loyaltyRepo.earnPointsForSale(
            orgId, branchId, cashier, cust.id, cust.name, 200.0, "BR01-2026-000002",
            idempotencyKey = "earn_inv_2", nowMs = day1 + 1000L
        ).getOrThrow()
        assertEquals(30, second) // 20 * 1.5
        assertEquals(130, loyaltyRepo.getCustomerBalance(orgId, cust.id))

        // Reject redemption above maxRedeemPercentOfBill (50% of 100 = 50 pts)
        assertTrue(loyaltyRepo.redeemPoints(orgId, branchId, cashier, cust.id, cust.name, 80, 100.0, "BR01-2026-000003", nowMs = day1 + 2000L).isFailure)

        // Redeem 40 pts cleanly
        val disc = loyaltyRepo.redeemPoints(orgId, branchId, cashier, cust.id, cust.name, 40, 100.0, "BR01-2026-000003", nowMs = day1 + 2000L).getOrThrow()
        assertEquals(40.0, disc, 0.01)
        assertEquals(90, loyaltyRepo.getCustomerBalance(orgId, cust.id))

        // Cashier blocked from manual adjustment
        assertTrue(loyaltyRepo.adjustPoints(orgId, branchId, cashier, cust, 50, "Gift").isFailure)
        assertEquals(110, loyaltyRepo.adjustPoints(orgId, branchId, owner, cust, 20, "Goodwill").getOrThrow())

        // Expiry sweep after 31 days expires the remaining unspent 90 pts from day1
        val expired = loyaltyRepo.expireOverduePoints(orgId, branchId, owner, cust.id, cust.name, nowMs = day1 + 31L * 86_400_000L)
        assertEquals(90, expired)
        assertEquals(20, loyaltyRepo.getCustomerBalance(orgId, cust.id))
    }
}
