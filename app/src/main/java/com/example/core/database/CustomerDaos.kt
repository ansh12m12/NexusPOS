package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CustomerBalanceSummary(
    @ColumnInfo(name = "customer_id") val customerId: String,
    val balance: Double
)

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers WHERE org_id = :orgId AND status = 'ACTIVE' ORDER BY name ASC")
    fun observeActive(orgId: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE org_id = :orgId AND status = 'ACTIVE' ORDER BY name ASC")
    suspend fun getAllActive(orgId: String): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE org_id = :orgId ORDER BY name ASC")
    suspend fun getAllByOrg(orgId: String): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE org_id = :orgId ORDER BY updated_at_ms ASC")
    suspend fun getAllForSync(orgId: String): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE org_id = :orgId AND updated_at_ms >= :sinceMs ORDER BY updated_at_ms ASC")
    suspend fun getChangedSince(orgId: String, sinceMs: Long): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFromSync(customer: CustomerEntity)

    @Query("SELECT * FROM customers WHERE id = :customerId LIMIT 1")
    suspend fun getById(customerId: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE org_id = :orgId AND (customer_code = :code OR (phone != '' AND phone = :code)) AND status = 'ACTIVE' LIMIT 1")
    suspend fun findByCodeOrPhone(orgId: String, code: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE org_id = :orgId AND UPPER(customer_code) = UPPER(:code) AND id != :excludeId LIMIT 1")
    suspend fun findByCodeAnyStatus(orgId: String, code: String, excludeId: String = ""): CustomerEntity?

    @Query("SELECT customer_code FROM customers WHERE org_id = :orgId")
    suspend fun getAllCustomerCodes(orgId: String): List<String>

    @Query("SELECT COUNT(*) FROM customers WHERE org_id = :orgId")
    suspend fun countByOrg(orgId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(customer: CustomerEntity)

    @Update
    suspend fun update(customer: CustomerEntity)

    @Query("UPDATE customers SET status = 'ARCHIVED', updated_at_ms = :updatedAtMs WHERE id = :customerId")
    suspend fun archive(customerId: String, updatedAtMs: Long)

    @Query("UPDATE customers SET status = 'ACTIVE', updated_at_ms = :updatedAtMs WHERE id = :customerId")
    suspend fun restore(customerId: String, updatedAtMs: Long)

    @Query("UPDATE customers SET photo_path = :photoPath, updated_at_ms = :updatedAtMs WHERE id = :customerId")
    suspend fun updatePhotoPath(customerId: String, photoPath: String, updatedAtMs: Long)

    @Query("UPDATE customers SET overdue_charge_enabled = :enabled, updated_at_ms = :updatedAtMs WHERE id = :customerId")
    suspend fun updateOverdueChargeEnabled(customerId: String, enabled: Boolean, updatedAtMs: Long)

    @Query("UPDATE customers SET auto_credit_sms_enabled = :enabled, credit_sms_preset_id = :presetId, updated_at_ms = :updatedAtMs WHERE id = :customerId")
    suspend fun updateCreditSmsPrefs(customerId: String, enabled: Boolean, presetId: String, updatedAtMs: Long)

    @Query("UPDATE customers SET auto_credit_sms_enabled = :enabled, updated_at_ms = :updatedAtMs WHERE id IN (:customerIds)")
    suspend fun batchUpdateAutoCreditSms(customerIds: List<String>, enabled: Boolean, updatedAtMs: Long)

    @Query("UPDATE customers SET credit_sms_preset_id = :presetId, updated_at_ms = :updatedAtMs WHERE id IN (:customerIds)")
    suspend fun batchUpdateCreditSmsPreset(customerIds: List<String>, presetId: String, updatedAtMs: Long)

    @Query("UPDATE customers SET auto_credit_sms_enabled = :enabled, updated_at_ms = :updatedAtMs WHERE org_id = :orgId AND status = 'ACTIVE'")
    suspend fun setAutoCreditSmsForAll(orgId: String, enabled: Boolean, updatedAtMs: Long)
}

@Dao
interface CreditLedgerDao {
    @Query("SELECT * FROM credit_ledger WHERE org_id = :orgId AND customer_id = :customerId ORDER BY created_at_ms DESC")
    fun observeByCustomer(orgId: String, customerId: String): Flow<List<CreditLedgerEntity>>

    @Query("SELECT * FROM credit_ledger WHERE org_id = :orgId AND customer_id = :customerId ORDER BY created_at_ms ASC")
    suspend fun getByCustomerAsc(orgId: String, customerId: String): List<CreditLedgerEntity>

    @Query("SELECT * FROM credit_ledger WHERE org_id = :orgId ORDER BY created_at_ms DESC LIMIT :limit")
    fun observeRecent(orgId: String, limit: Int = 250): Flow<List<CreditLedgerEntity>>

    @Query("SELECT * FROM credit_ledger WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    fun observeAllAsc(orgId: String): Flow<List<CreditLedgerEntity>>

    @Query("SELECT * FROM credit_ledger WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllAsc(orgId: String): List<CreditLedgerEntity>

    @Query("SELECT * FROM credit_ledger WHERE id = :entryId LIMIT 1")
    suspend fun getById(entryId: String): CreditLedgerEntity?

    @Query("SELECT COALESCE(SUM(debit - credit), 0.0) FROM credit_ledger WHERE org_id = :orgId")
    fun observeTotalReceivables(orgId: String): Flow<Double>

    @Query("SELECT customer_id, COALESCE(SUM(debit - credit), 0.0) AS balance FROM credit_ledger WHERE org_id = :orgId GROUP BY customer_id")
    fun observeBalances(orgId: String): Flow<List<CustomerBalanceSummary>>

    @Query("SELECT COALESCE(SUM(debit - credit), 0.0) FROM credit_ledger WHERE org_id = :orgId AND customer_id = :customerId")
    suspend fun getCustomerBalance(orgId: String, customerId: String): Double

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun append(entry: CreditLedgerEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entry: CreditLedgerEntity): Long

    @Query("SELECT * FROM credit_ledger WHERE org_id = :orgId ORDER BY created_at_ms ASC")
    suspend fun getAllForSync(orgId: String): List<CreditLedgerEntity>

    @Query("SELECT * FROM credit_ledger WHERE org_id = :orgId AND created_at_ms >= :sinceMs ORDER BY created_at_ms ASC")
    suspend fun getChangedSince(orgId: String, sinceMs: Long): List<CreditLedgerEntity>

    @Query("SELECT * FROM credit_ledger WHERE org_id = :orgId AND customer_id = :customerId ORDER BY created_at_ms DESC LIMIT :limit")
    suspend fun getRecentByCustomer(orgId: String, customerId: String, limit: Int): List<CreditLedgerEntity>

    @Query("SELECT * FROM credit_ledger WHERE org_id = :orgId AND (bill_sale_id = :saleId OR ref_id = :saleId) ORDER BY created_at_ms ASC")
    suspend fun getByBillSaleOrRef(orgId: String, saleId: String): List<CreditLedgerEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM credit_ledger WHERE id = :id OR idempotency_key = :key)")
    suspend fun existsByIdOrKey(id: String, key: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM credit_ledger WHERE idempotency_key = :key)")
    suspend fun existsByIdempotencyKey(key: String): Boolean

    @Query("SELECT COUNT(*) FROM credit_ledger WHERE org_id = :orgId AND customer_id = :customerId AND entry_type = 'OVERDUE_CHARGE' AND created_at_ms >= :sinceMs")
    suspend fun countOverdueChargesSince(orgId: String, customerId: String, sinceMs: Long): Int
}

@Dao
interface CreditReminderDao {
    @Query("SELECT * FROM credit_reminders WHERE org_id = :orgId ORDER BY scheduled_at_ms DESC")
    fun observeAll(orgId: String): Flow<List<CreditReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(reminder: CreditReminderEntity)

    @Query("SELECT * FROM credit_reminders WHERE id = :reminderId LIMIT 1")
    suspend fun getById(reminderId: String): CreditReminderEntity?

    @Query("UPDATE credit_reminders SET status = :status WHERE id = :reminderId")
    suspend fun updateStatus(reminderId: String, status: String)

    @Query("UPDATE credit_reminders SET status = :status, error_detail = :errorDetail, sent_at_ms = :sentAtMs WHERE id = :reminderId")
    suspend fun updateStatusDetailed(reminderId: String, status: String, errorDetail: String, sentAtMs: Long)

    @Query("SELECT * FROM credit_reminders WHERE org_id = :orgId AND customer_id = :customerId AND status IN ('SENT', 'DELIVERED', 'SHARED') AND created_at_ms >= :sinceMs ORDER BY created_at_ms DESC LIMIT 1")
    suspend fun findRecentSentForCustomer(orgId: String, customerId: String, sinceMs: Long): CreditReminderEntity?
}
