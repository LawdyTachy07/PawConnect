package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the BUSINESS table (Supabase table: "businesses").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class BusinessDto(
    @SerialName("business_id") val businessId: String? = null,  // B#### - set by database
    @SerialName("account_id") val accountId: String,  // UUID of the ACCOUNT (role 'Business')
    @SerialName("business_name") val businessName: String,
    @SerialName("business_type") val businessType: String,  // 'Shelter', 'Pet Shop', 'Veterinary Clinic', 'Grooming Centre'
    @SerialName("business_description") val businessDescription: String? = null,
    @SerialName("business_address") val businessAddress: String  // at least 10 characters
)
