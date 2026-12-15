package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserPreferenceDto(
    @SerialName("preference_id") val preferenceId: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("preferred_animal_type") val preferredAnimalType: String? = null,
    @SerialName("preferred_breed") val preferredBreed: String? = null,
    @SerialName("min_age") val minAge: Double? = null,
    @SerialName("max_age") val maxAge: Double? = null,
    @SerialName("preferred_size") val preferredSize: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)
