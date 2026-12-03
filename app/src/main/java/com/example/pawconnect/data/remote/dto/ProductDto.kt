package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the PRODUCT table (Supabase table: "products").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class ProductDto(
    @SerialName("product_id") val productId: String? = null,  // PR#### - set by database
    @SerialName("business_id") val businessId: String,
    @SerialName("product_name") val productName: String,
    @SerialName("category") val category: String,  // 'Food', 'Toys', 'Accessories', 'Grooming Supplies', 'Health Supplies', 'Others'
    @SerialName("description") val description: String? = null,
    @SerialName("price") val price: Double,  // more than 0.00
    @SerialName("stock_quantity") val stockQuantity: Int,  // 0 or more
    @SerialName("minimum_stock_level") val minimumStockLevel: Int,  // low-stock alert when stock <= this
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("is_active") val isActive: Boolean? = null,  // TRUE (default) = sold; FALSE = removed but kept for past orders
    @SerialName("created_at") val createdAt: String? = null  // set by database
)
