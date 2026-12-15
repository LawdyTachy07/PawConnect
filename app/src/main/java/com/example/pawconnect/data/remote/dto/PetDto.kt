package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PetDto(
    @SerialName("pet_id") val petId: String? = null,
    @SerialName("business_id") val businessId: String,
    @SerialName("pet_name") val petName: String,
    @SerialName("animal_type") val animalType: String,
    @SerialName("breed") val breed: String? = null,
    @SerialName("age") val age: Double,
    @SerialName("gender") val gender: String,
    @SerialName("size") val size: String,
    @SerialName("health_status") val healthStatus: String,
    @SerialName("vaccination_status") val vaccinationStatus: String,
    @SerialName("description") val description: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("adoption_status") val adoptionStatus: String? = null,
    @SerialName("pet_area") val petArea: String? = null,
    @SerialName("pickup_address") val pickupAddress: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)
