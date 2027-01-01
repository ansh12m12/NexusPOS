package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CartLine
import com.example.core.data.CustomerInput
import com.example.core.data.CustomerRepository
import com.example.core.data.EmployeeEntityProxy
import com.example.core.data.FinanceRepository
import com.example.core.data.InventoryRepository
import com.example.core.data.LoyaltyRepository
import com.example.core.data.OperationsRepository
import com.example.core.data.PaymentTenderInput
import com.example.core.data.PosRepository
import com.example.core.data.ProductInput
import com.example.core.data.QrVerificationResult
import com.example.core.data.ReportPeriod
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.datastore.AppPreferences
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8RegressionAndMigrationTest {

    @Test
    fun allExplicitMigrationsV1ThroughV7CreateAllExpectedTables() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v1_to_v7_test.db"
        ctx.deleteDatabase(dbName)

        // Create a real v1 database file
        val config = SupportSQLiteOpenHelper.Configuration.builder(ctx)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `organisations` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `branches` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqlite = helper.writableDatabase

        // Apply every explicit migration sequentially in order (v1 -> v18)
        assertEquals(17, RetailCoreDatabase.ALL_MIGRATIONS.size)
        for (migration in RetailCoreDatabase.ALL_MIGRATIONS) {
            migration.migrate(sqlite)
        }

        val heldBillCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`held_bills`)").use { c ->
            while (c.moveToNext()) heldBillCols.add(c.getString(1))
        }
        assertTrue(heldBillCols.contains("updated_at_ms"))

        val heldBillIndexes = mutableSetOf<String>()
        sqlite.query("PRAGMA index_list(`held_bills`)").use { c ->
            while (c.moveToNext()) heldBillIndexes.add(c.getString(1))
        }
        assertTrue(heldBillIndexes.contains("index_held_bills_org_id_updated_at_ms"))

        val variantIndexes = mutableSetOf<String>()
        sqlite.query("PRAGMA index_list(`product_variants`)").use { c ->
            while (c.moveToNext()) variantIndexes.add(c.getString(1))
        }
        assertTrue(variantIndexes.contains("index_product_variants_product_id"))

        val customerCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`customers`)").use { c ->
            while (c.moveToNext()) customerCols.add(c.getString(1))
        }
        assertTrue(customerCols.contains("photo_path"))
        assertTrue(customerCols.contains("overdue_charge_enabled"))
        assertTrue(customerCols.contains("auto_credit_sms_enabled"))
        assertTrue(customerCols.contains("credit_sms_preset_id"))
        assertTrue(customerCols.contains("company_name"))
        assertTrue(customerCols.contains("identity_title"))

        val reminderCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`credit_reminders`)").use { c ->
            while (c.moveToNext()) reminderCols.add(c.getString(1))
        }
        assertTrue(reminderCols.contains("upi_link"))
        assertTrue(reminderCols.contains("error_detail"))
        assertTrue(reminderCols.contains("sent_at_ms"))

        val creditLedgerCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`credit_ledger`)").use { c ->
            while (c.moveToNext()) creditLedgerCols.add(c.getString(1))
        }
        assertTrue(creditLedgerCols.contains("bill_sale_id"))
        assertTrue(creditLedgerCols.contains("bill_invoice_no"))
        assertTrue(creditLedgerCols.contains("attachment_path"))
        assertTrue(creditLedgerCols.contains("attachment_label"))

        val supplierLedgerCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`supplier_ledger`)").use { c ->
            while (c.moveToNext()) supplierLedgerCols.add(c.getString(1))
        }
        assertTrue(supplierLedgerCols.contains("attachment_path"))
        assertTrue(supplierLedgerCols.contains("attachment_label"))

        val tableNames = mutableSetOf<String>()
        sqlite.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
            while (cursor.moveToNext()) tableNames.add(cursor.getString(0))
        }

        val requiredTables = listOf(
            // Phase 2
            "categories", "brands", "suppliers", "products", "price_history", "stock_movements",
            "purchase_orders", "purchase_order_items", "supplier_ledger",
            // Phase 3
            "customers", "credit_ledger", "credit_reminders",
            // Phase 4
            "sales", "sale_items", "sale_payments", "held_bills",
            // Phase 5
            "loyalty_config", "loyalty_cards", "loyalty_ledger", "loyalty_rewards",
            // Phase 6
            "expenses", "cash_drawer_sessions",
            // Phase 7
            "branch_transfers", "backup_records", "sync_conflicts", "pharmacy_dispense_logs",
            // Flagship / Restaurant Suite (v8)
            "restaurant_tables", "dining_orders", "kot_tickets", "kot_items",
            "modifier_groups", "modifier_options", "product_meta",
            // Product Variants & Weight (v10)
            "product_variants",
            // ERPNext-inspired Pricing Rules & UOM Conversions (v13)
            "pricing_rules", "product_uom_conversions",
            // AureusERP-inspired Chatter & Activity Timeline (v14)
            "record_activities"
        )
        for (tbl in requiredTables) {
            assertTrue("Missing migrated table: $tbl", tbl in tableNames)
        }

        val productCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`products`)").use { c ->
            while (c.moveToNext()) productCols.add(c.getString(1))
        }
        assertTrue(productCols.contains("sell_by_weight"))
        assertTrue(productCols.contains("has_variants"))
        assertTrue(productCols.contains("tags"))

        val saleCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`sales`)").use { c ->
            while (c.moveToNext()) saleCols.add(c.getString(1))
        }
        assertTrue(saleCols.contains("docstatus"))
        assertTrue(saleCols.contains("amended_from"))
        assertTrue(saleCols.contains("amendment_seq"))
        assertTrue(saleCols.contains("applied_pricing_rule_summary"))

        val saleItemCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`sale_items`)").use { c ->
            while (c.moveToNext()) saleItemCols.add(c.getString(1))
        }
        assertTrue(saleItemCols.contains("conversion_factor"))
        assertTrue(saleItemCols.contains("stock_qty"))
        assertTrue(saleItemCols.contains("applied_rule_id"))
        assertTrue(saleItemCols.contains("is_free_item"))

        val poCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`purchase_orders`)").use { c ->
            while (c.moveToNext()) poCols.add(c.getString(1))
        }
        assertTrue(poCols.contains("docstatus"))
        assertTrue(poCols.contains("amended_from"))
        assertTrue(poCols.contains("amendment_seq"))

        val poItemCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`purchase_order_items`)").use { c ->
            while (c.moveToNext()) poItemCols.add(c.getString(1))
        }
        assertTrue(poItemCols.contains("uom"))
        assertTrue(poItemCols.contains("conversion_factor"))
        assertTrue(poItemCols.contains("stock_qty"))
        assertTrue(poItemCols.contains("variant_id"))
        assertTrue(poItemCols.contains("variant_name"))

        // v18 tables & columns
        assertTrue("Missing migrated table: cash_drawer_movements", "cash_drawer_movements" in tableNames)
        val drawerCols = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(`cash_drawer_sessions`)").use { c ->
            while (c.moveToNext()) drawerCols.add(c.getString(1))
        }
        assertTrue(drawerCols.contains("cash_supplier_payments"))
        assertTrue(drawerCols.contains("cash_in"))
        assertTrue(drawerCols.contains("cash_out"))

        assertTrue(poCols.contains("supplier_invoice_no"))
        assertTrue(poCols.contains("tax_amount"))
        assertTrue(poCols.contains("discount_amount"))
        assertTrue(creditLedgerCols.contains("reference_no"))
        assertTrue(supplierLedgerCols.contains("po_number"))
        assertTrue(supplierLedgerCols.contains("reference_no"))
        assertTrue(supplierLedgerCols.contains("due_date_ms"))

        helper.close()
        SQLiteDatabase.deleteDatabase(ctx.getDatabasePath(dbName))
    }

    @Test
    fun fullEndToEndRetailLifecycleAcrossAllModulesAndRbacMatrix() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, RetailCoreDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val invRepo = InventoryRepository(db)
            val custRepo = CustomerRepository(db)
            val posRepo = PosRepository(db)
            val loyaltyRepo = LoyaltyRepository(db)
            val financeRepo = FinanceRepository(db)
            val opsRepo = OperationsRepository(db, AppPreferences(ctx))

            val orgId = "org_e2e"
            val br1Id = "br_e2e_1"
            db.organisationDao().upsert(
                OrganisationEntity(
                    id = orgId,
                    ownerUid = "local_device_owner",
                    businessName = "NexusPOS Flagship",
                    businessType = "GENERAL",
                    currencyCode = "INR",
                    taxScheme = "GST",
                    pharmacyMode = true,
                    createdAtMs = 1L,
                    updatedAtMs = 1L
                )
            )
            db.branchDao().upsert(
                BranchEntity(
                    id = br1Id,
                    orgId = orgId,
                    branchCode = "BR01",
                    name = "Flagship Main",
                    createdAtMs = 1L,
                    updatedAtMs = 1L
                )
            )
            val ownerEntity = EmployeeEntity(
                id = "emp_own",
                orgId = orgId,
                branchId = br1Id,
                displayName = "Owner",
                role = "OWNER",
                pinSalt = "s",
                pinHash = "h",
                active = true,
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
            val owner = EmployeeEntityProxy("emp_own", "Owner", "OWNER")
            val manager = EmployeeEntityProxy("emp_mgr", "Manager", "MANAGER")
            val cashier = EmployeeEntityProxy("emp_csh", "Cashier", "CASHIER")

            // 1. Add product with opening stock 20
            val product = invRepo.saveProduct(
                orgId, br1Id, ownerEntity,
                ProductInput(
                    existingId = null, name = "Cold Brew 250ml", sku = "CB-250", barcode = "8900000000012",
                    imageUri = "", categoryName = "Beverages", brandName = "Nexus", supplierId = "",
                    description = "", purchasePrice = 60.0, sellingPrice = 100.0, wholesalePrice = 90.0,
                    mrp = 100.0, taxRatePercent = 0.0, hsnCode = "", unit = "PCS", minStock = 5.0,
                    maxStock = 100.0, openingStock = 20.0, batchNumber = "B1", expiryDateMs = 0L,
                    serialNumber = "", variantSummary = ""
                )
            ).getOrThrow()

            // 2. Register customer + issue opaque QR membership card
            val customer = custRepo.saveCustomer(
                orgId, br1Id, owner,
                CustomerInput(name = "Kavita Desai", phone = "9820012345", creditLimit = 500.0)
            ).getOrThrow()
            val card = loyaltyRepo.issueOrReissueCard(orgId, br1Id, cashier, customer, "Joined").getOrThrow()
            assertTrue(loyaltyRepo.verifyQrOffline(orgId, card.qrPayload) is QrVerificationResult.Valid)

            // 3. Open cash drawer with float 1000
            val drawer = financeRepo.openCashDrawer(orgId, br1Id, manager, 1000.0, "Open", System.currentTimeMillis() - 60_000L).getOrThrow()

            // 4. POS Checkout: 3x Cold Brew = 300 (200 Cash + 100 Credit)
            val saleResult = posRepo.completeSale(
                orgId = orgId,
                branchId = br1Id,
                branchCode = "BR01",
                actor = cashier,
                cartLines = listOf(
                    CartLine(
                        productId = product.id, productName = product.name, sku = product.sku,
                        unit = product.unit, qty = 3.0, unitCost = product.purchasePrice,
                        unitPrice = product.sellingPrice, taxRatePercent = 0.0
                    )
                ),
                customerId = customer.id,
                customerName = customer.name,
                payments = listOf(
                    PaymentTenderInput("CASH", 200.0),
                    PaymentTenderInput("CREDIT", 100.0)
                )
            ).getOrThrow()

            // Earn loyalty points idempotently
            val earned = loyaltyRepo.earnPointsForSale(
                orgId, br1Id, cashier, customer.id, customer.name,
                saleResult.detail.sale.grandTotal, saleResult.detail.sale.invoiceNo,
                idempotencyKey = "earn_${saleResult.detail.sale.id}"
            ).getOrThrow()
            assertTrue(earned > 0)

            // 5. Record cash expense 50 & reconcile cash drawer (1000 + 200 - 50 = 1150)
            financeRepo.recordExpense(orgId, br1Id, manager, "SUPPLIES", "Ice bags", 50.0, "CASH").getOrThrow()
            val closed = financeRepo.closeCashDrawer(orgId, br1Id, manager, 1150.0, "Balanced").getOrThrow()
            assertEquals(0.0, closed.variance, 0.001)

            // Check P&L: Sales 300, Cost 180 -> Gross Profit 120, Expense 50 -> Net Profit 70
            val analytics = financeRepo.loadAnalytics(orgId, ReportPeriod.TODAY)
            assertEquals(300.0, analytics.metrics.grossSales, 0.001)
            assertEquals(120.0, analytics.metrics.grossProfit, 0.001)
            assertEquals(70.0, analytics.netProfit, 0.001)

            // 6. Multi-branch creation & stock transfer (17 left -> transfer 5)
            val br2 = opsRepo.createBranch(orgId, owner, "BR02", "North Outlet").getOrThrow()
            opsRepo.transferStockBetweenBranches(orgId, manager, br1Id, br2.id, product.id, 5.0).getOrThrow()
            // Stock movement invariant: 20 opening - 3 sold - 5 out + 5 in = 17
            assertEquals(17.0, db.stockMovementDao().sumMovementsForProduct(product.id), 0.001)

            // 7. Encrypted backup export -> wipe -> restore round-trip
            val backup = opsRepo.createEncryptedBackup(orgId, br1Id, owner, "ReleasePass#8", "e2e.nposbak").getOrThrow()
            db.openHelper.writableDatabase.execSQL("DELETE FROM products WHERE org_id = ?", arrayOf(orgId))
            db.openHelper.writableDatabase.execSQL("DELETE FROM customers WHERE org_id = ?", arrayOf(orgId))
            opsRepo.restoreEncryptedBackup(orgId, br1Id, owner, backup.archiveBytes, "ReleasePass#8", "e2e.nposbak").getOrThrow()
            assertNotNull(db.productDao().getById(product.id))
            assertNotNull(db.customerDao().getById(customer.id))

            // 8. RBAC matrix strictness across all 4 roles
            assertTrue(RbacPolicy.hasPermission(EmployeeRole.OWNER, Permission.MANAGE_BACKUP_AND_SYNC))
            assertFalse(RbacPolicy.hasPermission(EmployeeRole.MANAGER, Permission.MANAGE_BACKUP_AND_SYNC))
            assertFalse(RbacPolicy.hasPermission(EmployeeRole.CASHIER, Permission.VIEW_COST_AND_PROFIT))
            assertFalse(RbacPolicy.hasPermission(EmployeeRole.INVENTORY, Permission.POS_CHECKOUT))
            assertTrue(RbacPolicy.hasPermission(EmployeeRole.INVENTORY, Permission.VIEW_COST_ONLY))
            assertTrue(drawer.status == "OPEN")
        } finally {
            db.close()
        }
    }
}
