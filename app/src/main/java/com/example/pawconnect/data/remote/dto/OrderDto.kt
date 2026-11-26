package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the ORDER table (Supabase table: "orders").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class OrderDto(
    @SerialName("order_id") val orderId: String? = null,  // O#### - set by database
    @SerialName("user_id") val userId: String,
    @SerialName("total_amount") val totalAmount: Double? = null,  // calculated by database from ORDER_ITEM subtotals
    @SerialName("order_status") val orderStatus: String? = null,  // 'Pending' (default), 'Processing', 'Shipped', 'Completed', 'Cancelled'
    @SerialName("payment_status") val paymentStatus: String? = null,  // 'Unpaid' (default), 'Paid', 'Refunded'
    @SerialName("created_at") val createdAt: String? = null  // set by database
)
