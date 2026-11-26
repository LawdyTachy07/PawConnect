package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A time slot that is already taken, returned by the database function "booked_slots" (Smart Scheduling). */
@Serializable
data class BookedSlotDto(
    @SerialName("start_time") val startTime: String,  // HH:MM:SS
    @SerialName("end_time") val endTime: String       // HH:MM:SS
)
