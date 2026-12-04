package com.example.pawconnect.data.mapper

import com.example.pawconnect.business.service.data.BusinessService
import com.example.pawconnect.data.remote.dto.ServiceDto
import com.example.pawconnect.user.service.data.UserService

fun ServiceDto.toBusinessService(): BusinessService = BusinessService(
    id = serviceId ?: "",
    name = serviceName,
    category = category,
    description = description ?: "",
    durationMinutes = durationMinutes,
    fee = price,
    availableDays = availableDays,
    startTime = startTime,
    endTime = endTime,
    imageUrl = imageUrl
)

fun BusinessService.toServiceDto(businessId: String, uploadedImageUrl: String? = null): ServiceDto = ServiceDto(
    serviceId = id.ifBlank { null },
    businessId = businessId,
    serviceName = name,
    category = category,
    description = description,
    price = fee,
    durationMinutes = durationMinutes,
    availableDays = availableDays,
    startTime = startTime,
    endTime = endTime,
    imageUrl = uploadedImageUrl ?: imageUrl ?: imageUri
)

fun ServiceDto.toUserService(providerName: String = "PawConnect Care Partner"): UserService = UserService(
    id = serviceId ?: "",
    businessId = businessId,
    name = serviceName,
    providerName = providerName,
    category = category,
    description = description ?: "",
    durationMinutes = durationMinutes,
    fee = price,
    availableDays = availableDays,
    startTime = startTime,
    endTime = endTime,
    imageUrl = imageUrl
)
