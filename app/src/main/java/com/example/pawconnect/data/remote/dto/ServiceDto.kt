package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the SERVICE table (Supabase table: "services") - Data Dictionary Table 3.10.
 * Fields that are `null` are left out when saving, so the database fills them in / keeps them.
 */
@Serializable
data class ServiceDto(
    @SerialName("service_id") val serviceId: String? = null,  // S#### - set by database
    @SerialName("business_id") val businessId: String,
    @SerialName("service_name") val serviceName: String,  // 2-100 characters
    @SerialName("category") val category: String,  // 'Grooming', 'Veterinary', 'Boarding', 'Training', 'Others'
    @SerialName("description") val description: String? = null,  // max 1000 characters
    @SerialName("price") val price: Double,  // more than 0.00
    @SerialName("duration_minutes") val durationMinutes: Int,  // 5-480
    @SerialName("capacity") val capacity: Int = 1,  // 1-20 bookings that can share one time slot
    @SerialName("available_days") val availableDays: List<String>,  // TEXT[] e.g. ["Mon","Tue","Wed"]
    @SerialName("start_time") val startTime: String,  // HH:MM:SS
    @SerialName("end_time") val endTime: String,  // HH:MM:SS, at least one full booking after startTime
    @SerialName("is_active") val isActive: Boolean? = null,  // FALSE = removed but kept for booking history
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null  // set by database
)
