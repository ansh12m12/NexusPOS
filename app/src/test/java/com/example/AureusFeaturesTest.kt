package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.config.FeatureFlags
import com.example.core.config.SavedFilterPreset
import com.example.core.data.ActivityRepository
import com.example.core.data.CartLine
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.PricingRuleEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RecordActivityEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.domain.DomainEvent
import com.example.core.domain.DomainEventBus
import com.example.core.domain.ModuleRegistry
import com.example.core.domain.NexusModuleId
import com.example.core.domain.PricingRuleApplyOn
import com.example.core.domain.PricingRuleBucketIndex
import com.example.core.domain.PricingRuleEngine
import com.example.core.domain.ProductTagHelper
import com.example.core.domain.StoreContext
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AureusFeaturesTest {

    private fun testActor(role: String = "OWNER") = EmployeeEntity(
        id = "emp_1",
        orgId = "org_1",
        branchId = "br_1",
        displayName = "Owner",
        role = role,
        pinSalt = "s",
        pinHash = "h",
        active = true,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    private fun testOrg(pharmacyMode: Boolean = false) = OrganisationEntity(
        id = "org_1",
        ownerUid = "uid_1",
        businessName = "Test Store",
        businessType = "GENERAL",
        currencyCode = "INR",
        taxScheme = "GST",
        pharmacyMode = pharmacyMode,
        createdAtMs = 1L,
        updatedAtMs = 1L
    )

    @Test
    fun storeContextAndModuleRegistryRespectFlagsAndRbac() {
        val branch = BranchEntity(
            id = "br_main",
            orgId = "org_1",
            branchCode = "BR01",
            name = "Main",
            createdAtMs = 1L,
            updatedAtMs = 1L
        )
        val cashierCtx = StoreContext.from("org_1", branch, testActor("CASHIER"))
        assertEquals("BR01", cashierCtx.branchCode)
        assertEquals(EmployeeRole.CASHIER, cashierCtx.role)
        assertFalse(cashierCtx.hasPermission(Permission.VIEW_COST_AND_PROFIT))
        assertEquals("Owner", cashierCtx.toActorProxy().displayName)

        val enabledCashier = ModuleRegistry.enabledModules(
            flags = FeatureFlags(
                suppliersPo = false,
                creditLedger = true,
                loyalty = false,
                financeReports = true,
                restaurantMode = false
            ),
            org = testOrg(pharmacyMode = false),
            role = EmployeeRole.CASHIER
        ).map { it.id }

        assertTrue(NexusModuleId.POS in enabledCashier)
        assertTrue(NexusModuleId.STOCK in enabledCashier)
        assertTrue(NexusModuleId.KHATA in enabledCashier)
        assertFalse(NexusModuleId.SUPPLIERS in enabledCashier)
        assertFalse(NexusModuleId.REPORTS in enabledCashier) // RBAC blocked for cashier
        assertFalse(NexusModuleId.PHARMACY in enabledCashier)

        val enabledOwner = ModuleRegistry.enabledModules(
            flags = FeatureFlags(financeReports = true, suppliersPo = true),
            org = testOrg(pharmacyMode = true),
            role = EmployeeRole.OWNER
        ).map { it.id }
        assertTrue(NexusModuleId.REPORTS in enabledOwner)
        assertTrue(NexusModuleId.PHARMACY in enabledOwner)
    }

    @Test
    fun productTagHelperAndSavedFilterPresetsRoundTrip() {
        val csv = ProductTagHelper.encode(listOf("Fast Mover", "fast mover", "  Organic  ", "Cold Chain"))
        assertEquals("Fast Mover,Organic,Cold Chain", csv)
        assertTrue(ProductTagHelper.matchesTag(csv, "organic"))
        assertFalse(ProductTagHelper.matchesTag(csv, "fragile"))

        val toggledOff = ProductTagHelper.toggleTag(csv, "ORGANIC")
        assertFalse(ProductTagHelper.matchesTag(toggledOff, "Organic"))
        val toggledOn = ProductTagHelper.toggleTag(toggledOff, "Clearance")
        assertTrue(ProductTagHelper.matchesTag(toggledOn, "Clearance"))

        val unique = ProductTagHelper.collectAllUnique(listOf("Seasonal,Fast Mover", "organic,SEASONAL"))
        assertEquals(listOf("Fast Mover", "organic", "Seasonal"), unique)

        val presets = listOf(
            SavedFilterPreset(
                id = "p1",
                scope = SavedFilterPreset.SCOPE_STOCK,
                name = "Fast Low",
                filterKey = "LOW",
                query = "",
                tagFilter = "Fast Mover"
            ),
            SavedFilterPreset(
                id = "p2",
                scope = SavedFilterPreset.SCOPE_POS_DOCS,
                name = "Open Drafts",
                filterKey = "DRAFT"
            )
        )
        val decoded = SavedFilterPreset.decodeList(SavedFilterPreset.encodeList(presets))
        assertEquals(2, decoded.size)
        assertEquals("Fast Mover", decoded[0].tagFilter)
        assertEquals("DRAFT", decoded[1].filterKey)
    }

    @Test
    fun pricingRuleEngineMatchesTagScopeAndSpecificityRanking() {
        assertTrue(PricingRuleApplyOn.BRAND.specificityRank > PricingRuleApplyOn.TAG.specificityRank)
        assertTrue(PricingRuleApplyOn.TAG.specificityRank > PricingRuleApplyOn.TRANSACTION.specificityRank)

        val product = ProductEntity(
            id = "prod_1",
            orgId = "org_1",
            name = "Almond Milk",
            sku = "AM-1",
            barcode = "",
            imageUri = "",
            categoryName = "Dairy",
            brandName = "PureFarm",
            supplierId = "",
            description = "",
            purchasePrice = 100.0,
            sellingPrice = 200.0,
            wholesalePrice = 180.0,
            mrp = 220.0,
            taxRatePercent = 0.0,
            hsnCode = "",
            unit = "PCS",
            minStock = 2.0,
            maxStock = 50.0,
            stockQty = 10.0,
            tags = "Organic,Cold Chain",
            createdAtMs = 1L,
            updatedAtMs = 1L
        )
        val ruleTag = PricingRuleEntity(
            id = "r_tag",
            orgId = "org_1",
            title = "Organic 10% Off",
            applyOn = PricingRuleApplyOn.TAG.name,
            targetRefId = "Organic",
            targetRefLabel = "Organic",
            ruleType = "PERCENT_OFF",
            discountValue = 10.0,
            priority = 5,
            active = true,
            createdAtMs = 1L,
            updatedAtMs = 1L
        )
        val line = CartLine(
            productId = product.id,
            productName = product.name,
            sku = product.sku,
            unit = product.unit,
            qty = 2.0,
            unitCost = product.purchasePrice,
            unitPrice = product.sellingPrice,
            taxRatePercent = 0.0
        )
        val result = PricingRuleEngine.evaluate(
            lines = listOf(line),
            ruleIndex = PricingRuleBucketIndex(listOf(ruleTag)),
            productsById = mapOf(product.id to product),
            nowMs = 10_000L
        )
        assertTrue(result.hasPromos)
        assertEquals(40.0, result.totalSavings, 0.001)
        assertEquals("Organic 10% Off", result.summaryLabel)
    }

    @Test
    fun activityRepositoryPersistsTimelineAndEmitsDomainEvents() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val bus = DomainEventBus()
            val received = mutableListOf<DomainEvent>()
            val collector = launch {
                bus.events.collect { received.add(it) }
            }
            val repo = ActivityRepository(db, bus)
            val storeCtx = StoreContext(
                orgId = "org_1",
                branchId = "br_1",
                branchCode = "BR01",
                actor = testActor("OWNER")
            )

            repo.addActivity(
                ctx = storeCtx,
                entityType = RecordActivityEntity.ENTITY_CUSTOMER,
                entityId = "cust_1",
                activityType = RecordActivityEntity.TYPE_NOTE,
                summary = "Prefers morning delivery"
            ).getOrThrow()

            val followUp = repo.addActivity(
                ctx = storeCtx,
                entityType = RecordActivityEntity.ENTITY_CUSTOMER,
                entityId = "cust_1",
                activityType = RecordActivityEntity.TYPE_FOLLOW_UP,
                summary = "Collect overdue balance",
                dueAtMs = 5_000L
            ).getOrThrow()

            assertEquals(2, repo.observeForRecord("org_1", RecordActivityEntity.ENTITY_CUSTOMER, "cust_1").first().size)
            assertEquals(1, repo.observeOpenFollowUpCount("org_1").first())

            repo.setFollowUpDone("org_1", followUp.id, true).getOrThrow()
            assertEquals(0, repo.observeOpenFollowUpCount("org_1").first())

            repo.deleteActivity(followUp.id).getOrThrow()
            assertEquals(1, repo.observeForRecord("org_1", RecordActivityEntity.ENTITY_CUSTOMER, "cust_1").first().size)

            assertTrue(received.any { it is DomainEvent.ActivityAdded })
            assertTrue(received.any { it is DomainEvent.FollowUpCompleted })
            collector.cancel()
        } finally {
            db.close()
        }
    }
}
