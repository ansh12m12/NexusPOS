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
import java.text.SimpleDateFormat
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
        fun fromJson(obj: JSONObject): DiningOrderLine = DiningOrderLine(
            id = obj.optString("id", UUID.randomUUID().toString()),
            productId = obj.optString("productId"),
            productName = obj.optString("productName"),
            unitPrice = obj.optDouble("unitPrice", 0.0),
            qty = obj.optDouble("qty", 1.0),
            sentToKitchenQty = obj.optDouble("sentToKitchenQty", 0.0),
            taxRatePercent = obj.optDouble("taxRatePercent", 0.0),
            modifiersSummary = obj.optString("modifiersSummary"),
            modifierDelta = obj.optDouble("modifierDelta", 0.0),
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
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::fromJson) }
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
    ): Result<RestaurantTableEntity> = runCatching {
        require(label.isNotBlank()) { "Table label is required." }
        require(capacity in 1..40) { "Capacity must be between 1 and 40." }
        val now = System.currentTimeMillis()
        val existing = existingId?.let { tableDao.getById(it) }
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

    suspend fun setTableReserved(tableId: String, reserved: Boolean) {
        val t = tableDao.getById(tableId) ?: return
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

    suspend fun deleteTable(tableId: String): Result<Unit> = runCatching {
        val t = tableDao.getById(tableId) ?: error("Table not found.")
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
    ): Result<DiningOrderEntity> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val table = tableDao.getById(tableId) ?: error("Table not found.")
            if (table.activeOrderId.isNotBlank()) {
                orderDao.getById(table.activeOrderId)?.let { return@withTransaction it }
            }
            val datePrefix = SimpleDateFormat("yyMMdd", Locale.US).format(Date(now))
            val seq = orderDao.countWithPrefix(orgId, "ORD-$datePrefix-") + 1
            val orderNo = "ORD-$datePrefix-${seq.toString().padStart(3, '0')}"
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
    ): Result<List<KotTicketEntity>> = runCatching {
        require(lines.isNotEmpty()) { "Add at least one item before sending KOT." }
        val deltaLines = lines.filter { it.pendingKotQty > 0.0001 }
        require(deltaLines.isNotEmpty()) { "All items are already sent to the kitchen." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val datePrefix = SimpleDateFormat("yyMMdd", Locale.US).format(Date(now))
            val resolvedOrder = if (!orderId.isNullOrBlank()) {
                orderDao.getById(orderId)
            } else null

            val effectiveOrderId = resolvedOrder?.id ?: UUID.randomUUID().toString()
            val effectiveOrderNo = resolvedOrder?.orderNo ?: run {
                val seq = orderDao.countWithPrefix(orgId, "ORD-$datePrefix-") + 1
                "ORD-$datePrefix-${seq.toString().padStart(3, '0')}"
            }

            val updatedLines = lines.map { line ->
                if (line.pendingKotQty > 0.0001) line.copy(sentToKitchenQty = line.qty) else line
            }
            val subtotal = updatedLines.sumOf { it.lineSubtotal }
            val tax = updatedLines.sumOf { it.lineSubtotal * (it.taxRatePercent / 100.0) }
            val serviceAmt = if (serviceChargePercent > 0.0) subtotal * (serviceChargePercent / 100.0) else 0.0
            val grand = subtotal + tax + serviceAmt + tipAmount.coerceAtLeast(0.0)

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
            var baseSeq = kotDao.countWithPrefix(orgId, "KOT-$datePrefix-")
            for ((station, stationLines) in groupedByStation) {
                baseSeq += 1
                val kotNo = "KOT-$datePrefix-${baseSeq.toString().padStart(3, '0')}"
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

    suspend fun transferTable(fromTableId: String, toTableId: String): Result<Unit> = runCatching {
        require(fromTableId != toTableId) { "Pick a different destination table." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val from = tableDao.getById(fromTableId) ?: error("Source table not found.")
            val to = tableDao.getById(toTableId) ?: error("Target table not found.")
            require(from.activeOrderId.isNotBlank()) { "${from.label} has no active order." }
            require(to.activeOrderId.isBlank() && to.status == "AVAILABLE") {
                "${to.label} must be available for transfer."
            }
            orderDao.updateTableLink(from.activeOrderId, to.id, to.label, now)
            tableDao.updateOccupancy(to.id, from.status, from.activeOrderId, from.guestCount, from.occupiedAtMs, now)
            tableDao.updateOccupancy(from.id, "AVAILABLE", "", 0, 0L, now)
        }
    }

    suspend fun mergeTables(sourceTableId: String, targetTableId: String): Result<Unit> = runCatching {
        require(sourceTableId != targetTableId) { "Pick a different table to merge." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val source = tableDao.getById(sourceTableId) ?: error("Source table not found.")
            val target = tableDao.getById(targetTableId) ?: error("Target table not found.")
            require(source.activeOrderId.isNotBlank() && target.activeOrderId.isNotBlank()) {
                "Both tables must have open orders to merge."
            }
            val srcOrder = orderDao.getById(source.activeOrderId) ?: error("Source order missing.")
            val tgtOrder = orderDao.getById(target.activeOrderId) ?: error("Target order missing.")
            val combined = DiningOrderLine.decodeList(tgtOrder.itemsJson) + DiningOrderLine.decodeList(srcOrder.itemsJson)
            val subtotal = combined.sumOf { it.lineSubtotal }
            val tax = combined.sumOf { it.lineSubtotal * (it.taxRatePercent / 100.0) }
            val sChg = subtotal * (tgtOrder.serviceChargePercent / 100.0)
            val grand = subtotal + tax + sChg + tgtOrder.tipAmount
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
    ): Result<Unit> = runCatching {
        require(groupName.isNotBlank()) { "Group name is required." }
        require(optionName.isNotBlank()) { "Option name is required." }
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

    suspend fun deleteModifierGroup(groupId: String) {
        modifierDao.deleteGroup(groupId)
    }

    suspend fun saveProductMeta(meta: ProductMetaEntity) {
        modifierDao.upsertProductMeta(meta)
    }

    fun formatKotSlipText(ticket: KotTicketEntity, items: List<KotItemEntity>, businessName: String): String {
        val timeFmt = SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date(ticket.createdAtMs))
        return buildString {
            appendLine(businessName.uppercase(Locale.getDefault()))
            appendLine("*** KOT · ${ticket.station} ***")
            appendLine("${ticket.kotNo}  |  $timeFmt")
            appendLine("${ticket.orderType.replace('_', ' ')} · ${ticket.tableLabel}")
            if (ticket.waiterName.isNotBlank()) appendLine("Staff: ${ticket.waiterName}")
            appendLine("--------------------------------")
            items.forEach { item ->
                val qtyStr = if (item.qty % 1.0 == 0.0) item.qty.toInt().toString() else String.format(Locale.US, "%.2f", item.qty)
                appendLine("${qtyStr}x  ${item.productName}")
                if (item.modifiersSummary.isNotBlank()) appendLine("    + ${item.modifiersSummary}")
                if (item.kitchenNote.isNotBlank()) appendLine("    NOTE: ${item.kitchenNote}")
            }
            appendLine("--------------------------------")
        }
    }
}
