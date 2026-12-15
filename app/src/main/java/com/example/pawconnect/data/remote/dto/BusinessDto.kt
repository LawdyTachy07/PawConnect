package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BusinessDto(
    @SerialName("business_id") val businessId: String? = null,
    @SerialName("account_id") val accountId: String,
    @SerialName("business_name") val businessName: String,
    @SerialName("business_type") val businessType: String,
    @SerialName("business_description") val businessDescription: String? = null,
    @SerialName("business_address") val businessAddress: String
)
