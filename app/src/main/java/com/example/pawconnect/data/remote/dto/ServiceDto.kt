package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the SERVICE table (Supabase table: "services").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class ServiceDto(
    @SerialName("service_id") val serviceId: String? = null,  // S#### - set by database
    @SerialName("business_id") val businessId: String,
    @SerialName("service_name") val serviceName: String,
    @SerialName("category") val category: String,  // 'Grooming', 'Veterinary', 'Boarding', 'Training', 'Others'
    @SerialName("description") val description: String? = null,
    @SerialName("price") val price: Double,  // more than 0.00
    @SerialName("duration_minutes") val durationMinutes: Int,  // 5-480
    @SerialName("available_days") val availableDays: String,  // e.g. "Mon,Tue,Wed"
    @SerialName("start_time") val startTime: String,  // HH:MM:SS
    @SerialName("end_time") val endTime: String,  // HH:MM:SS, later than startTime
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null  // set by database
)
