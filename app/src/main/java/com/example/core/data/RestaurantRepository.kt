package com.example.core.data

import androidx.compose.runtime.Immutable
import androidx.room.withTransaction
import com.example.core.database.DiningOrderEntity
import com.example.core.database.KotItemEntity
import com.example.core.database.KotTicketEntity
import com.example.core.database.ModifierGroupEntity
import com.example.core.database.ModifierOptionEntity
import com.example.core.database.ProductMetaEntity
import com.example.core.database.RestaurantTableEntity
import com.example.core.database.RetailCoreDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import com.example.core.domain.ValidationGuards
import com.example.core.util.NexusFormatters
import java.util.Date
import java.util.Locale
import java.util.UUID

@Immutable
data class DiningOrderLine(
    val id: String = UUID.randomUUID().toString(),
    val productId: String,
    val productName: String,
    val unitPrice: Double,
    val qty: Double,
    val sentToKitchenQty: Double = 0.0,
    val taxRatePercent: Double = 0.0,
    val modifiersSummary: String = "",
    val modifierDelta: Double = 0.0,
    val kitchenNote: String = "",
    val station: String = "KITCHEN",
    val dietaryTag: String = "NONE"
) {
    val effectiveUnitPrice: Double get() = unitPrice + modifierDelta
    val lineSubtotal: Double get() = effectiveUnitPrice * qty
    val pendingKotQty: Double get() = (qty - sentToKitchenQty).coerceAtLeast(0.0)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("productId", productId)
        put("productName", productName)
        put("unitPrice", unitPrice)
        put("qty", qty)
        put("sentToKitchenQty", sentToKitchenQty)
        put("taxRatePercent", taxRatePercent)
        put("modifiersSummary", modifiersSummary)
        put("modifierDelta", modifierDelta)
        put("kitchenNote", kitchenNote)
        put("station", station)
        put("dietaryTag", dietaryTag)
    }

    companion object {
        private fun safeFinite(raw: Double, fallback: Double = 0.0): Double =
            if (raw.isFinite()) raw else fallback

        fun fromJson(obj: JSONObject): DiningOrderLine = DiningOrderLine(
            id = obj.optString("id", UUID.randomUUID().toString()),
            productId = obj.optString("productId"),
            productName = obj.optString("productName"),
            unitPrice = safeFinite(obj.optDouble("unitPrice", 0.0)).coerceAtLeast(0.0),
            qty = safeFinite(obj.optDouble("qty", 1.0), 1.0).coerceAtLeast(0.0),
            sentToKitchenQty = safeFinite(obj.optDouble("sentToKitchenQty", 0.0)).coerceAtLeast(0.0),
            taxRatePercent = safeFinite(obj.optDouble("taxRatePercent", 0.0)).coerceIn(0.0, 100.0),
            modifiersSummary = obj.optString("modifiersSummary"),
            modifierDelta = safeFinite(obj.optDouble("modifierDelta", 0.0)).coerceAtLeast(0.0),
            kitchenNote = obj.optString("kitchenNote"),
            station = obj.optString("station", "KITCHEN"),
            dietaryTag = obj.optString("dietaryTag", "NONE")
        )

        fun encodeList(lines: List<DiningOrderLine>): String {
            val arr = JSONArray()
            lines.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun decodeList(raw: String): List<DiningOrderLine> = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let(::fromJson)?.takeIf { it.productId.isNotBlank() && it.qty > 0.0 }
            }
        }.getOrDefault(emptyList())
    }
}

class RestaurantRepository(private val db: RetailCoreDatabase) {
    private val tableDao = db.restaurantTableDao()
    private val orderDao = db.diningOrderDao()
    private val kotDao = db.kotDao()
    private val modifierDao = db.modifierDao()

    fun observeTables(orgId: String, branchId: String): Flow<List<RestaurantTableEntity>> =
        tableDao.observeByBranch(orgId, branchId)

    fun observeActiveOrders(orgId: String): Flow<List<DiningOrderEntity>> =
        orderDao.observeActive(orgId)

    fun observeRecentOrders(orgId: String): Flow<List<DiningOrderEntity>> =
        orderDao.observeRecent(orgId)

    fun observeActiveKotTickets(orgId: String): Flow<List<KotTicketEntity>> =
        kotDao.observeActiveTickets(orgId)

    fun observeActiveKotItems(orgId: String): Flow<List<KotItemEntity>> =
        kotDao.observeActiveItems(orgId)

    fun observeModifierGroups(orgId: String): Flow<List<ModifierGroupEntity>> =
        modifierDao.observeGroups(orgId)

    fun observeModifierOptions(orgId: String): Flow<List<ModifierOptionEntity>> =
        modifierDao.observeAllOptions(orgId)

    fun observeProductMeta(orgId: String): Flow<List<ProductMetaEntity>> =
        modifierDao.observeProductMeta(orgId)

    suspend fun ensureStarterTablesIfEmpty(orgId: String, branchId: String) {
        if (tableDao.countByBranch(orgId, branchId) > 0) return
        val now = System.currentTimeMillis()
        val starters = listOf(
            RestaurantTableEntity(UUID.randomUUID().toString(), orgId, branchId, "Main Hall", "T1", 2, sortOrder = 1, createdAtMs = now, updatedAtMs = now),
            RestaurantTableEntity(UUID.randomUUID().toString(), orgId, branchId, "Main Hall", "T2", 4, sortOrder = 2, createdAtMs = now, updatedAtMs = now),
            RestaurantTableEntity(UUID.randomUUID().toString(), orgId, branchId, "Main Hall", "T3", 4, sortOrder = 3, createdAtMs = now, updatedAtMs = now),
            RestaurantTableEntity(UUID.randomUUID().toString(), orgId, branchId, "Main Hall", "T4", 6, sortOrder = 4, createdAtMs = now, updatedAtMs = now),
            RestaurantTableEntity(UUID.randomUUID().toString(), orgId, branchId, "Patio", "P1", 4, sortOrder = 5, createdAtMs = now, updatedAtMs = now),
            RestaurantTableEntity(UUID.randomUUID().toString(), orgId, branchId, "Patio", "P2", 2, sortOrder = 6, createdAtMs = now, updatedAtMs = now)
        )
        tableDao.upsertAll(starters)
    }

    suspend fun saveTable(
        orgId: String,
        branchId: String,
        label: String,
        zone: String,
        capacity: Int,
        existingId: String? = null
    ): Result<RestaurantTableEntity> = ValidationGuards.runGuarded {
        require(label.isNotBlank()) { "Table label is required." }
        require(capacity in 1..40) { "Capacity must be between 1 and 40." }
        val now = System.currentTimeMillis()
        val existing = existingId?.let { tableDao.getById(it) }
        if (existing != null) {
            ValidationGuards.requireSameOrg(existing.orgId, orgId, "Table")
        }
        val entity = existing?.copy(
            label = label.trim().uppercase(Locale.getDefault()),
            zone = zone.trim().ifBlank { "Main Hall" },
            capacity = capacity,
            updatedAtMs = now
        ) ?: RestaurantTableEntity(
            id = UUID.randomUUID().toString(),
            orgId = orgId,
            branchId = branchId,
            zone = zone.trim().ifBlank { "Main Hall" },
            label = label.trim().uppercase(Locale.getDefault()),
            capacity = capacity,
            sortOrder = tableDao.countByBranch(orgId, branchId) + 1,
            createdAtMs = now,
            updatedAtMs = now
        )
        tableDao.upsert(entity)
        entity
    }

    suspend fun setTableReserved(tableId: String, reserved: Boolean, expectedOrgId: String? = null) {
        val t = tableDao.getById(tableId) ?: return
        if (!expectedOrgId.isNullOrBlank()) {
            ValidationGuards.requireSameOrg(t.orgId, expectedOrgId, "Table")
        }
        if (t.status == "OCCUPIED" || t.status == "BILLED") return
        val now = System.currentTimeMillis()
        tableDao.updateOccupancy(
            id = tableId,
            status = if (reserved) "RESERVED" else "AVAILABLE",
            orderId = "",
            guestCount = 0,
            occupiedAtMs = 0L,
            updatedAtMs = now
        )
    }

    suspend fun deleteTable(tableId: String, expectedOrgId: String? = null): Result<Unit> = ValidationGuards.runGuarded {
        val t = tableDao.getById(tableId) ?: error("Table not found.")
        if (!expectedOrgId.isNullOrBlank()) {
            ValidationGuards.requireSameOrg(t.orgId, expectedOrgId, "Table")
        }
        require(t.status == "AVAILABLE" || t.status == "RESERVED") {
            "Settle or transfer the active order before removing ${t.label}."
        }
        tableDao.deleteById(tableId)
    }

    suspend fun openOrGetOrderForTable(
        orgId: String,
        branchId: String,
        tableId: String,
        guestCount: Int,
        cashierName: String
    ): Result<DiningOrderEntity> = ValidationGuards.runGuarded {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val table = tableDao.getById(tableId) ?: error("Table not found.")
            ValidationGuards.requireSameOrg(table.orgId, orgId, "Table")
            if (table.activeOrderId.isNotBlank()) {
                orderDao.getById(table.activeOrderId)?.let { return@withTransaction it }
            }
            val datePrefix = NexusFormatters.formatOrderDatePrefix(now)
            val orderNo = nextOrderNumber(orgId, datePrefix)
            val order = DiningOrderEntity(
                id = UUID.randomUUID().toString(),
                orgId = orgId,
                branchId = branchId,
                orderNo = orderNo,
                orderType = "DINE_IN",
                tableId = table.id,
                tableLabel = table.label,
                guestCount = guestCount.coerceIn(1, 40),
                cashierName = cashierName,
                createdAtMs = now,
                updatedAtMs = now
            )
            orderDao.upsert(order)
            tableDao.updateOccupancy(
                id = table.id,
                status = "OCCUPIED",
                orderId = order.id,
                guestCount = order.guestCount,
                occupiedAtMs = now,
                updatedAtMs = now
            )
            order
        }
    }

    /**
     * Dispatches only newly added (delta) items as fresh Kitchen Order Tickets grouped by station.
     */
    suspend fun dispatchKotForOrder(
        orgId: String,
        branchId: String,
        orderId: String?,
        orderType: String,
        tableId: String,
        tableLabel: String,
        guestCount: Int,
        waiterName: String,
        lines: List<DiningOrderLine>,
        serviceChargePercent: Double = 0.0,
        tipAmount: Double = 0.0,
        notes: String = ""
    ): Result<List<KotTicketEntity>> = ValidationGuards.runGuarded {
        require(lines.isNotEmpty()) { "Add at least one item before sending KOT." }
        ValidationGuards.requireFiniteNonNegative(serviceChargePercent, "Service charge")
        ValidationGuards.requireFiniteNonNegative(tipAmount, "Tip amount")
        lines.forEach {
            ValidationGuards.requireFinitePositive(it.qty, "Quantity for ${it.productName}")
            ValidationGuards.requireFiniteNonNegative(it.unitPrice, "Price for ${it.productName}")
            ValidationGuards.requireFiniteNonNegative(it.modifierDelta, "Modifier price for ${it.productName}")
        }
        val deltaLines = lines.filter { it.pendingKotQty > 0.0001 }
        require(deltaLines.isNotEmpty()) { "All items are already sent to the kitchen." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val datePrefix = NexusFormatters.formatOrderDatePrefix(now)
            val resolvedOrder = if (!orderId.isNullOrBlank()) {
                orderDao.getById(orderId)?.also {
                    ValidationGuards.requireSameOrg(it.orgId, orgId, "Dining order")
                }
            } else null

            val effectiveOrderId = resolvedOrder?.id ?: UUID.randomUUID().toString()
            val effectiveOrderNo = resolvedOrder?.orderNo ?: nextOrderNumber(orgId, datePrefix)

            val updatedLines = lines.map { line ->
                if (line.pendingKotQty > 0.0001) line.copy(sentToKitchenQty = line.qty) else line
            }
            val subtotal = round2(updatedLines.sumOf { it.lineSubtotal })
            val tax = round2(updatedLines.sumOf { it.lineSubtotal * (it.taxRatePercent / 100.0) })
            val serviceAmt = if (serviceChargePercent > 0.0) round2(subtotal * (serviceChargePercent / 100.0)) else 0.0
            val grand = round2(subtotal + tax + serviceAmt + tipAmount.coerceAtLeast(0.0))

            val savedOrder = (resolvedOrder ?: DiningOrderEntity(
                id = effectiveOrderId,
                orgId = orgId,
                branchId = branchId,
                orderNo = effectiveOrderNo,
                orderType = orderType,
                tableId = tableId,
                tableLabel = tableLabel,
                guestCount = guestCount.coerceAtLeast(1),
                cashierName = waiterName,
                createdAtMs = now,
                updatedAtMs = now
            )).copy(
                orderType = orderType,
                tableId = tableId,
                tableLabel = tableLabel,
                guestCount = guestCount.coerceAtLeast(1),
                itemsJson = DiningOrderLine.encodeList(updatedLines),
                subtotal = subtotal,
                serviceChargePercent = serviceChargePercent.coerceAtLeast(0.0),
                serviceChargeAmount = serviceAmt,
                tipAmount = tipAmount.coerceAtLeast(0.0),
                taxAmount = tax,
                grandTotal = grand,
                notes = notes,
                status = "OPEN",
                updatedAtMs = now
            )
            orderDao.upsert(savedOrder)

            if (tableId.isNotBlank()) {
                val t = tableDao.getById(tableId)
                if (t != null) {
                    ValidationGuards.requireSameOrg(t.orgId, orgId, "Table")
                    tableDao.updateOccupancy(
                        id = tableId,
                        status = "OCCUPIED",
                        orderId = savedOrder.id,
                        guestCount = savedOrder.guestCount,
                        occupiedAtMs = if (t.occupiedAtMs > 0L) t.occupiedAtMs else now,
                        updatedAtMs = now
                    )
                }
            }

            val groupedByStation = deltaLines.groupBy { it.station.ifBlank { "KITCHEN" } }
            val createdTickets = mutableListOf<KotTicketEntity>()
            val kotPrefix = "KOT-$datePrefix-"
            var baseSeq = extractMaxSequence(kotDao.getKotNumbersWithPrefix(orgId, kotPrefix), kotPrefix)
            for ((station, stationLines) in groupedByStation) {
                baseSeq += 1
                val kotNo = "$kotPrefix${baseSeq.toString().padStart(3, '0')}"
                val ticketId = UUID.randomUUID().toString()
                val ticket = KotTicketEntity(
                    id = ticketId,
                    orgId = orgId,
                    branchId = branchId,
                    diningOrderId = savedOrder.id,
                    kotNo = kotNo,
                    orderType = orderType,
                    tableLabel = tableLabel.ifBlank { orderType.replace('_', ' ') },
                    station = station,
                    status = "NEW",
                    waiterName = waiterName,
                    createdAtMs = now,
                    updatedAtMs = now
                )
                val items = stationLines.map { line ->
                    KotItemEntity(
                        id = UUID.randomUUID().toString(),
                        kotId = ticketId,
                        productId = line.productId,
                        productName = line.productName,
                        qty = line.pendingKotQty,
                        modifiersSummary = line.modifiersSummary,
                        kitchenNote = line.kitchenNote,
                        station = station,
                        status = "NEW"
                    )
                }
                kotDao.upsertTicket(ticket)
                kotDao.upsertItems(items)
                createdTickets.add(ticket)
            }
            createdTickets
        }
    }

    suspend fun advanceKotStatus(ticketId: String, nextStatus: String, voidReason: String = "") {
        kotDao.updateTicketStatus(ticketId, nextStatus, voidReason, System.currentTimeMillis())
    }

    suspend fun transferTable(fromTableId: String, toTableId: String): Result<Unit> = ValidationGuards.runGuarded {
        require(fromTableId != toTableId) { "Pick a different destination table." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val from = tableDao.getById(fromTableId) ?: error("Source table not found.")
            val to = tableDao.getById(toTableId) ?: error("Target table not found.")
            ValidationGuards.requireSameOrg(to.orgId, from.orgId, "Target table")
            require(from.activeOrderId.isNotBlank()) { "${from.label} has no active order." }
            require(to.activeOrderId.isBlank() && to.status == "AVAILABLE") {
                "${to.label} must be available for transfer."
            }
            orderDao.updateTableLink(from.activeOrderId, to.id, to.label, now)
            tableDao.updateOccupancy(to.id, from.status, from.activeOrderId, from.guestCount, from.occupiedAtMs, now)
            tableDao.updateOccupancy(from.id, "AVAILABLE", "", 0, 0L, now)
        }
    }

    suspend fun mergeTables(sourceTableId: String, targetTableId: String): Result<Unit> = ValidationGuards.runGuarded {
        require(sourceTableId != targetTableId) { "Pick a different table to merge." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val source = tableDao.getById(sourceTableId) ?: error("Source table not found.")
            val target = tableDao.getById(targetTableId) ?: error("Target table not found.")
            ValidationGuards.requireSameOrg(target.orgId, source.orgId, "Target table")
            require(source.activeOrderId.isNotBlank() && target.activeOrderId.isNotBlank()) {
                "Both tables must have open orders to merge."
            }
            val srcOrder = orderDao.getById(source.activeOrderId) ?: error("Source order missing.")
            val tgtOrder = orderDao.getById(target.activeOrderId) ?: error("Target order missing.")
            ValidationGuards.requireSameOrg(srcOrder.orgId, source.orgId, "Source order")
            ValidationGuards.requireSameOrg(tgtOrder.orgId, target.orgId, "Target order")
            val combined = DiningOrderLine.decodeList(tgtOrder.itemsJson) + DiningOrderLine.decodeList(srcOrder.itemsJson)
            val subtotal = round2(combined.sumOf { it.lineSubtotal })
            val tax = round2(combined.sumOf { it.lineSubtotal * (it.taxRatePercent / 100.0) })
            val sChg = round2(subtotal * (tgtOrder.serviceChargePercent / 100.0))
            val grand = round2(subtotal + tax + sChg + tgtOrder.tipAmount)
            orderDao.upsert(
                tgtOrder.copy(
                    guestCount = tgtOrder.guestCount + srcOrder.guestCount,
                    itemsJson = DiningOrderLine.encodeList(combined),
                    subtotal = subtotal,
                    taxAmount = tax,
                    serviceChargeAmount = sChg,
                    grandTotal = grand,
                    updatedAtMs = now
                )
            )
            orderDao.updateStatus(srcOrder.id, "CANCELLED", "", now)
            tableDao.updateOccupancy(target.id, "OCCUPIED", tgtOrder.id, tgtOrder.guestCount + srcOrder.guestCount, target.occupiedAtMs, now)
            tableDao.updateOccupancy(source.id, "AVAILABLE", "", 0, 0L, now)
        }
    }

    suspend fun markOrderSettled(orderId: String, saleId: String = "") {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val order = orderDao.getById(orderId) ?: return@withTransaction
            orderDao.updateStatus(orderId, "SETTLED", saleId, now)
            if (order.tableId.isNotBlank()) {
                tableDao.updateOccupancy(order.tableId, "AVAILABLE", "", 0, 0L, now)
            }
        }
    }

    suspend fun saveModifierGroupWithOption(
        orgId: String,
        groupName: String,
        selectionType: String,
        required: Boolean,
        optionName: String,
        priceDelta: Double,
        dietaryTag: String = "NONE",
        existingGroupId: String? = null
    ): Result<Unit> = ValidationGuards.runGuarded {
        require(groupName.isNotBlank()) { "Group name is required." }
        require(optionName.isNotBlank()) { "Option name is required." }
        ValidationGuards.requireFiniteNonNegative(priceDelta, "Modifier price")
        val now = System.currentTimeMillis()
        val groupId = existingGroupId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        if (existingGroupId.isNullOrBlank()) {
            modifierDao.upsertGroup(
                ModifierGroupEntity(
                    id = groupId,
                    orgId = orgId,
                    name = groupName.trim(),
                    selectionType = selectionType,
                    required = required,
                    createdAtMs = now
                )
            )
        } else {
            val existingGroup = modifierDao.getGroupById(groupId) ?: error("Modifier group not found.")
            ValidationGuards.requireSameOrg(existingGroup.orgId, orgId, "Modifier group")
        }
        modifierDao.upsertOption(
            ModifierOptionEntity(
                id = UUID.randomUUID().toString(),
                groupId = groupId,
                name = optionName.trim(),
                priceDelta = priceDelta.coerceAtLeast(0.0),
                dietaryTag = dietaryTag
            )
        )
    }

    suspend fun deleteModifierGroup(groupId: String, expectedOrgId: String? = null) {
        if (!expectedOrgId.isNullOrBlank()) {
            val existing = modifierDao.getGroupById(groupId) ?: return
            ValidationGuards.requireSameOrg(existing.orgId, expectedOrgId, "Modifier group")
        }
        modifierDao.deleteGroup(groupId)
    }

    suspend fun saveProductMeta(meta: ProductMetaEntity) {
        modifierDao.upsertProductMeta(meta)
    }

    private suspend fun nextOrderNumber(orgId: String, datePrefix: String): String {
        val prefix = "ORD-$datePrefix-"
        val next = extractMaxSequence(orderDao.getOrderNumbersWithPrefix(orgId, prefix), prefix) + 1
        return "$prefix${next.toString().padStart(3, '0')}"
    }

    private fun extractMaxSequence(numbers: List<String>, prefix: String): Int {
        val regex = Regex("""^${Regex.escape(prefix)}(\d+)$""")
        return numbers.mapNotNull { regex.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }.maxOrNull() ?: 0
    }

    fun formatKotSlipText(ticket: KotTicketEntity, items: List<KotItemEntity>, businessName: String): String {
        val timeFmt = NexusFormatters.formatKotTime(ticket.createdAtMs)
        return buildString {
            appendLine(businessName.uppercase(Locale.getDefault()))
            appendLine("*** KOT · ${ticket.station} ***")
            appendLine("${ticket.kotNo}  |  $timeFmt")
            appendLine("${ticket.orderType.replace('_', ' ')} · ${ticket.tableLabel}")
            if (ticket.waiterName.isNotBlank()) appendLine("Staff: ${ticket.waiterName}")
            appendLine("--------------------------------")
            items.forEach { item ->
                val qtyStr = com.example.core.util.NexusFormatters.formatQty(item.qty)
                appendLine("${qtyStr}x  ${item.productName}")
                if (item.modifiersSummary.isNotBlank()) appendLine("    + ${item.modifiersSummary}")
                if (item.kitchenNote.isNotBlank()) appendLine("    NOTE: ${item.kitchenNote}")
            }
            appendLine("--------------------------------")
        }
    }
}
