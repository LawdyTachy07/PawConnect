package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One time slot of a service on a date, returned by the database function "open_slots"
 * (Smart Appointment Scheduling, FR 8.1 / 8.8).
 */
@Serializable
data class OpenSlotDto(
    @SerialName("slot_start") val slotStart: String,  // HH:MM:SS
    @SerialName("slot_end") val slotEnd: String,      // HH:MM:SS
    @SerialName("booked") val booked: Int,            // Pending + Confirmed bookings overlapping this slot
    @SerialName("capacity") val capacity: Int,
    @SerialName("is_open") val isOpen: Boolean        // not in the past (Malaysia time) and below capacity
) {
    val placesLeft: Int get() = (capacity - booked).coerceAtLeast(0)
}
