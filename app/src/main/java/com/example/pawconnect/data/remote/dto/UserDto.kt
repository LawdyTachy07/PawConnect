package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the USER table (Supabase table: "users").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class UserDto(
    @SerialName("user_id") val userId: String? = null,  // U#### - set by database
    @SerialName("account_id") val accountId: String,  // UUID of the ACCOUNT (role 'User')
    @SerialName("full_name") val fullName: String,
    @SerialName("date_of_birth") val dateOfBirth: String,  // YYYY-MM-DD, at least 18 years old
    @SerialName("address") val address: String  // at least 10 characters
)
