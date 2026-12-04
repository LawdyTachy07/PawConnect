package com.example.pawconnect.user.service.data

enum class ServiceAppointmentStatus(val label: String) {
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

data class UserServiceAppointment(
    val appointmentId: String,
    val serviceId: String,
    val serviceName: String,
    val providerName: String = "PawConnect Care Partner",
    val category: String,
    val appointmentDate: String, // YYYY-MM-DD
    val startTime: String, // HH:MM
    val endTime: String = "",
    val fee: Double,
    val remarks: String = "",
    val status: ServiceAppointmentStatus = ServiceAppointmentStatus.PENDING
) {
    val formattedTimeRange: String
        get() = if (endTime.isNotBlank()) "$startTime - $endTime" else startTime

    val canCancel: Boolean
        get() = status == ServiceAppointmentStatus.PENDING || status == ServiceAppointmentStatus.CONFIRMED
}
