package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ComplaintDto(
    @SerialName("complaint_id") val complaintId: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("business_id") val businessId: String,
    @SerialName("category") val category: String,
    @SerialName("description") val description: String,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("complaint_status") val complaintStatus: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)
