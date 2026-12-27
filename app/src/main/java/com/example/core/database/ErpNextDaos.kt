package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class PricingRuleUsageSummary(
    @ColumnInfo(name = "applied_rule_id") val ruleId: String,
    @ColumnInfo(name = "usage_count") val usageCount: Int,
    @ColumnInfo(name = "total_savings") val totalSavings: Double
)

@Dao
interface PricingRuleDao {
    @Query("SELECT * FROM pricing_rules WHERE org_id = :orgId ORDER BY active DESC, priority DESC, title ASC")
    fun observeAll(orgId: String): Flow<List<PricingRuleEntity>>

    @Query("SELECT * FROM pricing_rules WHERE org_id = :orgId AND active = 1 ORDER BY priority DESC, title ASC")
    fun observeActive(orgId: String): Flow<List<PricingRuleEntity>>

    @Query("SELECT * FROM pricing_rules WHERE org_id = :orgId AND active = 1 ORDER BY priority DESC, title ASC")
    suspend fun getActive(orgId: String): List<PricingRuleEntity>

    @Query("SELECT * FROM pricing_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PricingRuleEntity?

    @Query("""
        SELECT si.applied_rule_id,
               COUNT(*) AS usage_count,
               COALESCE(SUM(si.discount_amount), 0.0) AS total_savings
        FROM sale_items si
        INNER JOIN sales s ON s.id = si.sale_id
        WHERE s.org_id = :orgId
          AND s.docstatus = 1
          AND si.applied_rule_id != ''
        GROUP BY si.applied_rule_id
    """)
    fun observeUsageSummaries(orgId: String): Flow<List<PricingRuleUsageSummary>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: PricingRuleEntity)

    @Query("UPDATE pricing_rules SET active = :active, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun setActive(id: String, active: Boolean, updatedAtMs: Long)

    @Query("DELETE FROM pricing_rules WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ProductUomDao {
    @Query("SELECT * FROM product_uom_conversions WHERE org_id = :orgId ORDER BY product_id ASC, conversion_factor ASC")
    fun observeByOrg(orgId: String): Flow<List<ProductUomConversionEntity>>

    @Query("SELECT * FROM product_uom_conversions WHERE product_id = :productId ORDER BY conversion_factor ASC")
    fun observeForProduct(productId: String): Flow<List<ProductUomConversionEntity>>

    @Query("SELECT * FROM product_uom_conversions WHERE product_id = :productId ORDER BY conversion_factor ASC")
    suspend fun getForProduct(productId: String): List<ProductUomConversionEntity>

    @Query("SELECT * FROM product_uom_conversions WHERE product_id IN (:productIds) ORDER BY conversion_factor ASC")
    suspend fun getForProducts(productIds: List<String>): List<ProductUomConversionEntity>

    @Query("SELECT * FROM product_uom_conversions WHERE org_id = :orgId AND barcode != '' AND UPPER(barcode) = UPPER(:barcode) LIMIT 1")
    suspend fun findByBarcode(orgId: String, barcode: String): ProductUomConversionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(conversion: ProductUomConversionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(conversions: List<ProductUomConversionEntity>)

    @Query("DELETE FROM product_uom_conversions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM product_uom_conversions WHERE product_id = :productId")
    suspend fun deleteForProduct(productId: String)
}
