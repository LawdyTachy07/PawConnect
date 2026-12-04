package com.example.pawconnect.business.service.data

import com.example.pawconnect.user.service.data.UserServiceAppointment

data class BusinessService(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val durationMinutes: Int,
    val fee: Double,
    val availableDays: String = "Mon,Tue,Wed,Thu,Fri,Sat",
    val startTime: String = "09:00",
    val endTime: String = "18:00",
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
        get() = "$availableDays | $startTime - $endTime"
}

data class PetServiceUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isServiceSaved: Boolean = false,
    val services: List<BusinessService> = emptyList(),
    val appointments: List<UserServiceAppointment> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null
) {
    val totalServices: Int get() = services.size
    val totalAppointments: Int get() = appointments.size
}
