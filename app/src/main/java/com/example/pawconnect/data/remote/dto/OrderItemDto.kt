package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the ORDER_ITEM table (Supabase table: "order_items").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class OrderItemDto(
    @SerialName("order_item_id") val orderItemId: String? = null,  // OI#### - set by database
    @SerialName("order_id") val orderId: String,
    @SerialName("product_id") val productId: String,
    @SerialName("quantity") val quantity: Int,  // 1 or more, not above stock
    @SerialName("unit_price") val unitPrice: Double? = null,  // copied from PRODUCT.price by database
    @SerialName("subtotal") val subtotal: Double? = null  // quantity x unit_price, calculated by database
)
