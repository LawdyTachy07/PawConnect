package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ServiceDto(
    @SerialName("service_id") val serviceId: String? = null,
    @SerialName("business_id") val businessId: String,
    @SerialName("service_name") val serviceName: String,
    @SerialName("category") val category: String,
    @SerialName("description") val description: String? = null,
    @SerialName("price") val price: Double,
    @SerialName("duration_minutes") val durationMinutes: Int,
    @SerialName("capacity") val capacity: Int = 1,
    @SerialName("available_days") val availableDays: List<String>,
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String,
    @SerialName("is_active") val isActive: Boolean? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)
