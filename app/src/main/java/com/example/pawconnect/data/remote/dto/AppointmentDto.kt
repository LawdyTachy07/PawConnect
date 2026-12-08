package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the APPOINTMENT table (Supabase table: "appointments") - Data Dictionary Table 3.11.
 * Fields that are `null` are left out when inserting, so the database fills them in.
 * The database trigger "prepare_appointment" sets end_time, booked_price, the Pending status and
 * cancelled_by, and runs the Smart Appointment Scheduling checks (FR 8.8).
 */
@Serializable
data class AppointmentDto(
    @SerialName("appointment_id") val appointmentId: String? = null,  // AP#### - set by database
    @SerialName("user_id") val userId: String,
    @SerialName("service_id") val serviceId: String,
    @SerialName("appointment_date") val appointmentDate: String,  // YYYY-MM-DD
    @SerialName("start_time") val startTime: String,  // HH:MM:SS, one of the service's time slots
    @SerialName("end_time") val endTime: String? = null,  // start + duration, set by database
    @SerialName("pet_name") val petName: String,  // 1-50 characters
    @SerialName("booked_price") val bookedPrice: Double? = null,  // service price at booking, set by database
    @SerialName("appointment_status") val appointmentStatus: String? = null,  // 'Pending' (default), 'Confirmed', 'Rejected', 'Completed', 'Cancelled', 'No-Show'
    @SerialName("cancelled_by") val cancelledBy: String? = null,  // 'User', 'Business', 'System' - set by database
    @SerialName("remarks") val remarks: String? = null,  // max 255 characters
    @SerialName("created_at") val createdAt: String? = null,  // set by database
    @SerialName("updated_at") val updatedAt: String? = null  // set by database
)
