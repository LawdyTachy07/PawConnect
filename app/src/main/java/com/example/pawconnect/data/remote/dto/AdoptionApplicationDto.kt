package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the ADOPTION_APPLICATION table (Supabase table: "adoption_applications").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class AdoptionApplicationDto(
    @SerialName("application_id") val applicationId: String? = null,  // AA#### - set by database
    @SerialName("user_id") val userId: String,
    @SerialName("pet_id") val petId: String,  // pet must be 'Available'
    @SerialName("applicant_name") val applicantName: String,
    @SerialName("contact_no") val contactNo: String,
    @SerialName("housing_type") val housingType: String,  // 'Landed House', 'Apartment', 'Condominium', 'Others'
    @SerialName("adoption_reason") val adoptionReason: String,  // 10-500 characters
    @SerialName("application_status") val applicationStatus: String? = null,  // 'Pending' (default), 'Approved', 'Rejected'
    @SerialName("submitted_at") val submittedAt: String? = null,  // set by database
    @SerialName("reviewed_at") val reviewedAt: String? = null  // set when approved / rejected
)
