package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.OperationsRepository
import com.example.core.database.BranchEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SyncConflictEntity
import com.example.core.database.SyncQueueEntity
import com.example.core.datastore.AppPreferences
import com.example.core.security.EncryptedBackupEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase7OperationsTest {

    private lateinit var db: RetailCoreDatabase
    private lateinit var opsRepo: OperationsRepository
    private lateinit var custRepo: CustomerRepository

    private val orgId = "org_ops"
    private val mainBranchId = "br_main"
    private val owner = EmployeeEntityProxy("emp_owner", "Owner", "OWNER")
    private val manager = EmployeeEntityProxy("emp_mgr", "Manager", "MANAGER")
    private val cashier = EmployeeEntityProxy("emp_cash", "Cashier", "CASHIER")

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
                businessName = "NexusPOS Pharmacy",
                businessType = "PHARMACY",
                currencyCode = "INR",
                taxScheme = "GST",
                pharmacyMode = true,
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )
        db.branchDao().upsert(
            BranchEntity(
                id = mainBranchId,
                orgId = orgId,
                branchCode = "BR01",
                name = "Main Branch",
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )
        opsRepo = OperationsRepository(db, AppPreferences(ctx))
        custRepo = CustomerRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun multiBranchCreationRbacAndStockTransferBalanceMovements() = runTest {
        // Cashier blocked from creating branches
        assertTrue(opsRepo.createBranch(orgId, cashier, "BR02", "East Wing").isFailure)

        // Owner creates second branch
        val br2 = opsRepo.createBranch(orgId, owner, "BR02", "East Wing").getOrThrow()
        // Duplicate code rejected
        assertTrue(opsRepo.createBranch(orgId, owner, "br02", "Duplicate").isFailure)

        // Seed product with 25 units
        val prod = ProductEntity(
            id = "p_med_1",
            orgId = orgId,
            name = "Amoxicillin 500mg",
            sku = "AMX-500",
            purchasePrice = 40.0,
            sellingPrice = 65.0,
            stockQty = 25.0,
            batchNumber = "B2026A",
            expiryDateMs = System.currentTimeMillis() + 180L * 86_400_000L,
            createdAtMs = 1L,
            updatedAtMs = 1L
        )
        db.productDao().insert(prod)

        // Insufficient stock blocked
        assertTrue(opsRepo.transferStockBetweenBranches(orgId, manager, mainBranchId, br2.id, prod.id, 30.0).isFailure)
        // Same-branch transfer blocked
        assertTrue(opsRepo.transferStockBetweenBranches(orgId, manager, mainBranchId, mainBranchId, prod.id, 5.0).isFailure)

        // Valid transfer of 10 units produces balanced TRANSFER_OUT (-10) and TRANSFER_IN (+10)
        val trf = opsRepo.transferStockBetweenBranches(orgId, manager, mainBranchId, br2.id, prod.id, 10.0, "Restock").getOrThrow()
        assertEquals("TR-BR01-00001", trf.transferNo)
        val sumMovements = db.stockMovementDao().sumMovementsForProduct(prod.id)
        assertEquals(0.0, sumMovements, 0.001)
    }

    @Test
    fun encryptedBackupRoundTripVerifiesPassphraseAndDetectsTampering() = runTest {
        // Seed customer and product
        val cust = custRepo.saveCustomer(orgId, mainBranchId, owner, CustomerInput(name = "Meera Patel", phone = "9998887776")).getOrThrow()
        db.productDao().insert(
            ProductEntity(
                id = "p_bkp_1",
                orgId = orgId,
                name = "Organic Honey 500g",
                sku = "HNY-500",
                purchasePrice = 180.0,
                sellingPrice = 260.0,
                stockQty = 12.0,
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )

        // Cashier blocked from exporting backup
        assertTrue(opsRepo.createEncryptedBackup(orgId, mainBranchId, cashier, "strongPass99").isFailure)

        // Export encrypted archive
        val export = opsRepo.createEncryptedBackup(orgId, mainBranchId, owner, "strongPass99", "test.nposbak").getOrThrow()
        assertTrue(String(export.archiveBytes, Charsets.UTF_8).startsWith(EncryptedBackupEngine.MAGIC_HEADER))
        assertTrue(export.record.recordCount >= 3) // branch + customer + product

        // Wipe products & customers from SQLite
        db.openHelper.writableDatabase.execSQL("DELETE FROM products WHERE org_id = ?", arrayOf(orgId))
        db.openHelper.writableDatabase.execSQL("DELETE FROM customers WHERE org_id = ?", arrayOf(orgId))
        assertTrue(db.productDao().getAllActive(orgId).isEmpty())

        // Wrong passphrase MUST fail
        assertTrue(opsRepo.restoreEncryptedBackup(orgId, mainBranchId, owner, export.archiveBytes, "wrongPass11").isFailure)

        // Tampered payload MUST fail
        val tampered = export.archiveBytes.copyOf()
        val lastIdx = tampered.size - 10
        tampered[lastIdx] = if (tampered[lastIdx] == 'A'.code.toByte()) 'B'.code.toByte() else 'A'.code.toByte()
        assertTrue(opsRepo.restoreEncryptedBackup(orgId, mainBranchId, owner, tampered, "strongPass99").isFailure)

        // Valid passphrase restores exact records
        val restored = opsRepo.restoreEncryptedBackup(orgId, mainBranchId, owner, export.archiveBytes, "strongPass99", "test.nposbak").getOrThrow()
        assertEquals("RESTORE_VERIFIED", restored.backupType)
        assertEquals(export.record.sha256Hex, restored.sha256Hex)

        val restoredProd = db.productDao().getById("p_bkp_1")
        assertEquals("Organic Honey 500g", restoredProd?.name)
        val restoredCust = db.customerDao().getById(cust.id)
        assertEquals("Meera Patel", restoredCust?.name)
    }

    @Test
    fun syncBackoffScheduleAndConflictResolutionWork() = runTest {
        assertEquals(30_000L, OperationsRepository.computeBackoffMs(1))
        assertEquals(120_000L, OperationsRepository.computeBackoffMs(2))
        assertEquals(600_000L, OperationsRepository.computeBackoffMs(3))
        assertEquals(3_600_000L, OperationsRepository.computeBackoffMs(4))

        val sq = SyncQueueEntity(
            id = "sq_1",
            idempotencyKey = "idem_1",
            orgId = orgId,
            entityType = "PRODUCT",
            entityId = "p_1",
            operation = "UPDATE",
            payloadJson = "{}",
            createdAtMs = 1L
        )
        db.syncQueueDao().enqueue(sq)
        val nextAt = opsRepo.scheduleRetryWithBackoff("sq_1", "Timeout", nowMs = 1_000L)
        assertEquals(31_000L, nextAt)

        val conflict = SyncConflictEntity(
            id = "cf_1",
            orgId = orgId,
            entityType = "PRODUCT",
            entityId = "p_1",
            localVersion = 3L,
            serverVersion = 4L,
            localJson = "{\"price\":100}",
            serverJson = "{\"price\":110}",
            createdAtMs = 1L
        )
        db.syncConflictDao().insert(conflict)
        assertTrue(opsRepo.resolveConflict(orgId, mainBranchId, cashier, "cf_1", true).isFailure)
        assertTrue(opsRepo.resolveConflict(orgId, mainBranchId, owner, "cf_1", true).isSuccess)
        assertEquals("KEPT_LOCAL", db.syncConflictDao().getById("cf_1")?.status)
    }

    @Test
    fun pharmacyModeBlocksMissingDoctorAndExpiredBatches() = runTest {
        val now = System.currentTimeMillis()
        val expiredProd = ProductEntity(
            id = "p_exp",
            orgId = orgId,
            name = "Azithromycin 250mg",
            sku = "AZM-250",
            batchNumber = "EXP01",
            expiryDateMs = now - 86_400_000L,
            stockQty = 5.0,
            createdAtMs = 1L,
            updatedAtMs = 1L
        )
        val freshProd = ProductEntity(
            id = "p_ok",
            orgId = orgId,
            name = "Cefixime 200mg",
            sku = "CFX-200",
            batchNumber = "OK2027",
            expiryDateMs = now + 365L * 86_400_000L,
            stockQty = 10.0,
            createdAtMs = 1L,
            updatedAtMs = 1L
        )

        // Schedule H without doctor MUST fail
        assertTrue(
            opsRepo.logPharmacyDispense(orgId, mainBranchId, cashier, freshProd, "H", "OK2027", freshProd.expiryDateMs, "", "", nowMs = now).isFailure
        )
        // Expired batch without override MUST fail
        assertTrue(
            opsRepo.logPharmacyDispense(orgId, mainBranchId, cashier, expiredProd, "H", "EXP01", expiredProd.expiryDateMs, "Dr. Nair", "RX-1", nowMs = now).isFailure
        )
        // Cashier cannot override expired batch
        assertTrue(
            opsRepo.logPharmacyDispense(orgId, mainBranchId, cashier, expiredProd, "H", "EXP01", expiredProd.expiryDateMs, "Dr. Nair", "RX-1", allowExpiredOverride = true, nowMs = now).isFailure
        )
        // Valid Schedule H dispense succeeds and records register entry
        val log = opsRepo.logPharmacyDispense(
            orgId, mainBranchId, cashier, freshProd, "H1", "OK2027", freshProd.expiryDateMs, "Dr. Nair", "RX-88", "Asha", nowMs = now
        ).getOrThrow()
        assertEquals("H1", log.scheduleClass)
        assertEquals(1, opsRepo.observePharmacyLogs(orgId).first().size)
    }
}
