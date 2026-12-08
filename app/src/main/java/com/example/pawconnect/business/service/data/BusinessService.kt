package com.example.pawconnect.business.service.data

import com.example.pawconnect.user.service.data.MalaysiaTime
import com.example.pawconnect.user.service.data.UserServiceAppointment

data class BusinessService(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val durationMinutes: Int,
    val fee: Double,
    val capacity: Int = 1,
    val availableDays: List<String> = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat"),
    val startTime: String = "09:00", // HH:MM
    val endTime: String = "18:00", // HH:MM
    val isActive: Boolean = true,
    val imageUrl: String? = null,
    val imageUri: String? = null
) {
    val formattedDuration: String
        get() = when {
            durationMinutes >= 60 -> {
                val hours = durationMinutes / 60
                val mins = durationMinutes % 60
                if (mins == 0) "$hours hr" else "$hours hr $mins mins"
            }
            else -> "$durationMinutes mins"
        }

    val formattedSchedule: String
        get() = "${MalaysiaTime.formatDays(availableDays)} | $startTime - $endTime"
}

data class PetServiceUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isServiceSaved: Boolean = false,
    val services: List<BusinessService> = emptyList(),
    val appointments: List<UserServiceAppointment> = emptyList(),
    // FR 7.4 - upcoming bookings that no longer fit an edited service's schedule
    val bookingsOutsideSchedule: List<UserServiceAppointment> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null
) {
    val activeServices: List<BusinessService> get() = services.filter { it.isActive }
    val inactiveServices: List<BusinessService> get() = services.filterNot { it.isActive }
    val totalServices: Int get() = activeServices.size
    val totalAppointments: Int get() = appointments.size

    // FR 8.4
    fun upcomingAppointments(nowKey: String = MalaysiaTime.nowKey()): List<UserServiceAppointment> =
        appointments.filter { it.isUpcoming(nowKey) }
            .sortedWith(compareBy({ it.appointmentDate }, { it.startTime }))

    fun pastAppointments(nowKey: String = MalaysiaTime.nowKey()): List<UserServiceAppointment> =
        appointments.filterNot { it.isUpcoming(nowKey) }
            .sortedWith(compareByDescending<UserServiceAppointment> { it.appointmentDate }.thenByDescending { it.startTime })
}
