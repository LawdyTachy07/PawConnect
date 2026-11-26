package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the USER_PREFERENCE table (Supabase table: "user_preferences").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class UserPreferenceDto(
    @SerialName("preference_id") val preferenceId: String? = null,  // UP#### - set by database
    @SerialName("user_id") val userId: String,
    @SerialName("preferred_animal_type") val preferredAnimalType: String? = null,  // 'Dog', 'Cat', 'Rabbit', 'Bird', 'Hamster', 'Other'
    @SerialName("preferred_breed") val preferredBreed: String? = null,
    @SerialName("min_age") val minAge: Double? = null,  // years, 0.0-30.0
    @SerialName("max_age") val maxAge: Double? = null,  // years, 0.0-30.0
    @SerialName("preferred_size") val preferredSize: String? = null,  // 'Small', 'Medium', 'Large'
    @SerialName("updated_at") val updatedAt: String? = null  // set by database
)
