package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.cloud.CloudSyncBackend
import com.example.core.data.BusinessSetupInput
import com.example.core.data.RetailCoreRepository
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.datastore.AppPreferences
import com.example.core.security.EmployeeRole
import com.example.core.security.PinHasher
import kotlinx.coroutines.flow.first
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

private class OfflineFailingBackend : CloudSyncBackend {
    override val providerName: String = "FakeOffline"
    override suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String) =
        Result.failure<Unit>(RuntimeException("Offline"))
    override suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String) =
        Result.failure<Unit>(RuntimeException("Offline"))
    override suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String) =
        Result.failure<Unit>(RuntimeException("Offline"))
    override suspend fun upsertBranch(branch: BranchEntity, ownerUid: String) =
        Result.failure<Unit>(RuntimeException("Offline"))
    override suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String) =
        Result.failure<Unit>(RuntimeException("Offline"))
    override suspend fun fetchUserOrgId(userId: String) =
        Result.failure<String?>(RuntimeException("Offline"))
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1DatabaseAndPinTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var repo: RetailCoreRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RetailCoreRepository(db, OfflineFailingBackend(), AppPreferences(context))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun pinHasherUsesUniqueSaltsAndVerifiesCorrectly() {
        val salt1 = PinHasher.generateSaltBase64()
        val salt2 = PinHasher.generateSaltBase64()
        val hash1 = PinHasher.hashPin("4821", salt1)
        val hash2 = PinHasher.hashPin("4821", salt2)

        assertTrue(hash1 != hash2)
        assertTrue(PinHasher.verifyPin("4821", salt1, hash1))
        assertFalse(PinHasher.verifyPin("9999", salt1, hash1))
        assertFalse(PinHasher.verifyPin("12", salt1, hash1))
    }

    @Test
    fun offlineBusinessSetupPersistsAtomicallyAndEnforcesStaffRbac() = runTest {
        val setupResult = repo.completeBusinessSetup(
            BusinessSetupInput(
                ownerUid = "uid_owner_test",
                businessName = "Kirana Express",
                businessType = "GROCERY",
                branchName = "Main Branch",
                branchCode = "BR01",
                currencyCode = "INR",
                taxScheme = "GST",
                gstin = "24ABCDE1234F1Z5",
                phone = "9876543210",
                address = "Station Road",
                ownerName = "Ramesh Patel",
                ownerPin = "1234",
                defaultLanguage = "en"
            )
        )
        assertTrue(setupResult.isSuccess)
        val setup = setupResult.getOrThrow()
        assertFalse(setup.cloudSynced)

        val pending = repo.observePendingSyncCount(setup.org.id).first()
        assertTrue("Expected queued outbox items while offline", pending >= 1)

        val logs = repo.observeAuditLogs(setup.org.id).first()
        assertEquals(1, logs.size)
        assertEquals("BUSINESS_SETUP", logs.first().action)

        // Owner can add Cashier
        val cashierResult = repo.addEmployee(
            orgId = setup.org.id,
            branchId = setup.branch.id,
            actor = setup.ownerEmployee,
            displayName = "Amit",
            role = EmployeeRole.CASHIER,
            phone = "9999900000",
            pin = "5678"
        )
        assertTrue(cashierResult.isSuccess)
        val cashier = cashierResult.getOrThrow()

        // Cashier cannot add another employee (RBAC blocked)
        val denied = repo.addEmployee(
            orgId = setup.org.id,
            branchId = setup.branch.id,
            actor = cashier,
            displayName = "Rogue",
            role = EmployeeRole.OWNER,
            phone = "",
            pin = "0000"
        )
        assertTrue(denied.isFailure)

        // Owner cannot be deactivated
        val disableOwner = repo.toggleEmployeeActive(
            setup.org.id, setup.branch.id, setup.ownerEmployee, setup.ownerEmployee, false
        )
        assertTrue(disableOwner.isFailure)
    }

    @Test
    fun localOnlyModePersistsLocallyWithoutCloudCallsOrSyncQueue() = runTest {
        val setup = repo.completeBusinessSetup(
            BusinessSetupInput(
                ownerUid = com.example.core.data.LOCAL_ONLY_OWNER_UID,
                businessName = "Offline General Store",
                businessType = "GROCERY",
                branchName = "Main Counter",
                branchCode = "LOC1",
                currencyCode = "INR",
                taxScheme = "GST",
                gstin = "",
                phone = "9876543210",
                address = "Market Street",
                ownerName = "Local Owner",
                ownerPin = "4321",
                defaultLanguage = "en"
            )
        ).getOrThrow()

        assertFalse(setup.cloudSynced)
        assertEquals("LOCAL", setup.org.syncState)
        assertEquals("LOCAL", setup.branch.syncState)
        assertEquals(0, repo.observePendingSyncCount(setup.org.id).first())
        assertEquals(0, repo.retryPendingSync(setup.org.id, setup.ownerEmployee, setup.branch.id).getOrThrow())

        val logs = repo.observeAuditLogs(setup.org.id).first()
        assertEquals(1, logs.size)
        assertEquals("LOCAL", logs.first().syncState)
    }
}
