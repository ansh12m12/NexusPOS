package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.DiningOrderLine
import com.example.core.data.InventoryRepository
import com.example.core.data.RestaurantRepository
import com.example.core.database.DiningOrderEntity
import com.example.core.database.KotItemEntity
import com.example.core.database.KotTicketEntity
import com.example.core.database.ModifierGroupEntity
import com.example.core.database.ModifierOptionEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductMetaEntity
import com.example.core.database.RestaurantTableEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RestaurantViewModel(
    private val restaurantRepo: RestaurantRepository,
    private val invRepo: InventoryRepository,
    private val orgId: String,
    private val branchId: String
) : ViewModel() {

    init {
        viewModelScope.launch {
            restaurantRepo.ensureStarterTablesIfEmpty(orgId, branchId)
        }
    }

    val tables: StateFlow<List<RestaurantTableEntity>> = restaurantRepo
        .observeTables(orgId, branchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeOrders: StateFlow<List<DiningOrderEntity>> = restaurantRepo
        .observeActiveOrders(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeKotTickets: StateFlow<List<KotTicketEntity>> = restaurantRepo
        .observeActiveKotTickets(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeKotItems: StateFlow<List<KotItemEntity>> = restaurantRepo
        .observeActiveKotItems(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val modifierGroups: StateFlow<List<ModifierGroupEntity>> = restaurantRepo
        .observeModifierGroups(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val modifierOptions: StateFlow<List<ModifierOptionEntity>> = restaurantRepo
        .observeModifierOptions(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val productMeta: StateFlow<List<ProductMetaEntity>> = restaurantRepo
        .observeProductMeta(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val products: StateFlow<List<ProductEntity>> = invRepo
        .observeProducts(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedOrderType = MutableStateFlow("DINE_IN")
    val selectedOrderType: StateFlow<String> = _selectedOrderType.asStateFlow()

    private val _activeTableId = MutableStateFlow<String?>(null)
    val activeTableId: StateFlow<String?> = _activeTableId.asStateFlow()

    val activeTable: StateFlow<RestaurantTableEntity?> = combine(tables, _activeTableId) { list, id ->
        if (id.isNullOrBlank()) null else list.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeKotItemsByTicket: StateFlow<Map<String, List<KotItemEntity>>> =
        combine(activeKotTickets, activeKotItems) { _, items ->
            items.groupBy { it.kotId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    fun selectOrderType(type: String) {
        _selectedOrderType.value = type
        if (type != "DINE_IN") {
            _activeTableId.value = null
        }
    }

    fun selectTableForPos(table: RestaurantTableEntity?) {
        _activeTableId.value = table?.id
        if (table != null) _selectedOrderType.value = "DINE_IN"
    }

    fun saveTable(
        label: String,
        zone: String,
        capacity: Int,
        existingId: String? = null,
        onResult: (Result<RestaurantTableEntity>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(restaurantRepo.saveTable(orgId, branchId, label, zone, capacity, existingId))
        }
    }

    fun toggleReserved(tableId: String, reserved: Boolean) {
        viewModelScope.launch {
            restaurantRepo.setTableReserved(tableId, reserved, expectedOrgId = orgId)
        }
    }

    fun deleteTable(tableId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(restaurantRepo.deleteTable(tableId, expectedOrgId = orgId))
        }
    }

    fun openTableOrder(
        table: RestaurantTableEntity,
        guestCount: Int,
        cashierName: String,
        onResult: (Result<DiningOrderEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val res = restaurantRepo.openOrGetOrderForTable(orgId, branchId, table.id, guestCount, cashierName)
            res.onSuccess {
                _activeTableId.value = table.id
                _selectedOrderType.value = "DINE_IN"
            }
            onResult(res)
        }
    }

    fun transferTable(fromTableId: String, toTableId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = restaurantRepo.transferTable(fromTableId, toTableId)
            res.onSuccess {
                if (_activeTableId.value == fromTableId) _activeTableId.value = toTableId
            }
            onResult(res)
        }
    }

    fun mergeTables(sourceTableId: String, targetTableId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = restaurantRepo.mergeTables(sourceTableId, targetTableId)
            res.onSuccess {
                if (_activeTableId.value == sourceTableId) _activeTableId.value = targetTableId
            }
            onResult(res)
        }
    }

    fun dispatchKot(
        orderId: String?,
        orderType: String,
        tableId: String,
        tableLabel: String,
        guestCount: Int,
        waiterName: String,
        lines: List<DiningOrderLine>,
        serviceChargePercent: Double = 0.0,
        tipAmount: Double = 0.0,
        notes: String = "",
        onResult: (Result<List<KotTicketEntity>>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(
                restaurantRepo.dispatchKotForOrder(
                    orgId = orgId,
                    branchId = branchId,
                    orderId = orderId,
                    orderType = orderType,
                    tableId = tableId,
                    tableLabel = tableLabel,
                    guestCount = guestCount,
                    waiterName = waiterName,
                    lines = lines,
                    serviceChargePercent = serviceChargePercent,
                    tipAmount = tipAmount,
                    notes = notes
                )
            )
        }
    }

    fun advanceKotStatus(ticketId: String, nextStatus: String, voidReason: String = "") {
        viewModelScope.launch {
            restaurantRepo.advanceKotStatus(ticketId, nextStatus, voidReason)
        }
    }

    fun saveModifierOption(
        groupName: String,
        selectionType: String,
        required: Boolean,
        optionName: String,
        priceDelta: Double,
        dietaryTag: String,
        existingGroupId: String? = null,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(
                restaurantRepo.saveModifierGroupWithOption(
                    orgId = orgId,
                    groupName = groupName,
                    selectionType = selectionType,
                    required = required,
                    optionName = optionName,
                    priceDelta = priceDelta,
                    dietaryTag = dietaryTag,
                    existingGroupId = existingGroupId
                )
            )
        }
    }

    fun deleteModifierGroup(groupId: String) {
        viewModelScope.launch {
            restaurantRepo.deleteModifierGroup(groupId, expectedOrgId = orgId)
        }
    }

    fun saveProductMeta(meta: ProductMetaEntity) {
        viewModelScope.launch {
            restaurantRepo.saveProductMeta(meta)
        }
    }

    fun formatKotSlip(ticket: KotTicketEntity, businessName: String): String {
        val items = activeKotItemsByTicket.value[ticket.id].orEmpty()
        return restaurantRepo.formatKotSlipText(ticket, items, businessName)
    }

    fun settleDiningOrder(orderId: String, saleId: String = "") {
        viewModelScope.launch {
            restaurantRepo.markOrderSettled(orderId, saleId)
            _activeTableId.value = null
        }
    }
}
