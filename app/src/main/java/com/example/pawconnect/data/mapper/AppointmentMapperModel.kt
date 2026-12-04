package com.example.pawconnect.data.mapper

import com.example.pawconnect.data.remote.dto.AppointmentDto
import com.example.pawconnect.data.remote.dto.ServiceDto
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import com.example.pawconnect.user.service.data.UserServiceAppointment

fun AppointmentDto.toUserServiceAppointment(
    serviceDto: ServiceDto? = null,
    providerName: String = "PawConnect Care Partner"
): UserServiceAppointment {
    val statusEnum = when (appointmentStatus?.lowercase()) {
        "confirmed" -> ServiceAppointmentStatus.CONFIRMED
        "completed" -> ServiceAppointmentStatus.COMPLETED
        "cancelled" -> ServiceAppointmentStatus.CANCELLED
        else -> ServiceAppointmentStatus.PENDING
    }

    return UserServiceAppointment(
        appointmentId = appointmentId ?: "AP0000",
        serviceId = serviceId,
        serviceName = serviceDto?.serviceName ?: "Care Service #$serviceId",
        providerName = providerName,
        category = serviceDto?.category ?: "Grooming",
        appointmentDate = appointmentDate,
        startTime = startTime,
        endTime = endTime ?: "",
        fee = serviceDto?.price ?: 0.0,
        remarks = remarks ?: "",
        status = statusEnum
    )
}

fun UserServiceAppointment.toAppointmentDto(userId: String): AppointmentDto = AppointmentDto(
    appointmentId = appointmentId.ifBlank { null },
    userId = userId,
    serviceId = serviceId,
    appointmentDate = appointmentDate,
    startTime = startTime,
    endTime = endTime.ifBlank { null },
    appointmentStatus = status.label,
    remarks = remarks
)
