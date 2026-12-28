package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RestaurantTableDao {
    @Query("SELECT * FROM restaurant_tables WHERE org_id = :orgId AND branch_id = :branchId ORDER BY sort_order ASC, label ASC")
    fun observeByBranch(orgId: String, branchId: String): Flow<List<RestaurantTableEntity>>

    @Query("SELECT * FROM restaurant_tables WHERE org_id = :orgId ORDER BY sort_order ASC, label ASC")
    fun observeByOrg(orgId: String): Flow<List<RestaurantTableEntity>>

    @Query("SELECT * FROM restaurant_tables WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RestaurantTableEntity?

    @Query("SELECT COUNT(*) FROM restaurant_tables WHERE org_id = :orgId AND branch_id = :branchId")
    suspend fun countByBranch(orgId: String, branchId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(table: RestaurantTableEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tables: List<RestaurantTableEntity>)

    @Query("UPDATE restaurant_tables SET status = :status, active_order_id = :orderId, guest_count = :guestCount, occupied_at_ms = :occupiedAtMs, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateOccupancy(
        id: String,
        status: String,
        orderId: String,
        guestCount: Int,
        occupiedAtMs: Long,
        updatedAtMs: Long
    )

    @Query("DELETE FROM restaurant_tables WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface DiningOrderDao {
    @Query("SELECT * FROM dining_orders WHERE org_id = :orgId AND status IN ('OPEN', 'BILLED') ORDER BY created_at_ms DESC")
    fun observeActive(orgId: String): Flow<List<DiningOrderEntity>>

    @Query("SELECT * FROM dining_orders WHERE org_id = :orgId ORDER BY created_at_ms DESC LIMIT :limit")
    fun observeRecent(orgId: String, limit: Int = 100): Flow<List<DiningOrderEntity>>

    @Query("SELECT * FROM dining_orders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DiningOrderEntity?

    @Query("SELECT COUNT(*) FROM dining_orders WHERE org_id = :orgId AND order_no LIKE :prefix || '%'")
    suspend fun countWithPrefix(orgId: String, prefix: String): Int

    @Query("SELECT order_no FROM dining_orders WHERE org_id = :orgId AND order_no LIKE :prefix || '%'")
    suspend fun getOrderNumbersWithPrefix(orgId: String, prefix: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(order: DiningOrderEntity)

    @Query("UPDATE dining_orders SET status = :status, sale_id = :saleId, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, saleId: String, updatedAtMs: Long)

    @Query("UPDATE dining_orders SET table_id = :tableId, table_label = :tableLabel, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateTableLink(id: String, tableId: String, tableLabel: String, updatedAtMs: Long)
}

@Dao
interface KotDao {
    @Query("SELECT * FROM kot_tickets WHERE org_id = :orgId AND status IN ('NEW', 'PREPARING', 'READY') ORDER BY created_at_ms ASC")
    fun observeActiveTickets(orgId: String): Flow<List<KotTicketEntity>>

    @Query("SELECT * FROM kot_tickets WHERE org_id = :orgId ORDER BY created_at_ms DESC LIMIT :limit")
    fun observeRecentTickets(orgId: String, limit: Int = 100): Flow<List<KotTicketEntity>>

    @Query("SELECT * FROM kot_items WHERE kot_id = :kotId ORDER BY id ASC")
    suspend fun getItemsForTicket(kotId: String): List<KotItemEntity>

    @Query("SELECT * FROM kot_items WHERE kot_id IN (SELECT id FROM kot_tickets WHERE org_id = :orgId AND status IN ('NEW', 'PREPARING', 'READY'))")
    fun observeActiveItems(orgId: String): Flow<List<KotItemEntity>>

    @Query("SELECT COUNT(*) FROM kot_tickets WHERE org_id = :orgId AND kot_no LIKE :prefix || '%'")
    suspend fun countWithPrefix(orgId: String, prefix: String): Int

    @Query("SELECT kot_no FROM kot_tickets WHERE org_id = :orgId AND kot_no LIKE :prefix || '%'")
    suspend fun getKotNumbersWithPrefix(orgId: String, prefix: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTicket(ticket: KotTicketEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<KotItemEntity>)

    @Query("UPDATE kot_tickets SET status = :status, void_reason = :voidReason, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateTicketStatus(id: String, status: String, voidReason: String, updatedAtMs: Long)
}

@Dao
interface ModifierDao {
    @Query("SELECT * FROM modifier_groups WHERE org_id = :orgId ORDER BY sort_order ASC, name ASC")
    fun observeGroups(orgId: String): Flow<List<ModifierGroupEntity>>

    @Query("SELECT * FROM modifier_options WHERE group_id IN (SELECT id FROM modifier_groups WHERE org_id = :orgId) ORDER BY sort_order ASC, name ASC")
    fun observeAllOptions(orgId: String): Flow<List<ModifierOptionEntity>>

    @Query("SELECT * FROM modifier_groups WHERE id = :id LIMIT 1")
    suspend fun getGroupById(id: String): ModifierGroupEntity?

    @Query("SELECT * FROM product_meta WHERE org_id = :orgId")
    fun observeProductMeta(orgId: String): Flow<List<ProductMetaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: ModifierGroupEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOption(option: ModifierOptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProductMeta(meta: ProductMetaEntity)

    @Query("DELETE FROM modifier_groups WHERE id = :id")
    suspend fun deleteGroup(id: String)

    @Query("DELETE FROM modifier_options WHERE id = :id")
    suspend fun deleteOption(id: String)
}
