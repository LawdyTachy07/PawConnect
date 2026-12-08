package com.example.pawconnect.data.mapper

import com.example.pawconnect.business.service.data.BusinessService
import com.example.pawconnect.data.remote.dto.ServiceDto
import com.example.pawconnect.user.service.data.MalaysiaTime
import com.example.pawconnect.user.service.data.UserService

fun ServiceDto.toBusinessService(): BusinessService = BusinessService(
    id = serviceId ?: "",
    name = serviceName,
    category = category,
    description = description ?: "",
    durationMinutes = durationMinutes,
    fee = price,
    capacity = capacity,
    availableDays = availableDays,
    startTime = MalaysiaTime.hhmm(startTime),
    endTime = MalaysiaTime.hhmm(endTime),
    isActive = isActive ?: true,
    imageUrl = imageUrl
)

// isActive stays null, so editing a service never changes whether it is active
fun BusinessService.toServiceDto(businessId: String, uploadedImageUrl: String? = null): ServiceDto = ServiceDto(
    serviceId = id.ifBlank { null },
    businessId = businessId,
    serviceName = name,
    category = category,
    description = description,
    price = fee,
    durationMinutes = durationMinutes,
    capacity = capacity,
    availableDays = MalaysiaTime.DAY_CODES.filter { it in availableDays },
    startTime = "$startTime:00",
    endTime = "$endTime:00",
    imageUrl = uploadedImageUrl ?: imageUrl ?: imageUri
)

fun ServiceDto.toUserService(providerName: String): UserService = UserService(
    id = serviceId ?: "",
    businessId = businessId,
    name = serviceName,
    providerName = providerName,
    category = category,
    description = description ?: "",
    durationMinutes = durationMinutes,
    fee = price,
    capacity = capacity,
    availableDays = availableDays,
    startTime = MalaysiaTime.hhmm(startTime),
    endTime = MalaysiaTime.hhmm(endTime),
    imageUrl = imageUrl
)
