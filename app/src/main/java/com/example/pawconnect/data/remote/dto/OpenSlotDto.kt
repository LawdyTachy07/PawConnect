package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpenSlotDto(
    @SerialName("slot_start") val slotStart: String,
    @SerialName("slot_end") val slotEnd: String,
    @SerialName("booked") val booked: Int,
    @SerialName("capacity") val capacity: Int,
    @SerialName("is_open") val isOpen: Boolean
) {
    val placesLeft: Int get() = (capacity - booked).coerceAtLeast(0)
}
