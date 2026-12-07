package com.example.pawconnect.user.adopt.data

import android.content.Context
import com.example.pawconnect.business.listings.data.PetPrefs

/**
 * Represents a pet available for adoption.
 */
data class Pet(
    val id: String = "",
    val businessId: String = "",
    val name: String = "",
    val breed: String = "",
    val age: Int = 0,
    val gender: String = "",
    val healthStatus: String = "",
    val status: String = "Ready to adopt",
    val imageUrl: String = "",
    val idealSpace: String = "Apartment",
    val activityLevel: String = "Medium",
    val location: String = "",
    val description: String = "",
    val shelterName: String = "",
    val shelterAddress: String = "",
    val petArea: String? = null,
    val pickupAddress: String? = null,
    val useCustomPickup: Boolean = false,
    val customPickupAddress: String = ""
)

/**
 * Resolves effective pickup address: custom pickup address if set, else fallback shelter/business address.
 */
fun Pet.getEffectivePickupAddress(context: Context? = null): String {
    val cloudPickup = pickupAddress?.takeIf { it.isNotBlank() }
    if (cloudPickup != null) return cloudPickup

    if (context != null && id.isNotBlank()) {
        val useCustom = PetPrefs.getUseCustomPickup(context, id, useCustomPickup)
        val customAddr = PetPrefs.getCustomPickupAddress(context, id, customPickupAddress)
        if (useCustom && customAddr.isNotBlank()) return customAddr
    } else if (useCustomPickup && customPickupAddress.isNotBlank()) {
        return customPickupAddress
    }

    return if (shelterAddress.isNotBlank()) shelterAddress else if (location.isNotBlank()) location else "Malaysia"
}

/**
 * Represents an adopter's lifestyle profile used for compatibility matching.
 */
data class AdopterProfile(
    val housingType: String = "Apartment",
    val dailyFreeHours: Int = 1,
    val hasExperience: Boolean = false,
    val hasCompletedQuiz: Boolean = false
)

/**
 * Represents an adoption application submitted by a user.
 */
data class AdoptionApplication(
    val id: String = "",
    val petId: String = "",
    val userId: String = "",
    val applicantName: String = "",
    val contactNo: String = "",
    val applicantEmail: String = "",
    val applicantAddress: String = "",
    val housingType: String = "",
    val dailyFreeHours: Int = 0,
    val hasExperience: Boolean = false,
    val matchScore: Int = 0,
    val notes: String = "",
    val status: String = "Pending"
)
