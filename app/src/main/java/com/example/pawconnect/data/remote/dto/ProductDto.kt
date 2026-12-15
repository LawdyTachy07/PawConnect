package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProductDto(
    @SerialName("product_id") val productId: String? = null,
    @SerialName("business_id") val businessId: String,
    @SerialName("product_name") val productName: String,
    @SerialName("category") val category: String,
    @SerialName("description") val description: String? = null,
    @SerialName("price") val price: Double,
    @SerialName("stock_quantity") val stockQuantity: Int,
    @SerialName("minimum_stock_level") val minimumStockLevel: Int,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("is_active") val isActive: Boolean? = null,
    @SerialName("created_at") val createdAt: String? = null
)
