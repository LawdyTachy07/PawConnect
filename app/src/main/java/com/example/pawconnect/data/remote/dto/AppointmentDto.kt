package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the APPOINTMENT table (Supabase table: "appointments").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class AppointmentDto(
    @SerialName("appointment_id") val appointmentId: String? = null,  // AP#### - set by database
    @SerialName("user_id") val userId: String,
    @SerialName("service_id") val serviceId: String,
    @SerialName("appointment_date") val appointmentDate: String,  // YYYY-MM-DD, today or later, on an available day
    @SerialName("start_time") val startTime: String,  // HH:MM:SS, inside opening hours
    @SerialName("end_time") val endTime: String? = null,  // start + duration, calculated by database
    @SerialName("appointment_status") val appointmentStatus: String? = null,  // 'Pending' (default), 'Confirmed', 'Completed', 'Cancelled'
    @SerialName("remarks") val remarks: String? = null,
    @SerialName("created_at") val createdAt: String? = null  // set by database
)
