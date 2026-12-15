package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AppointmentDto(
    @SerialName("appointment_id") val appointmentId: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("service_id") val serviceId: String,
    @SerialName("appointment_date") val appointmentDate: String,
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String? = null,
    @SerialName("pet_name") val petName: String,
    @SerialName("booked_price") val bookedPrice: Double? = null,
    @SerialName("appointment_status") val appointmentStatus: String? = null,
    @SerialName("cancelled_by") val cancelledBy: String? = null,
    @SerialName("remarks") val remarks: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)
