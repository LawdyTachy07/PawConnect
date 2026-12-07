package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the PET table (Supabase table: "pets").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class PetDto(
    @SerialName("pet_id") val petId: String? = null,  // P#### - set by database
    @SerialName("business_id") val businessId: String,
    @SerialName("pet_name") val petName: String,
    @SerialName("animal_type") val animalType: String,  // 'Dog', 'Cat', 'Rabbit', 'Bird', 'Hamster', 'Other'
    @SerialName("breed") val breed: String? = null,
    @SerialName("age") val age: Double,  // years, e.g. 0.5 = six months
    @SerialName("gender") val gender: String,  // 'Male' or 'Female'
    @SerialName("size") val size: String,  // 'Small', 'Medium', 'Large'
    @SerialName("health_status") val healthStatus: String,  // 'Healthy', 'Under Treatment', 'Special Needs'
    @SerialName("vaccination_status") val vaccinationStatus: String,  // 'Fully Vaccinated', 'Partially Vaccinated', 'Not Vaccinated'
    @SerialName("description") val description: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("adoption_status") val adoptionStatus: String? = null,  // 'Available' (default), 'Pending', 'Adopted'
    @SerialName("pet_area") val petArea: String? = null,
    @SerialName("pickup_address") val pickupAddress: String? = null,
    @SerialName("created_at") val createdAt: String? = null  // set by database
)
