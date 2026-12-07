package com.example.pawconnect.data.mapper

import com.example.pawconnect.data.remote.dto.AppointmentDto
import com.example.pawconnect.data.remote.dto.ServiceDto
import com.example.pawconnect.user.service.data.MalaysiaTime
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import com.example.pawconnect.user.service.data.UserServiceAppointment

fun AppointmentDto.toUserServiceAppointment(
    serviceDto: ServiceDto? = null,
    providerName: String = ""
): UserServiceAppointment = UserServiceAppointment(
    appointmentId = appointmentId ?: "",
    serviceId = serviceId,
    serviceName = serviceDto?.serviceName ?: "Service $serviceId",
    providerName = providerName,
    category = serviceDto?.category ?: "Others",
    appointmentDate = appointmentDate,
    startTime = MalaysiaTime.hhmm(startTime),
    endTime = endTime?.let { MalaysiaTime.hhmm(it) } ?: "",
    petName = petName,
    fee = bookedPrice ?: serviceDto?.price ?: 0.0,
    remarks = remarks ?: "",
    status = ServiceAppointmentStatus.fromLabel(appointmentStatus),
    cancelledBy = cancelledBy
)
