package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OrderDto(
    @SerialName("order_id") val orderId: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("total_amount") val totalAmount: Double? = null,
    @SerialName("delivery_fee") val deliveryFee: Double? = null,
    @SerialName("order_status") val orderStatus: String? = null,
    @SerialName("payment_status") val paymentStatus: String? = null,
    @SerialName("recipient_name") val recipientName: String? = null,
    @SerialName("recipient_phone") val recipientPhone: String? = null,
    @SerialName("delivery_address") val deliveryAddress: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)
