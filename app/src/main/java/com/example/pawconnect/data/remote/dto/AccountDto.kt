package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the ACCOUNT table (Supabase table: "accounts").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class AccountDto(
    @SerialName("account_id") val accountId: String,  // UUID from Supabase Auth (auth.users.id)
    @SerialName("email") val email: String,
    @SerialName("phone_no") val phoneNo: String,  // digits, optional leading +, 9-15 characters
    @SerialName("role") val role: String,  // 'User' or 'Business'
    @SerialName("profile_image_url") val profileImageUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null,  // set by database
    @SerialName("updated_at") val updatedAt: String? = null  // set by database
)
