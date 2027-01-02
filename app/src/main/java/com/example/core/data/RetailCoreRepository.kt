package com.example.core.data

import androidx.room.withTransaction
import com.example.core.cloud.CloudSyncBackend
import com.example.core.config.AutomationSettings
import com.example.core.config.FeatureFlags
import com.example.core.config.FeatureKeys
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.BusinessSettingEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.RetailCoreDatabase
import com.example.core.database.SyncQueueEntity
import com.example.core.datastore.AppPreferences
import com.example.core.domain.ValidationGuards
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.PinHasher
import com.example.core.security.RbacPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import org.json.JSONObject
import java.util.UUID

data class BusinessSetupInput(
    val ownerUid: String,
    val businessName: String,
    val businessType: String,
    val branchName: String,
    val branchCode: String,
    val currencyCode: String,
    val taxScheme: String,
    val gstin: String,
    val phone: String,
    val address: String,
    val ownerName: String,
    val ownerPin: String,
    val defaultLanguage: String,
    val enablePinLock: Boolean = true
)

data class SetupResult(
    val org: OrganisationEntity,
    val branch: BranchEntity,
    val ownerEmployee: EmployeeEntity,
    val cloudSynced: Boolean
)

const val LOCAL_ONLY_OWNER_UID = "local_device_owner"

fun isLocalOnlyOwner(ownerUid: String): Boolean = ownerUid == LOCAL_ONLY_OWNER_UID

/**
 * Offline-first repository for NexusPOS.
 * All writes commit atomically to Room SQLite first alongside append-only audit logs.
 * When signed in with Google, records also queue/push to the replaceable cloud backend;
 * in Local-Only mode, all data stays strictly on-device with zero network/cloud calls.
 */
class RetailCoreRepository(
    private val db: RetailCoreDatabase,
    private val cloud: CloudSyncBackend,
    private val prefs: AppPreferences
) {
    val cloudProviderName: String get() = cloud.providerName

    fun observeOrganisation(ownerUid: String): Flow<OrganisationEntity?> =
        db.organisationDao().observeByOwner(ownerUid)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeOrganisations(ownerUid: String): Flow<List<OrganisationEntity>> {
        val ownedFlow = db.organisationDao().observeAllByOwner(ownerUid)
        if (isLocalOnlyOwner(ownerUid)) return ownedFlow
        val activeJoinedFlow = prefs.observeActiveOrgForOwner(ownerUid).flatMapLatest { activeId ->
            if (activeId.isBlank()) flowOf(null) else db.organisationDao().observeById(activeId)
        }
        return combine(ownedFlow, activeJoinedFlow) { owned, active ->
            if (active != null && owned.none { it.id == active.id }) owned + active else owned
        }
    }

    fun observeActiveOrgId(ownerUid: String): Flow<String> =
        prefs.observeActiveOrgForOwner(ownerUid)

    suspend fun switchActiveBusiness(ownerUid: String, orgId: String) {
        val primaryBranch = db.branchDao().getPrimaryBranch(orgId)
        prefs.setActiveOrgForOwner(ownerUid, orgId)
        if (primaryBranch != null) {
            prefs.setActiveOrgAndBranch(orgId, primaryBranch.id)
        }
    }

    suspend fun syncBusinessesFromCloud(ownerUid: String): Result<Int> {
        if (isLocalOnlyOwner(ownerUid)) return Result.success(0)
        return cloud.fetchUserOrganisations(ownerUid).mapCatching { remoteOrgs ->
            val now = System.currentTimeMillis()
            var imported = 0
            for (remote in remoteOrgs) {
                val local = db.organisationDao().getById(remote.id)
                if (local == null) {
                    db.organisationDao().upsert(remote)
                    imported++
                } else if (remote.syncVersion > local.syncVersion) {
                    db.organisationDao().upsert(remote.copy(updatedAtMs = maxOf(remote.updatedAtMs, now)))
                }
            }
            imported
        }
    }

    fun observeBranches(orgId: String): Flow<List<BranchEntity>> =
        db.branchDao().observeByOrg(orgId)

    fun observeEmployees(orgId: String): Flow<List<EmployeeEntity>> =
        db.employeeDao().observeByOrg(orgId)

    fun observeAuditLogs(orgId: String): Flow<List<AuditLogEntity>> =
        db.auditLogDao().observeRecent(orgId)

    fun observePendingSyncCount(orgId: String): Flow<Int> =
        db.syncQueueDao().observePendingCount(orgId)

    fun observeSettings(orgId: String): Flow<List<BusinessSettingEntity>> =
        db.settingDao().observeAll(orgId)

    suspend fun saveFeatureFlags(
        org: OrganisationEntity,
        branchId: String,
        actor: EmployeeEntity,
        flags: FeatureFlags
    ): Result<Unit> = ValidationGuards.runGuarded {
        val role = EmployeeRole.fromRaw(actor.role)
        if (!RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)) {
            error("Only Owner or authorized Manager can change feature modules.")
        }
        val now = System.currentTimeMillis()
        val syncState = if (isLocalOnlyOwner(org.ownerUid)) "LOCAL" else "QUEUED"
        val audit = AuditLogEntity(
            id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            idempotencyKey = ValidationGuards.uniqueAuditKey("FEATURES_UPDATED", org.id, now),
            orgId = org.id,
            branchId = branchId,
            employeeId = actor.id,
            employeeName = actor.displayName,
            action = "FEATURES_UPDATED",
            entityType = "SETTINGS",
            entityId = org.id,
            details = "Active modules: ${flags.activeModuleCount} · Restaurant=${flags.restaurantMode} · Pharmacy=${flags.pharmacyMode}",
            syncState = syncState,
            createdAtMs = now
        )
        db.withTransaction {
            flags.toSettingEntries(org.id, now).forEach { entry ->
                db.settingDao().put(entry)
            }
            if (org.pharmacyMode != flags.pharmacyMode) {
                db.organisationDao().update(org.copy(pharmacyMode = flags.pharmacyMode, updatedAtMs = now))
            }
            db.auditLogDao().append(audit)
        }
        if (!isLocalOnlyOwner(org.ownerUid)) {
            pushOrQueueAudit(audit, org.ownerUid)
        }
    }

    suspend fun saveAutomationSettings(
        org: OrganisationEntity,
        branchId: String,
        actor: EmployeeEntity,
        settings: AutomationSettings
    ): Result<Unit> = ValidationGuards.runGuarded {
        val role = EmployeeRole.fromRaw(actor.role)
        if (!RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)) {
            error("Only Owner or authorized Manager can update payment & overdue automation settings.")
        }
        val now = System.currentTimeMillis()
        val syncState = if (isLocalOnlyOwner(org.ownerUid)) "LOCAL" else "QUEUED"
        val audit = AuditLogEntity(
            id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            idempotencyKey = ValidationGuards.uniqueAuditKey("AUTOMATION_UPDATED", org.id, now),
            orgId = org.id,
            branchId = branchId,
            employeeId = actor.id,
            employeeName = actor.displayName,
            action = "AUTOMATION_UPDATED",
            entityType = "SETTINGS",
            entityId = org.id,
            details = "UPI=${settings.upiVpa.ifBlank { "none" }} · Overdue=${settings.overdueEnabled} (${settings.overdueMode.name}, flat=${settings.overdueFlatFee}, pct=${settings.overduePercentRate}%, grace=${settings.overdueGraceDays}d)",
            syncState = syncState,
            createdAtMs = now
        )
        db.withTransaction {
            settings.toSettingEntries(org.id, now).forEach { entry ->
                db.settingDao().put(entry)
            }
            db.auditLogDao().append(audit)
        }
        if (!isLocalOnlyOwner(org.ownerUid)) {
            pushOrQueueAudit(audit, org.ownerUid)
        }
    }

    suspend fun completeBusinessSetup(input: BusinessSetupInput): Result<SetupResult> {
        return try {
            require(input.businessName.trim().length >= 2) { "Business name must be at least 2 characters" }
            require(input.branchName.trim().length >= 2) { "Branch name must be at least 2 characters" }
            require(ValidationGuards.isValidBranchCode(input.branchCode)) {
                "Branch code must be 2–16 letters, numbers, '-' or '_'"
            }
            require(ValidationGuards.isValidCurrencyCode(input.currencyCode)) {
                "Currency code must be a 3–6 letter ISO code (e.g., INR, USD)"
            }
            require(input.taxScheme.trim().uppercase() in ValidationGuards.VALID_TAX_SCHEMES) {
                "Unsupported tax scheme."
            }
            require(input.defaultLanguage.trim().lowercase() in ValidationGuards.VALID_LANGUAGES) {
                "Unsupported default language."
            }
            require(input.ownerName.trim().length >= 2) { "Owner name must be at least 2 characters" }
            if (input.enablePinLock || input.ownerPin.isNotBlank()) {
                require(input.ownerPin.length in 4..6 && input.ownerPin.all { it.isDigit() }) {
                    "Owner PIN must be 4 to 6 digits"
                }
            }

            val now = System.currentTimeMillis()
            val orgId = "org_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val branchId = "br_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val ownerEmpId = "emp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"

            val hasPin = input.ownerPin.isNotBlank()
            val salt = if (hasPin) PinHasher.generateSaltBase64() else ""
            val pinHash = if (hasPin) PinHasher.hashPin(input.ownerPin, salt) else ""

            val localOnly = isLocalOnlyOwner(input.ownerUid)
            val initialSyncState = if (localOnly) "LOCAL" else "QUEUED"

            val org = OrganisationEntity(
                id = orgId,
                ownerUid = input.ownerUid,
                businessName = input.businessName.trim(),
                businessType = input.businessType,
                currencyCode = input.currencyCode.trim().uppercase(),
                taxScheme = input.taxScheme.trim().uppercase(),
                gstin = input.gstin.trim().uppercase(),
                phone = input.phone.trim(),
                address = input.address.trim(),
                defaultLanguage = input.defaultLanguage.trim().lowercase(),
                syncVersion = 1L,
                syncState = initialSyncState,
                createdAtMs = now,
                updatedAtMs = now
            )

            val branch = BranchEntity(
                id = branchId,
                orgId = orgId,
                branchCode = input.branchCode.trim().uppercase(),
                name = input.branchName.trim(),
                address = input.address.trim(),
                phone = input.phone.trim(),
                active = true,
                syncVersion = 1L,
                syncState = initialSyncState,
                createdAtMs = now,
                updatedAtMs = now
            )

            val owner = EmployeeEntity(
                id = ownerEmpId,
                orgId = orgId,
                branchId = branchId,
                displayName = input.ownerName.trim(),
                role = EmployeeRole.OWNER.name,
                phone = input.phone.trim(),
                pinSalt = salt,
                pinHash = pinHash,
                active = true,
                syncVersion = 1L,
                createdAtMs = now,
                updatedAtMs = now
            )

            val audit = AuditLogEntity(
                id = logId,
                idempotencyKey = "setup_$orgId",
                orgId = orgId,
                branchId = branchId,
                employeeId = ownerEmpId,
                employeeName = owner.displayName,
                action = "BUSINESS_SETUP",
                entityType = "ORGANISATION",
                entityId = orgId,
                details = "Created '${org.businessName}' with primary branch '${branch.name}' (${branch.branchCode})" +
                    if (localOnly) " [local-only]" else "",
                syncState = initialSyncState,
                createdAtMs = now
            )

            db.withTransaction {
                db.organisationDao().upsert(org)
                db.branchDao().upsert(branch)
                db.employeeDao().upsert(owner)
                db.settingDao().put(
                    BusinessSettingEntity(
                        orgId = orgId,
                        settingKey = FeatureKeys.PIN_LOCK_ENABLED,
                        settingValue = input.enablePinLock.toString(),
                        updatedAtMs = now
                    )
                )
                db.auditLogDao().append(audit)
                if (!localOnly) {
                    db.syncQueueDao().enqueue(
                        SyncQueueEntity(
                            id = "sq_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                            idempotencyKey = "org_create_$orgId",
                            orgId = orgId,
                            entityType = "ORGANISATION",
                            entityId = orgId,
                            operation = "CREATE",
                            payloadJson = JSONObject().put("businessName", org.businessName).toString(),
                            status = "PENDING",
                            createdAtMs = now
                        )
                    )
                }
            }

            prefs.setActiveOrgForOwner(input.ownerUid, orgId)
            prefs.setActiveOrgAndBranch(orgId, branchId)

            val synced = if (localOnly) false else attemptSyncSetup(org, branch, audit, input.ownerUid)
            Result.success(SetupResult(org, branch, owner, synced))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun attemptSyncSetup(
        org: OrganisationEntity,
        branch: BranchEntity,
        audit: AuditLogEntity,
        ownerUid: String
    ): Boolean {
        val orgResult = cloud.upsertOrganisation(org, ownerUid)
        if (orgResult.isFailure) return false

        val linkResult = cloud.upsertUserOrgLink(ownerUid, org.id, EmployeeRole.OWNER.name)
        val branchResult = cloud.upsertBranch(branch, ownerUid)
        val auditResult = cloud.pushAuditLog(audit, ownerUid)

        val now = System.currentTimeMillis()
        if (orgResult.isSuccess && linkResult.isSuccess && branchResult.isSuccess) {
            db.organisationDao().markSyncState(org.id, "SYNCED", now)
            db.branchDao().markSyncState(branch.id, "SYNCED")
            if (auditResult.isSuccess) db.auditLogDao().markSyncState(audit.id, "SYNCED")
            val pending = db.syncQueueDao().getPendingBatch(org.id, 10)
            pending.filter { it.entityId == org.id }.forEach {
                db.syncQueueDao().updateStatus(it.id, "SYNCED", it.retryCount, "", 0L)
            }
            prefs.setLastSyncedAt(now)
            return true
        }
        return false
    }

    suspend fun verifyEmployeePin(employee: EmployeeEntity, pin: String): Boolean {
        if (!employee.active) return false
        if (employee.pinSalt.isBlank() || employee.pinHash.isBlank()) return false
        return PinHasher.verifyPin(pin, employee.pinSalt, employee.pinHash)
    }

    suspend fun updateEmployeePin(
        org: OrganisationEntity,
        branchId: String,
        targetEmployee: EmployeeEntity,
        actor: EmployeeEntity,
        newPin: String
    ): Result<EmployeeEntity> {
        return try {
            require(newPin.length in 4..6 && newPin.all { it.isDigit() }) {
                "PIN must be 4 to 6 digits."
            }
            val now = System.currentTimeMillis()
            val salt = PinHasher.generateSaltBase64()
            val hash = PinHasher.hashPin(newPin, salt)
            val updated = targetEmployee.copy(
                pinSalt = salt,
                pinHash = hash,
                syncVersion = targetEmployee.syncVersion + 1L,
                updatedAtMs = now
            )
            val syncState = if (isLocalOnlyOwner(org.ownerUid)) "LOCAL" else "QUEUED"
            val audit = AuditLogEntity(
                id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                idempotencyKey = ValidationGuards.uniqueAuditKey("pin_update", targetEmployee.id, now),
                orgId = org.id,
                branchId = branchId,
                employeeId = actor.id,
                employeeName = actor.displayName,
                action = "STAFF_PIN_UPDATED",
                entityType = "EMPLOYEE",
                entityId = targetEmployee.id,
                details = "Updated app lock PIN for ${targetEmployee.displayName}",
                syncState = syncState,
                createdAtMs = now
            )
            db.withTransaction {
                db.employeeDao().upsert(updated)
                db.auditLogDao().append(audit)
            }
            if (!isLocalOnlyOwner(org.ownerUid)) {
                pushOrQueueAudit(audit, org.ownerUid)
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logAuditEvent(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        action: String,
        entityType: String,
        entityId: String = "",
        details: String
    ) {
        val now = System.currentTimeMillis()
        val id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val entry = AuditLogEntity(
            id = id,
            idempotencyKey = ValidationGuards.uniqueAuditKey(action, entityId, now),
            orgId = orgId,
            branchId = branchId,
            employeeId = actor.id,
            employeeName = actor.displayName,
            action = action,
            entityType = entityType,
            entityId = entityId,
            details = details,
            syncState = "QUEUED",
            createdAtMs = now
        )
        db.auditLogDao().append(entry)
        val org = db.organisationDao().getById(orgId) ?: return
        if (isLocalOnlyOwner(org.ownerUid)) {
            db.auditLogDao().markSyncState(entry.id, "LOCAL")
            return
        }
        pushOrQueueAudit(entry, org.ownerUid)
    }

    private suspend fun pushOrQueueAudit(entry: AuditLogEntity, ownerUid: String) {
        val pushed = cloud.pushAuditLog(entry, ownerUid)
        if (pushed.isSuccess) {
            db.auditLogDao().markSyncState(entry.id, "SYNCED")
        } else {
            db.syncQueueDao().enqueue(
                SyncQueueEntity(
                    id = "sq_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    idempotencyKey = entry.idempotencyKey,
                    orgId = entry.orgId,
                    entityType = "AUDIT_LOG",
                    entityId = entry.id,
                    operation = "CREATE",
                    payloadJson = JSONObject().put("action", entry.action).put("details", entry.details).toString(),
                    status = "PENDING",
                    lastError = pushed.exceptionOrNull()?.message ?: "Offline",
                    createdAtMs = entry.createdAtMs
                )
            )
        }
    }

    suspend fun updateBusinessSettings(
        org: OrganisationEntity,
        actor: EmployeeEntity,
        branchId: String,
        businessName: String,
        gstin: String,
        phone: String,
        address: String,
        taxScheme: String,
        currencyCode: String,
        pharmacyMode: Boolean,
        languageCode: String,
        businessType: String = org.businessType
    ): Result<OrganisationEntity> {
        return try {
            val role = EmployeeRole.fromRaw(actor.role)
            check(RbacPolicy.hasPermission(role, Permission.MANAGE_SETTINGS)) {
                "Only Owner/Admin can change business settings."
            }
            require(businessName.trim().length >= 2) { "Business name is required." }
            val cleanCurrency = currencyCode.trim().uppercase()
            val cleanTax = taxScheme.trim().uppercase()
            val cleanLang = languageCode.trim().lowercase()
            require(ValidationGuards.isValidCurrencyCode(cleanCurrency)) {
                "Currency code must be a 3–6 letter ISO code (e.g., INR, USD)."
            }
            require(cleanTax in ValidationGuards.VALID_TAX_SCHEMES) {
                "Unsupported tax scheme."
            }
            require(cleanLang in ValidationGuards.VALID_LANGUAGES) {
                "Unsupported language code."
            }

            val localOnly = isLocalOnlyOwner(org.ownerUid)
            val now = System.currentTimeMillis()
            val updated = org.copy(
                businessName = businessName.trim(),
                businessType = businessType.trim().uppercase().ifBlank { org.businessType },
                gstin = gstin.trim().uppercase(),
                phone = phone.trim(),
                address = address.trim(),
                taxScheme = cleanTax,
                currencyCode = cleanCurrency,
                pharmacyMode = pharmacyMode,
                defaultLanguage = cleanLang,
                syncVersion = org.syncVersion + 1L,
                syncState = if (localOnly) "LOCAL" else "QUEUED",
                updatedAtMs = now
            )

            val audit = AuditLogEntity(
                id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                idempotencyKey = ValidationGuards.uniqueAuditKey("SETTINGS_UPDATED", org.id, now),
                orgId = org.id,
                branchId = branchId,
                employeeId = actor.id,
                employeeName = actor.displayName,
                action = "SETTINGS_UPDATED",
                entityType = "ORGANISATION",
                entityId = org.id,
                details = "Updated store settings (tax=$taxScheme, currency=$currencyCode, lang=$languageCode, pharmacy=$pharmacyMode)",
                syncState = if (localOnly) "LOCAL" else "QUEUED",
                createdAtMs = now
            )

            db.withTransaction {
                db.organisationDao().update(updated)
                db.auditLogDao().append(audit)
            }

            if (!localOnly) {
                pushOrQueueAudit(audit, org.ownerUid)
                val cloudResult = cloud.updateOrganisation(updated, org.ownerUid)
                if (cloudResult.isSuccess) {
                    db.organisationDao().markSyncState(updated.id, "SYNCED", now)
                    prefs.setLastSyncedAt(now)
                }
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes a business (local Room data + cloud Firestore docs if synced).
     * Never signs out the user account; automatically selects the next remaining business if any.
     * Returns the ID of the next active business (or empty string if none remain).
     */
    suspend fun deleteBusiness(
        org: OrganisationEntity,
        actor: EmployeeEntity
    ): Result<String> {
        return try {
            val role = EmployeeRole.fromRaw(actor.role)
            check(role == EmployeeRole.OWNER) {
                "Only the Business Owner can delete a business."
            }
            val orgId = org.id
            val ownerUid = org.ownerUid
            val localOnly = isLocalOnlyOwner(ownerUid)

            // Best-effort cloud delete first when online/signed-in so errors surface clearly before wiping local copy
            if (!localOnly) {
                val cloudRes = cloud.deleteOrganisation(orgId, ownerUid)
                if (cloudRes.isFailure) {
                    val msg = cloudRes.exceptionOrNull()?.message.orEmpty()
                    // Continue only if doc is already missing or offline? Surface clear error to user!
                    if (msg.contains("PERMISSION_DENIED", ignoreCase = true) ||
                        msg.contains("Owner", ignoreCase = true)
                    ) {
                        return Result.failure(cloudRes.exceptionOrNull() ?: IllegalStateException("Cloud delete denied."))
                    }
                }
            }

            db.withTransaction {
                val sql = db.openHelper.writableDatabase
                val arg = arrayOf(orgId)
                // Child tables without direct org_id column
                sql.execSQL("DELETE FROM purchase_order_items WHERE po_id IN (SELECT id FROM purchase_orders WHERE org_id = ?)", arg)
                sql.execSQL("DELETE FROM sale_items WHERE sale_id IN (SELECT id FROM sales WHERE org_id = ?)", arg)
                sql.execSQL("DELETE FROM kot_items WHERE kot_id IN (SELECT id FROM kot_tickets WHERE org_id = ?)", arg)
                sql.execSQL("DELETE FROM modifier_options WHERE group_id IN (SELECT id FROM modifier_groups WHERE org_id = ?)", arg)

                val orgScopedTables = listOf(
                    "purchase_orders", "supplier_ledger", "suppliers",
                    "product_uom_conversions", "product_variants", "price_history", "stock_movements", "product_meta", "products",
                    "pricing_rules", "record_activities",
                    "categories", "brands",
                    "credit_reminders", "credit_ledger", "customers",
                    "sale_payments", "sales", "held_bills",
                    "loyalty_ledger", "loyalty_cards", "loyalty_rewards", "loyalty_config",
                    "expenses", "cash_drawer_sessions",
                    "branch_transfers", "backup_records", "sync_conflicts", "pharmacy_dispense_logs",
                    "kot_tickets", "dining_orders", "restaurant_tables", "modifier_groups",
                    "settings", "sync_queue", "audit_logs", "employees", "branches"
                )
                orgScopedTables.forEach { table ->
                    sql.execSQL("DELETE FROM `$table` WHERE org_id = ?", arg)
                }
                db.organisationDao().deleteById(orgId)
            }

            prefs.clearProductDraft(orgId)
            prefs.clearCustomerDraft(orgId)

            val remaining = db.organisationDao().getAllByOwner(ownerUid)
            val nextOrg = remaining.firstOrNull()
            if (nextOrg != null) {
                val nextBranch = db.branchDao().getPrimaryBranch(nextOrg.id)
                prefs.setActiveOrgForOwner(ownerUid, nextOrg.id)
                prefs.setActiveOrgAndBranch(nextOrg.id, nextBranch?.id.orEmpty())
                if (!localOnly) {
                    cloud.upsertUserOrgLink(ownerUid, nextOrg.id, EmployeeRole.OWNER.name)
                }
                Result.success(nextOrg.id)
            } else {
                prefs.setActiveOrgForOwner(ownerUid, "")
                prefs.setActiveOrgAndBranch("", "")
                Result.success("")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addEmployee(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        displayName: String,
        role: EmployeeRole,
        phone: String,
        pin: String
    ): Result<EmployeeEntity> {
        return try {
            val actorRole = EmployeeRole.fromRaw(actor.role)
            check(RbacPolicy.hasPermission(actorRole, Permission.MANAGE_STAFF_AND_ROLES)) {
                "Only Owner/Admin can add employees."
            }
            require(displayName.trim().length >= 2) { "Employee name must be at least 2 characters." }
            require(pin.length in 4..6 && pin.all { it.isDigit() }) { "PIN must be 4–6 digits." }

            val now = System.currentTimeMillis()
            val salt = PinHasher.generateSaltBase64()
            val hash = PinHasher.hashPin(pin, salt)
            val emp = EmployeeEntity(
                id = "emp_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                orgId = orgId,
                branchId = branchId,
                displayName = displayName.trim(),
                role = role.name,
                phone = phone.trim(),
                pinSalt = salt,
                pinHash = hash,
                active = true,
                syncVersion = 1L,
                createdAtMs = now,
                updatedAtMs = now
            )
            db.employeeDao().upsert(emp)
            logAuditEvent(
                orgId = orgId,
                branchId = branchId,
                actor = actor,
                action = "EMPLOYEE_ADDED",
                entityType = "EMPLOYEE",
                entityId = emp.id,
                details = "Added ${emp.displayName} with role ${role.label}"
            )
            Result.success(emp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleEmployeeActive(
        orgId: String,
        branchId: String,
        actor: EmployeeEntity,
        target: EmployeeEntity,
        active: Boolean
    ): Result<Unit> {
        return try {
            val actorRole = EmployeeRole.fromRaw(actor.role)
            check(RbacPolicy.hasPermission(actorRole, Permission.MANAGE_STAFF_AND_ROLES)) {
                "Permission denied."
            }
            check(target.role != EmployeeRole.OWNER.name) {
                "Cannot deactivate the Owner account."
            }
            db.employeeDao().setActive(target.id, active, System.currentTimeMillis())
            logAuditEvent(
                orgId = orgId,
                branchId = branchId,
                actor = actor,
                action = if (active) "EMPLOYEE_ENABLED" else "EMPLOYEE_DISABLED",
                entityType = "EMPLOYEE",
                entityId = target.id,
                details = "${if (active) "Enabled" else "Disabled"} staff account '${target.displayName}'"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun retryPendingSync(orgId: String, actor: EmployeeEntity, branchId: String): Result<Int> {
        return try {
            val org = db.organisationDao().getById(orgId) ?: return Result.success(0)
            if (isLocalOnlyOwner(org.ownerUid)) return Result.success(0)
            var syncedCount = 0
            if (org.syncState != "SYNCED") {
                val res = cloud.upsertOrganisation(org, org.ownerUid)
                if (res.isSuccess) {
                    db.organisationDao().markSyncState(org.id, "SYNCED", System.currentTimeMillis())
                    cloud.upsertUserOrgLink(org.ownerUid, org.id, EmployeeRole.OWNER.name)
                    syncedCount++
                }
            }
            val primaryBranch = db.branchDao().getPrimaryBranch(orgId)
            if (primaryBranch != null && primaryBranch.syncState != "SYNCED") {
                val res = cloud.upsertBranch(primaryBranch, org.ownerUid)
                if (res.isSuccess) {
                    db.branchDao().markSyncState(primaryBranch.id, "SYNCED")
                    syncedCount++
                }
            }
            val now = System.currentTimeMillis()
            val pending = db.syncQueueDao().getReadyPendingBatch(orgId, now, 50)
            pending.forEach { item ->
                when (item.entityType) {
                    "ORGANISATION" -> {
                        if (db.organisationDao().getById(item.entityId)?.syncState == "SYNCED") {
                            db.syncQueueDao().updateStatus(item.id, "SYNCED", item.retryCount, "", 0L)
                        }
                    }
                    "AUDIT_LOG" -> {
                        val logEntry = db.auditLogDao().getById(item.entityId)
                        if (logEntry == null) {
                            db.syncQueueDao().updateStatus(item.id, "SYNCED", item.retryCount, "", 0L)
                        } else {
                            val pushed = cloud.pushAuditLog(logEntry, org.ownerUid)
                            if (pushed.isSuccess) {
                                db.auditLogDao().markSyncState(logEntry.id, "SYNCED")
                                db.syncQueueDao().updateStatus(item.id, "SYNCED", item.retryCount, "", 0L)
                                syncedCount++
                            } else {
                                val nextRetry = item.retryCount + 1
                                val backoffAt = now + OperationsRepository.computeBackoffMs(nextRetry)
                                db.syncQueueDao().updateStatus(
                                    item.id,
                                    "FAILED",
                                    nextRetry,
                                    (pushed.exceptionOrNull()?.message ?: "Sync failed").take(240),
                                    backoffAt
                                )
                            }
                        }
                    }
                }
            }
            if (syncedCount > 0) {
                prefs.setLastSyncedAt(now)
                logAuditEvent(
                    orgId = orgId,
                    branchId = branchId,
                    actor = actor,
                    action = "MANUAL_SYNC",
                    entityType = "SYNC",
                    details = "Synced $syncedCount record(s) to ${cloud.providerName}"
                )
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
