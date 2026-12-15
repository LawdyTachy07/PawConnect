package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AdoptionApplicationDto(
    @SerialName("application_id") val applicationId: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("pet_id") val petId: String,
    @SerialName("applicant_name") val applicantName: String,
    @SerialName("contact_no") val contactNo: String,
    @SerialName("housing_type") val housingType: String,
    @SerialName("adoption_reason") val adoptionReason: String,
    @SerialName("application_status") val applicationStatus: String? = null,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null
)
