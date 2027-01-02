package com.example.core.cloud

import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.CreditLedgerEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.ProductEntity
import com.example.core.database.StockMovementEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Vendor-neutral cloud synchronization interface.
 * Swapping Firebase Firestore for Supabase or a custom REST backend only requires
 * providing a new implementation of this interface.
 */
interface CloudSyncBackend {
    val providerName: String

    suspend fun upsertOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit>
    suspend fun updateOrganisation(org: OrganisationEntity, ownerUid: String): Result<Unit>
    suspend fun deleteOrganisation(orgId: String, ownerUid: String): Result<Unit> = Result.success(Unit)
    suspend fun upsertUserOrgLink(userId: String, orgId: String, role: String): Result<Unit>
    suspend fun upsertBranch(branch: BranchEntity, ownerUid: String): Result<Unit>
    suspend fun pushAuditLog(entry: AuditLogEntity, ownerUid: String): Result<Unit>
    suspend fun fetchUserOrgId(userId: String): Result<String?>
    suspend fun fetchUserOrganisations(ownerUid: String): Result<List<OrganisationEntity>> = Result.success(emptyList())

    // --- Shop Code Staff Invite ---
    suspend fun createShopCode(
        code: String,
        orgId: String,
        ownerUid: String,
        orgName: String,
        defaultRole: String,
        expiresAtMs: Long
    ): Result<ShopCodeInfo> = Result.failure(UnsupportedOperationException("Shop codes not supported"))

    suspend fun revokeShopCode(code: String, ownerUid: String): Result<Unit> = Result.success(Unit)

    suspend fun fetchShopCode(code: String): Result<ShopCodeInfo?> = Result.success(null)

    suspend fun joinOrganisationWithShopCode(code: String, userUid: String): Result<OrganisationEntity> =
        Result.failure(UnsupportedOperationException("Shop code join not supported"))

    // --- Multi-Device Catalog, Stock Replay & Sales Sync ---
    suspend fun pushProduct(product: ProductEntity): Result<Unit> = Result.success(Unit)
    suspend fun pushStockMovement(movement: StockMovementEntity): Result<Unit> = Result.success(Unit)
    suspend fun pushSale(bundle: CloudSaleBundle): Result<Unit> = Result.success(Unit)

    suspend fun fetchProducts(orgId: String): Result<List<ProductEntity>> = Result.success(emptyList())
    suspend fun fetchProductsSince(orgId: String, sinceMs: Long): Result<List<ProductEntity>> = fetchProducts(orgId)
    suspend fun fetchStockMovements(orgId: String): Result<List<StockMovementEntity>> = Result.success(emptyList())
    suspend fun fetchStockMovementsSince(orgId: String, sinceMs: Long): Result<List<StockMovementEntity>> = fetchStockMovements(orgId)
    suspend fun fetchSales(orgId: String): Result<List<CloudSaleBundle>> = Result.success(emptyList())
    suspend fun fetchSalesSince(orgId: String, sinceMs: Long): Result<List<CloudSaleBundle>> = fetchSales(orgId)

    fun observeRemoteProducts(orgId: String): Flow<List<ProductEntity>> = emptyFlow()
    fun observeRemoteStockMovements(orgId: String): Flow<List<StockMovementEntity>> = emptyFlow()
    fun observeRemoteSales(orgId: String): Flow<List<CloudSaleBundle>> = emptyFlow()

    // --- Multi-Device Customers, Khata Ledger & Expenses Sync ---
    suspend fun pushCustomer(customer: CustomerEntity): Result<Unit> = Result.success(Unit)
    suspend fun pushCreditLedgerEntry(entry: CreditLedgerEntity): Result<Unit> = Result.success(Unit)
    suspend fun pushExpense(expense: ExpenseEntity): Result<Unit> = Result.success(Unit)
    suspend fun softDeleteExpense(orgId: String, expenseId: String): Result<Unit> = Result.success(Unit)

    suspend fun fetchCustomers(orgId: String): Result<List<CustomerEntity>> = Result.success(emptyList())
    suspend fun fetchCustomersSince(orgId: String, sinceMs: Long): Result<List<CustomerEntity>> = fetchCustomers(orgId)
    suspend fun fetchCreditLedger(orgId: String): Result<List<CreditLedgerEntity>> = Result.success(emptyList())
    suspend fun fetchCreditLedgerSince(orgId: String, sinceMs: Long): Result<List<CreditLedgerEntity>> = fetchCreditLedger(orgId)
    suspend fun fetchExpenses(orgId: String): Result<List<RemoteExpenseRecord>> = Result.success(emptyList())
    suspend fun fetchExpensesSince(orgId: String, sinceMs: Long): Result<List<RemoteExpenseRecord>> = fetchExpenses(orgId)

    fun observeRemoteCustomers(orgId: String): Flow<List<CustomerEntity>> = emptyFlow()
    fun observeRemoteCreditLedger(orgId: String): Flow<List<CreditLedgerEntity>> = emptyFlow()
    fun observeRemoteExpenses(orgId: String): Flow<List<RemoteExpenseRecord>> = emptyFlow()

    // --- Same-Branch Shared Held Bills Sync (with soft-delete tombstones) ---
    suspend fun pushHeldBill(record: RemoteHeldBillRecord): Result<Unit> = Result.success(Unit)
    suspend fun fetchHeldBillsSince(orgId: String, sinceMs: Long = 0L): Result<List<RemoteHeldBillRecord>> = Result.success(emptyList())
    fun observeRemoteHeldBills(orgId: String): Flow<List<RemoteHeldBillRecord>> = emptyFlow()

    // --- Chunked Batch Uploads (override with Firestore WriteBatch for fewer round-trips) ---
    suspend fun pushProductsBatch(products: List<ProductEntity>): Set<String> =
        products.filter { pushProduct(it).isFailure }.mapTo(mutableSetOf()) { it.id }

    suspend fun pushSalesBatch(bundles: List<CloudSaleBundle>): Set<String> =
        bundles.filter { pushSale(it).isFailure }.mapTo(mutableSetOf()) { it.sale.id }

    suspend fun pushCustomersBatch(customers: List<CustomerEntity>): Set<String> =
        customers.filter { pushCustomer(it).isFailure }.mapTo(mutableSetOf()) { it.id }

    suspend fun pushHeldBillsBatch(records: List<RemoteHeldBillRecord>): Set<String> =
        records.filter { pushHeldBill(it).isFailure }.mapTo(mutableSetOf()) { it.bill.id }
}
