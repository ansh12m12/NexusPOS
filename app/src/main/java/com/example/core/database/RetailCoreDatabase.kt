package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        OrganisationEntity::class,
        BranchEntity::class,
        EmployeeEntity::class,
        AuditLogEntity::class,
        SyncQueueEntity::class,
        BusinessSettingEntity::class,
        CategoryEntity::class,
        BrandEntity::class,
        SupplierEntity::class,
        ProductEntity::class,
        PriceHistoryEntity::class,
        StockMovementEntity::class,
        PurchaseOrderEntity::class,
        PurchaseOrderItemEntity::class,
        SupplierLedgerEntity::class,
        CustomerEntity::class,
        CreditLedgerEntity::class,
        CreditReminderEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        SalePaymentEntity::class,
        HeldBillEntity::class,
        LoyaltyConfigEntity::class,
        LoyaltyCardEntity::class,
        LoyaltyLedgerEntity::class,
        LoyaltyRewardEntity::class,
        ExpenseEntity::class,
        CashDrawerSessionEntity::class,
        CashDrawerMovementEntity::class,
        BranchTransferEntity::class,
        BackupRecordEntity::class,
        SyncConflictEntity::class,
        PharmacyDispenseLogEntity::class,
        RestaurantTableEntity::class,
        DiningOrderEntity::class,
        KotTicketEntity::class,
        KotItemEntity::class,
        ModifierGroupEntity::class,
        ModifierOptionEntity::class,
        ProductMetaEntity::class,
        ProductVariantEntity::class,
        PricingRuleEntity::class,
        ProductUomConversionEntity::class,
        RecordActivityEntity::class
    ],
    version = 18,
    exportSchema = false
)
abstract class RetailCoreDatabase : RoomDatabase() {
    abstract fun organisationDao(): OrganisationDao
    abstract fun branchDao(): BranchDao
    abstract fun employeeDao(): EmployeeDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun settingDao(): SettingDao

    // Phase 2 DAOs
    abstract fun productDao(): ProductDao
    abstract fun productVariantDao(): ProductVariantDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun supplierDao(): SupplierDao
    abstract fun purchaseOrderDao(): PurchaseOrderDao

    // Phase 3 DAOs
    abstract fun customerDao(): CustomerDao
    abstract fun creditLedgerDao(): CreditLedgerDao
    abstract fun creditReminderDao(): CreditReminderDao

    // Phase 4 DAOs
    abstract fun saleDao(): SaleDao
    abstract fun heldBillDao(): HeldBillDao

    // Phase 5 DAOs
    abstract fun loyaltyConfigDao(): LoyaltyConfigDao
    abstract fun loyaltyCardDao(): LoyaltyCardDao
    abstract fun loyaltyLedgerDao(): LoyaltyLedgerDao
    abstract fun loyaltyRewardDao(): LoyaltyRewardDao

    // Phase 6 DAOs
    abstract fun expenseDao(): ExpenseDao
    abstract fun cashDrawerDao(): CashDrawerDao

    // Phase 7 DAOs
    abstract fun branchTransferDao(): BranchTransferDao
    abstract fun backupRecordDao(): BackupRecordDao
    abstract fun syncConflictDao(): SyncConflictDao
    abstract fun pharmacyDispenseDao(): PharmacyDispenseDao

    // Phase 9 / Restaurant Suite DAOs
    abstract fun restaurantTableDao(): RestaurantTableDao
    abstract fun diningOrderDao(): DiningOrderDao
    abstract fun kotDao(): KotDao
    abstract fun modifierDao(): ModifierDao

    // ERPNext-inspired lifecycle, UOM & pricing rules DAOs
    abstract fun pricingRuleDao(): PricingRuleDao
    abstract fun productUomDao(): ProductUomDao

    // AureusERP-inspired Chatter & follow-up activity DAO
    abstract fun recordActivityDao(): RecordActivityDao

    companion object {
        const val DATABASE_NAME = "retailcore_pos.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `categories` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_categories_org_id_name` ON `categories` (`org_id`, `name`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `brands` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_brands_org_id_name` ON `brands` (`org_id`, `name`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `suppliers` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `contact_person` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `gstin` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `credit_terms_days` INTEGER NOT NULL,
                        `opening_balance` REAL NOT NULL,
                        `status` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_org_id_name` ON `suppliers` (`org_id`, `name`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `products` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `sku` TEXT NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `image_uri` TEXT NOT NULL,
                        `category_name` TEXT NOT NULL,
                        `brand_name` TEXT NOT NULL,
                        `supplier_id` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `purchase_price` REAL NOT NULL,
                        `selling_price` REAL NOT NULL,
                        `wholesale_price` REAL NOT NULL,
                        `mrp` REAL NOT NULL,
                        `tax_rate_percent` REAL NOT NULL,
                        `hsn_code` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `min_stock` REAL NOT NULL,
                        `max_stock` REAL NOT NULL,
                        `stock_qty` REAL NOT NULL,
                        `batch_number` TEXT NOT NULL,
                        `expiry_date_ms` INTEGER NOT NULL,
                        `serial_number` TEXT NOT NULL,
                        `variant_summary` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_products_org_id_sku` ON `products` (`org_id`, `sku`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_org_id_barcode` ON `products` (`org_id`, `barcode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_org_id_name` ON `products` (`org_id`, `name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_org_id_expiry_date_ms` ON `products` (`org_id`, `expiry_date_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `price_history` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `old_purchase_price` REAL NOT NULL,
                        `new_purchase_price` REAL NOT NULL,
                        `old_selling_price` REAL NOT NULL,
                        `new_selling_price` REAL NOT NULL,
                        `changed_by` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`product_id`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_history_product_id_created_at_ms` ON `price_history` (`product_id`, `created_at_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `stock_movements` (
                        `id` TEXT NOT NULL,
                        `idempotency_key` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `product_name` TEXT NOT NULL,
                        `batch_number` TEXT NOT NULL,
                        `ref_type` TEXT NOT NULL,
                        `ref_id` TEXT NOT NULL,
                        `qty_delta` REAL NOT NULL,
                        `balance_after` REAL NOT NULL,
                        `unit_cost` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_movements_idempotency_key` ON `stock_movements` (`idempotency_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_org_id_product_id_created_at_ms` ON `stock_movements` (`org_id`, `product_id`, `created_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_org_id_created_at_ms` ON `stock_movements` (`org_id`, `created_at_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `purchase_orders` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `po_number` TEXT NOT NULL,
                        `supplier_id` TEXT NOT NULL,
                        `supplier_name` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `total_amount` REAL NOT NULL,
                        `paid_amount` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_by` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_purchase_orders_org_id_po_number` ON `purchase_orders` (`org_id`, `po_number`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_orders_org_id_supplier_id` ON `purchase_orders` (`org_id`, `supplier_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_orders_org_id_created_at_ms` ON `purchase_orders` (`org_id`, `created_at_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `purchase_order_items` (
                        `id` TEXT NOT NULL,
                        `po_id` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `product_name` TEXT NOT NULL,
                        `ordered_qty` REAL NOT NULL,
                        `received_qty` REAL NOT NULL,
                        `unit_cost` REAL NOT NULL,
                        `batch_number` TEXT NOT NULL,
                        `expiry_date_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`po_id`) REFERENCES `purchase_orders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_order_items_po_id` ON `purchase_order_items` (`po_id`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `supplier_ledger` (
                        `id` TEXT NOT NULL,
                        `idempotency_key` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `supplier_id` TEXT NOT NULL,
                        `entry_type` TEXT NOT NULL,
                        `ref_id` TEXT NOT NULL,
                        `debit` REAL NOT NULL,
                        `credit` REAL NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_supplier_ledger_idempotency_key` ON `supplier_ledger` (`idempotency_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_ledger_org_id_supplier_id_created_at_ms` ON `supplier_ledger` (`org_id`, `supplier_id`, `created_at_ms`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `customers` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `customer_code` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `gstin` TEXT NOT NULL,
                        `dob_text` TEXT NOT NULL,
                        `segment` TEXT NOT NULL,
                        `credit_limit` REAL NOT NULL,
                        `default_discount_percent` REAL NOT NULL,
                        `default_due_days` INTEGER NOT NULL,
                        `reminder_consent` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customers_org_id_customer_code` ON `customers` (`org_id`, `customer_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customers_org_id_phone` ON `customers` (`org_id`, `phone`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customers_org_id_name` ON `customers` (`org_id`, `name`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `credit_ledger` (
                        `id` TEXT NOT NULL,
                        `idempotency_key` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `customer_id` TEXT NOT NULL,
                        `customer_name` TEXT NOT NULL,
                        `entry_type` TEXT NOT NULL,
                        `ref_id` TEXT NOT NULL,
                        `debit` REAL NOT NULL,
                        `credit` REAL NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `due_date_ms` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_credit_ledger_idempotency_key` ON `credit_ledger` (`idempotency_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_credit_ledger_org_id_customer_id_created_at_ms` ON `credit_ledger` (`org_id`, `customer_id`, `created_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_credit_ledger_org_id_due_date_ms` ON `credit_ledger` (`org_id`, `due_date_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `credit_reminders` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `customer_id` TEXT NOT NULL,
                        `customer_name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `amount_due` REAL NOT NULL,
                        `message` TEXT NOT NULL,
                        `channel` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `scheduled_at_ms` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_credit_reminders_org_id_customer_id` ON `credit_reminders` (`org_id`, `customer_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_credit_reminders_org_id_status_scheduled_at_ms` ON `credit_reminders` (`org_id`, `status`, `scheduled_at_ms`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sales` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `invoice_no` TEXT NOT NULL,
                        `doc_type` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `customer_id` TEXT NOT NULL,
                        `customer_name` TEXT NOT NULL,
                        `cashier_id` TEXT NOT NULL,
                        `cashier_name` TEXT NOT NULL,
                        `tax_inclusive` INTEGER NOT NULL,
                        `subtotal` REAL NOT NULL,
                        `discount_total` REAL NOT NULL,
                        `invoice_discount_type` TEXT NOT NULL,
                        `invoice_discount_value` REAL NOT NULL,
                        `tax_total` REAL NOT NULL,
                        `grand_total` REAL NOT NULL,
                        `cost_total` REAL NOT NULL,
                        `paid_total` REAL NOT NULL,
                        `credit_total` REAL NOT NULL,
                        `payment_summary` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `ref_sale_id` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sales_org_id_branch_id_invoice_no` ON `sales` (`org_id`, `branch_id`, `invoice_no`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_org_id_created_at_ms` ON `sales` (`org_id`, `created_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_org_id_doc_type_status` ON `sales` (`org_id`, `doc_type`, `status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_org_id_customer_id` ON `sales` (`org_id`, `customer_id`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sale_items` (
                        `id` TEXT NOT NULL,
                        `sale_id` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `product_name` TEXT NOT NULL,
                        `sku` TEXT NOT NULL,
                        `hsn_code` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `qty` REAL NOT NULL,
                        `unit_cost_snapshot` REAL NOT NULL,
                        `unit_price_snapshot` REAL NOT NULL,
                        `discount_type` TEXT NOT NULL,
                        `discount_value` REAL NOT NULL,
                        `discount_amount` REAL NOT NULL,
                        `tax_rate_percent` REAL NOT NULL,
                        `tax_amount` REAL NOT NULL,
                        `line_total` REAL NOT NULL,
                        `returned_qty` REAL NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`sale_id`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_sale_id` ON `sale_items` (`sale_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_product_id` ON `sale_items` (`product_id`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sale_payments` (
                        `id` TEXT NOT NULL,
                        `sale_id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `method` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `reference` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`sale_id`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_payments_sale_id` ON `sale_payments` (`sale_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_payments_org_id_created_at_ms` ON `sale_payments` (`org_id`, `created_at_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `held_bills` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `customer_id` TEXT NOT NULL,
                        `customer_name` TEXT NOT NULL,
                        `cart_json` TEXT NOT NULL,
                        `discount_type` TEXT NOT NULL,
                        `discount_value` REAL NOT NULL,
                        `tax_inclusive` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `cashier_name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_held_bills_org_id_created_at_ms` ON `held_bills` (`org_id`, `created_at_ms`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `loyalty_config` (
                        `org_id` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `spend_unit_amount` REAL NOT NULL,
                        `points_per_unit` INTEGER NOT NULL,
                        `redeem_value_per_point` REAL NOT NULL,
                        `min_redeem_points` INTEGER NOT NULL,
                        `max_redeem_percent_of_bill` REAL NOT NULL,
                        `point_expiry_days` INTEGER NOT NULL,
                        `silver_min_points` INTEGER NOT NULL,
                        `gold_min_points` INTEGER NOT NULL,
                        `platinum_min_points` INTEGER NOT NULL,
                        `silver_multiplier` REAL NOT NULL,
                        `gold_multiplier` REAL NOT NULL,
                        `platinum_multiplier` REAL NOT NULL,
                        `hmac_secret_b64` TEXT NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`org_id`)
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `loyalty_cards` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `customer_id` TEXT NOT NULL,
                        `customer_name` TEXT NOT NULL,
                        `token_id` TEXT NOT NULL,
                        `card_number` TEXT NOT NULL,
                        `version` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `qr_payload` TEXT NOT NULL,
                        `issued_at_ms` INTEGER NOT NULL,
                        `revoked_at_ms` INTEGER NOT NULL,
                        `revoke_reason` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loyalty_cards_token_id` ON `loyalty_cards` (`token_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_cards_org_id_customer_id_status` ON `loyalty_cards` (`org_id`, `customer_id`, `status`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `loyalty_ledger` (
                        `id` TEXT NOT NULL,
                        `idempotency_key` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `customer_id` TEXT NOT NULL,
                        `customer_name` TEXT NOT NULL,
                        `card_token_id` TEXT NOT NULL,
                        `entry_type` TEXT NOT NULL,
                        `ref_id` TEXT NOT NULL,
                        `points_delta` INTEGER NOT NULL,
                        `balance_after` INTEGER NOT NULL,
                        `bill_amount` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `expires_at_ms` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loyalty_ledger_idempotency_key` ON `loyalty_ledger` (`idempotency_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_ledger_org_id_customer_id_created_at_ms` ON `loyalty_ledger` (`org_id`, `customer_id`, `created_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_ledger_org_id_created_at_ms` ON `loyalty_ledger` (`org_id`, `created_at_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `loyalty_rewards` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `points_cost` INTEGER NOT NULL,
                        `reward_type` TEXT NOT NULL,
                        `reward_value` REAL NOT NULL,
                        `active` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_rewards_org_id_active` ON `loyalty_rewards` (`org_id`, `active`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `expenses` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `vendor_name` TEXT NOT NULL,
                        `reference_no` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `incurred_at_ms` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_org_id_incurred_at_ms` ON `expenses` (`org_id`, `incurred_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_org_id_category` ON `expenses` (`org_id`, `category`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `cash_drawer_sessions` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `opening_float` REAL NOT NULL,
                        `cash_sales` REAL NOT NULL,
                        `cash_refunds` REAL NOT NULL,
                        `cash_collections` REAL NOT NULL,
                        `cash_expenses` REAL NOT NULL,
                        `expected_cash` REAL NOT NULL,
                        `counted_cash` REAL NOT NULL,
                        `variance` REAL NOT NULL,
                        `opened_by` TEXT NOT NULL,
                        `closed_by` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `opened_at_ms` INTEGER NOT NULL,
                        `closed_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_drawer_sessions_org_id_branch_id_status` ON `cash_drawer_sessions` (`org_id`, `branch_id`, `status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_drawer_sessions_org_id_opened_at_ms` ON `cash_drawer_sessions` (`org_id`, `opened_at_ms`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `branch_transfers` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `transfer_no` TEXT NOT NULL,
                        `from_branch_id` TEXT NOT NULL,
                        `from_branch_name` TEXT NOT NULL,
                        `to_branch_id` TEXT NOT NULL,
                        `to_branch_name` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `product_name` TEXT NOT NULL,
                        `sku` TEXT NOT NULL,
                        `qty` REAL NOT NULL,
                        `unit_cost` REAL NOT NULL,
                        `batch_number` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_branch_transfers_org_id_transfer_no` ON `branch_transfers` (`org_id`, `transfer_no`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_branch_transfers_org_id_created_at_ms` ON `branch_transfers` (`org_id`, `created_at_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `backup_records` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `backup_type` TEXT NOT NULL,
                        `file_label` TEXT NOT NULL,
                        `size_bytes` INTEGER NOT NULL,
                        `sha256_hex` TEXT NOT NULL,
                        `record_count` INTEGER NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_backup_records_org_id_created_at_ms` ON `backup_records` (`org_id`, `created_at_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sync_conflicts` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `entity_type` TEXT NOT NULL,
                        `entity_id` TEXT NOT NULL,
                        `local_version` INTEGER NOT NULL,
                        `server_version` INTEGER NOT NULL,
                        `local_json` TEXT NOT NULL,
                        `server_json` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `resolved_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_conflicts_org_id_status_created_at_ms` ON `sync_conflicts` (`org_id`, `status`, `created_at_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `pharmacy_dispense_logs` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `sale_id` TEXT NOT NULL,
                        `invoice_no` TEXT NOT NULL,
                        `customer_name` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `product_name` TEXT NOT NULL,
                        `batch_number` TEXT NOT NULL,
                        `expiry_date_ms` INTEGER NOT NULL,
                        `schedule_class` TEXT NOT NULL,
                        `doctor_name` TEXT NOT NULL,
                        `prescription_ref` TEXT NOT NULL,
                        `dispensed_by` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pharmacy_dispense_logs_org_id_created_at_ms` ON `pharmacy_dispense_logs` (`org_id`, `created_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pharmacy_dispense_logs_org_id_schedule_class` ON `pharmacy_dispense_logs` (`org_id`, `schedule_class`)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `restaurant_tables` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `zone` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `capacity` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `active_order_id` TEXT NOT NULL,
                        `guest_count` INTEGER NOT NULL,
                        `occupied_at_ms` INTEGER NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_restaurant_tables_org_id_branch_id_sort_order` ON `restaurant_tables` (`org_id`, `branch_id`, `sort_order`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_restaurant_tables_org_id_status` ON `restaurant_tables` (`org_id`, `status`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `dining_orders` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `order_no` TEXT NOT NULL,
                        `order_type` TEXT NOT NULL,
                        `table_id` TEXT NOT NULL,
                        `table_label` TEXT NOT NULL,
                        `guest_count` INTEGER NOT NULL,
                        `customer_name` TEXT NOT NULL,
                        `customer_phone` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `items_json` TEXT NOT NULL,
                        `subtotal` REAL NOT NULL,
                        `service_charge_percent` REAL NOT NULL,
                        `service_charge_amount` REAL NOT NULL,
                        `tip_amount` REAL NOT NULL,
                        `tax_amount` REAL NOT NULL,
                        `grand_total` REAL NOT NULL,
                        `split_count` INTEGER NOT NULL,
                        `sale_id` TEXT NOT NULL,
                        `cashier_name` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_dining_orders_org_id_branch_id_status` ON `dining_orders` (`org_id`, `branch_id`, `status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_dining_orders_org_id_table_id` ON `dining_orders` (`org_id`, `table_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_dining_orders_org_id_created_at_ms` ON `dining_orders` (`org_id`, `created_at_ms`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `kot_tickets` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `dining_order_id` TEXT NOT NULL,
                        `kot_no` TEXT NOT NULL,
                        `order_type` TEXT NOT NULL,
                        `table_label` TEXT NOT NULL,
                        `station` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `waiter_name` TEXT NOT NULL,
                        `void_reason` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_kot_tickets_org_id_branch_id_status_created_at_ms` ON `kot_tickets` (`org_id`, `branch_id`, `status`, `created_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_kot_tickets_dining_order_id` ON `kot_tickets` (`dining_order_id`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `kot_items` (
                        `id` TEXT NOT NULL,
                        `kot_id` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `product_name` TEXT NOT NULL,
                        `qty` REAL NOT NULL,
                        `modifiers_summary` TEXT NOT NULL,
                        `kitchen_note` TEXT NOT NULL,
                        `station` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`kot_id`) REFERENCES `kot_tickets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_kot_items_kot_id` ON `kot_items` (`kot_id`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `modifier_groups` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `selection_type` TEXT NOT NULL,
                        `required` INTEGER NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_modifier_groups_org_id_sort_order` ON `modifier_groups` (`org_id`, `sort_order`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `modifier_options` (
                        `id` TEXT NOT NULL,
                        `group_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `price_delta` REAL NOT NULL,
                        `dietary_tag` TEXT NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`group_id`) REFERENCES `modifier_groups`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_modifier_options_group_id_sort_order` ON `modifier_options` (`group_id`, `sort_order`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `product_meta` (
                        `product_id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `dietary_tag` TEXT NOT NULL,
                        `kitchen_station` TEXT NOT NULL,
                        `prep_time_min` INTEGER NOT NULL,
                        `modifier_group_ids_csv` TEXT NOT NULL,
                        PRIMARY KEY(`product_id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_meta_org_id` ON `product_meta` (`org_id`)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `photo_path` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `overdue_charge_enabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `credit_reminders` ADD COLUMN `upi_link` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `credit_reminders` ADD COLUMN `error_detail` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `credit_reminders` ADD COLUMN `sent_at_ms` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `sell_by_weight` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `has_variants` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `product_variants` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `variant_name` TEXT NOT NULL,
                        `sku` TEXT NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `purchase_price` REAL NOT NULL,
                        `selling_price` REAL NOT NULL,
                        `mrp` REAL NOT NULL,
                        `stock_qty` REAL NOT NULL,
                        `min_stock` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        `active` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`product_id`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_org_id_product_id` ON `product_variants` (`org_id`, `product_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_org_id_barcode` ON `product_variants` (`org_id`, `barcode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_org_id_sku` ON `product_variants` (`org_id`, `sku`)")
                db.execSQL("ALTER TABLE `sale_items` ADD COLUMN `variant_id` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sale_items` ADD COLUMN `variant_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `stock_movements` ADD COLUMN `variant_id` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `stock_movements` ADD COLUMN `variant_name` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `credit_ledger` ADD COLUMN `bill_sale_id` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `credit_ledger` ADD COLUMN `bill_invoice_no` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `credit_ledger` ADD COLUMN `attachment_path` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `credit_ledger` ADD COLUMN `attachment_label` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `supplier_ledger` ADD COLUMN `attachment_path` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `supplier_ledger` ADD COLUMN `attachment_label` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `auto_credit_sms_enabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `credit_sms_preset_id` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Document lifecycle & amendment links on sales
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `docstatus` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `amended_from` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `amendment_seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `applied_pricing_rule_summary` TEXT NOT NULL DEFAULT ''")
                db.execSQL("""
                    UPDATE `sales`
                    SET `docstatus` = CASE
                        WHEN `status` IN ('VOIDED', 'CANCELLED') THEN 2
                        WHEN `status` = 'OPEN' AND `doc_type` != 'INVOICE' THEN 0
                        ELSE 1
                    END
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_org_id_docstatus_created_at_ms` ON `sales` (`org_id`, `docstatus`, `created_at_ms`)")

                // UOM conversion & pricing rule snapshots on sale_items
                db.execSQL("ALTER TABLE `sale_items` ADD COLUMN `conversion_factor` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `sale_items` ADD COLUMN `stock_qty` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("UPDATE `sale_items` SET `stock_qty` = `qty`")
                db.execSQL("ALTER TABLE `sale_items` ADD COLUMN `applied_rule_id` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sale_items` ADD COLUMN `applied_rule_title` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sale_items` ADD COLUMN `is_free_item` INTEGER NOT NULL DEFAULT 0")

                // Document lifecycle & amendment links on purchase_orders
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `docstatus` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `amended_from` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `amendment_seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""
                    UPDATE `purchase_orders`
                    SET `docstatus` = CASE
                        WHEN `status` = 'CANCELLED' THEN 2
                        WHEN `status` = 'DRAFT' THEN 0
                        ELSE 1
                    END
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_orders_org_id_docstatus_created_at_ms` ON `purchase_orders` (`org_id`, `docstatus`, `created_at_ms`)")

                // UOM conversion snapshots on purchase_order_items
                db.execSQL("ALTER TABLE `purchase_order_items` ADD COLUMN `uom` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `purchase_order_items` ADD COLUMN `conversion_factor` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `purchase_order_items` ADD COLUMN `stock_qty` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("UPDATE `purchase_order_items` SET `stock_qty` = `ordered_qty`")

                // Dynamic pricing rules table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `pricing_rules` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `active` INTEGER NOT NULL,
                        `priority` INTEGER NOT NULL,
                        `apply_on` TEXT NOT NULL,
                        `target_ref_id` TEXT NOT NULL,
                        `target_ref_label` TEXT NOT NULL,
                        `customer_segment` TEXT NOT NULL,
                        `min_qty` REAL NOT NULL,
                        `min_amount` REAL NOT NULL,
                        `valid_from_ms` INTEGER NOT NULL,
                        `valid_to_ms` INTEGER NOT NULL,
                        `rule_type` TEXT NOT NULL,
                        `discount_value` REAL NOT NULL,
                        `free_product_id` TEXT NOT NULL,
                        `free_qty` REAL NOT NULL,
                        `allow_stacking` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pricing_rules_org_id_active_priority` ON `pricing_rules` (`org_id`, `active`, `priority`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pricing_rules_org_id_apply_on_target_ref_id` ON `pricing_rules` (`org_id`, `apply_on`, `target_ref_id`)")

                // Product UOM conversions table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `product_uom_conversions` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `uom` TEXT NOT NULL,
                        `conversion_factor` REAL NOT NULL,
                        `default_selling_price` REAL NOT NULL,
                        `default_purchase_price` REAL NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`product_id`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_product_uom_conversions_product_id_uom` ON `product_uom_conversions` (`product_id`, `uom`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_uom_conversions_org_id_barcode` ON `product_uom_conversions` (`org_id`, `barcode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_uom_conversions_org_id_product_id` ON `product_uom_conversions` (`org_id`, `product_id`)")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `record_activities` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `entity_type` TEXT NOT NULL,
                        `entity_id` TEXT NOT NULL,
                        `activity_type` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `due_at_ms` INTEGER NOT NULL,
                        `is_done` INTEGER NOT NULL,
                        `completed_at_ms` INTEGER NOT NULL,
                        `created_by_id` TEXT NOT NULL,
                        `created_by_name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_record_activities_org_id_entity_type_entity_id_created_at_ms` ON `record_activities` (`org_id`, `entity_type`, `entity_id`, `created_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_record_activities_org_id_activity_type_is_done_due_at_ms` ON `record_activities` (`org_id`, `activity_type`, `is_done`, `due_at_ms`)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_product_id` ON `product_variants` (`product_id`)")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `company_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `identity_title` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `held_bills` ADD COLUMN `updated_at_ms` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `held_bills` SET `updated_at_ms` = `created_at_ms`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_held_bills_org_id_updated_at_ms` ON `held_bills` (`org_id`, `updated_at_ms`)")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Cash drawer reconciliation additions & manual Cash-In/Cash-Out movements
                db.execSQL("ALTER TABLE `cash_drawer_sessions` ADD COLUMN `cash_supplier_payments` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `cash_drawer_sessions` ADD COLUMN `cash_in` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `cash_drawer_sessions` ADD COLUMN `cash_out` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `cash_drawer_movements` (
                        `id` TEXT NOT NULL,
                        `org_id` TEXT NOT NULL,
                        `branch_id` TEXT NOT NULL,
                        `session_id` TEXT NOT NULL,
                        `movement_type` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `reason` TEXT NOT NULL,
                        `reference_no` TEXT NOT NULL DEFAULT '',
                        `employee_id` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_drawer_movements_org_id_session_id_created_at_ms` ON `cash_drawer_movements` (`org_id`, `session_id`, `created_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_drawer_movements_org_id_branch_id_created_at_ms` ON `cash_drawer_movements` (`org_id`, `branch_id`, `created_at_ms`)")

                // PO invoice, tax, discount & variant-level items
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `supplier_invoice_no` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `tax_amount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `discount_amount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `purchase_order_items` ADD COLUMN `variant_id` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `purchase_order_items` ADD COLUMN `variant_name` TEXT NOT NULL DEFAULT ''")

                // Customer & supplier ledger reference/PO/due-date metadata
                db.execSQL("ALTER TABLE `credit_ledger` ADD COLUMN `reference_no` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `supplier_ledger` ADD COLUMN `po_number` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `supplier_ledger` ADD COLUMN `reference_no` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `supplier_ledger` ADD COLUMN `due_date_ms` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18
        )

        fun build(context: Context): RetailCoreDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                RetailCoreDatabase::class.java,
                DATABASE_NAME
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(*ALL_MIGRATIONS)
                .build()
    }
}
