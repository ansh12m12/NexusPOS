package com.example.core.datastore

import org.json.JSONObject

data class ProductFormDraft(
    val name: String = "",
    val sku: String = "",
    val barcode: String = "",
    val imageUri: String = "",
    val category: String = "General",
    val brand: String = "",
    val supplierId: String = "",
    val purchasePrice: String = "",
    val sellingPrice: String = "",
    val mrp: String = "",
    val wholesalePrice: String = "",
    val taxRate: Double = 0.0,
    val hsn: String = "",
    val unit: String = "PCS",
    val minStock: String = "5",
    val openingStock: String = "0",
    val batchNumber: String = "",
    val expiryDaysInput: String = "",
    val variantSummary: String = "",
    val updatedAtMs: Long = 0L
) {
    fun hasContent(): Boolean =
        name.isNotBlank() ||
            sku.isNotBlank() ||
            barcode.isNotBlank() ||
            imageUri.isNotBlank() ||
            brand.isNotBlank() ||
            purchasePrice.isNotBlank() ||
            sellingPrice.isNotBlank() ||
            mrp.isNotBlank() ||
            wholesalePrice.isNotBlank() ||
            hsn.isNotBlank() ||
            batchNumber.isNotBlank() ||
            expiryDaysInput.isNotBlank() ||
            variantSummary.isNotBlank() ||
            category != "General" ||
            supplierId.isNotBlank() ||
            taxRate != 0.0 ||
            unit != "PCS" ||
            minStock != "5" ||
            openingStock != "0"

    fun toJson(): String = JSONObject().apply {
        put("name", name)
        put("sku", sku)
        put("barcode", barcode)
        put("imageUri", imageUri)
        put("category", category)
        put("brand", brand)
        put("supplierId", supplierId)
        put("purchasePrice", purchasePrice)
        put("sellingPrice", sellingPrice)
        put("mrp", mrp)
        put("wholesalePrice", wholesalePrice)
        put("taxRate", taxRate)
        put("hsn", hsn)
        put("unit", unit)
        put("minStock", minStock)
        put("openingStock", openingStock)
        put("batchNumber", batchNumber)
        put("expiryDaysInput", expiryDaysInput)
        put("variantSummary", variantSummary)
        put("updatedAtMs", updatedAtMs)
    }.toString()

    companion object {
        fun fromJson(raw: String?): ProductFormDraft? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                ProductFormDraft(
                    name = obj.optString("name", ""),
                    sku = obj.optString("sku", ""),
                    barcode = obj.optString("barcode", ""),
                    imageUri = obj.optString("imageUri", ""),
                    category = obj.optString("category", "General"),
                    brand = obj.optString("brand", ""),
                    supplierId = obj.optString("supplierId", ""),
                    purchasePrice = obj.optString("purchasePrice", ""),
                    sellingPrice = obj.optString("sellingPrice", ""),
                    mrp = obj.optString("mrp", ""),
                    wholesalePrice = obj.optString("wholesalePrice", ""),
                    taxRate = obj.optDouble("taxRate", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 0.0,
                    hsn = obj.optString("hsn", ""),
                    unit = obj.optString("unit", "PCS"),
                    minStock = obj.optString("minStock", "5"),
                    openingStock = obj.optString("openingStock", "0"),
                    batchNumber = obj.optString("batchNumber", ""),
                    expiryDaysInput = obj.optString("expiryDaysInput", ""),
                    variantSummary = obj.optString("variantSummary", ""),
                    updatedAtMs = obj.optLong("updatedAtMs", 0L)
                ).takeIf { it.hasContent() }
            }.getOrNull()
        }
    }
}

data class CustomerFormDraft(
    val customerCode: String = "",
    val name: String = "",
    val companyName: String = "",
    val identityTitle: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val gstin: String = "",
    val segment: String = "REGULAR",
    val creditLimit: String = "0",
    val discount: String = "0",
    val dueDays: String = "15",
    val openingBal: String = "0",
    val consent: Boolean = true,
    val overdueChargeEnabled: Boolean = true,
    val autoCreditSmsEnabled: Boolean = true,
    val creditSmsPresetId: String = "",
    val photoPath: String = "",
    val notes: String = "",
    val updatedAtMs: Long = 0L
) {
    fun hasContent(): Boolean =
        customerCode.isNotBlank() ||
            name.isNotBlank() ||
            companyName.isNotBlank() ||
            identityTitle.isNotBlank() ||
            phone.isNotBlank() ||
            email.isNotBlank() ||
            address.isNotBlank() ||
            gstin.isNotBlank() ||
            notes.isNotBlank() ||
            photoPath.isNotBlank() ||
            segment != "REGULAR" ||
            creditLimit != "0" ||
            discount != "0" ||
            dueDays != "15" ||
            openingBal != "0" ||
            !consent ||
            !overdueChargeEnabled ||
            !autoCreditSmsEnabled ||
            creditSmsPresetId.isNotBlank()

    fun toJson(): String = JSONObject().apply {
        put("customerCode", customerCode)
        put("name", name)
        put("companyName", companyName)
        put("identityTitle", identityTitle)
        put("phone", phone)
        put("email", email)
        put("address", address)
        put("gstin", gstin)
        put("segment", segment)
        put("creditLimit", creditLimit)
        put("discount", discount)
        put("dueDays", dueDays)
        put("openingBal", openingBal)
        put("consent", consent)
        put("overdueChargeEnabled", overdueChargeEnabled)
        put("autoCreditSmsEnabled", autoCreditSmsEnabled)
        put("creditSmsPresetId", creditSmsPresetId)
        put("photoPath", photoPath)
        put("notes", notes)
        put("updatedAtMs", updatedAtMs)
    }.toString()

    companion object {
        fun fromJson(raw: String?): CustomerFormDraft? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                CustomerFormDraft(
                    customerCode = obj.optString("customerCode", ""),
                    name = obj.optString("name", ""),
                    companyName = obj.optString("companyName", ""),
                    identityTitle = obj.optString("identityTitle", ""),
                    phone = obj.optString("phone", ""),
                    email = obj.optString("email", ""),
                    address = obj.optString("address", ""),
                    gstin = obj.optString("gstin", ""),
                    segment = obj.optString("segment", "REGULAR"),
                    creditLimit = obj.optString("creditLimit", "0"),
                    discount = obj.optString("discount", "0"),
                    dueDays = obj.optString("dueDays", "15"),
                    openingBal = obj.optString("openingBal", "0"),
                    consent = obj.optBoolean("consent", true),
                    overdueChargeEnabled = obj.optBoolean("overdueChargeEnabled", true),
                    autoCreditSmsEnabled = obj.optBoolean("autoCreditSmsEnabled", true),
                    creditSmsPresetId = obj.optString("creditSmsPresetId", ""),
                    photoPath = obj.optString("photoPath", ""),
                    notes = obj.optString("notes", ""),
                    updatedAtMs = obj.optLong("updatedAtMs", 0L)
                ).takeIf { it.hasContent() }
            }.getOrNull()
        }
    }
}
