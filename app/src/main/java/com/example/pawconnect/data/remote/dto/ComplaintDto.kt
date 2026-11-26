package com.example.pawconnect.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of the COMPLAINT table (Supabase table: "complaints").
 * Fields that are `null` are left out when inserting, so the database fills them in.
 */
@Serializable
data class ComplaintDto(
    @SerialName("complaint_id") val complaintId: String? = null,  // C#### - set by database
    @SerialName("user_id") val userId: String,
    @SerialName("business_id") val businessId: String,
    @SerialName("category") val category: String,  // 'Service Quality', 'Product Quality', 'Adoption Process', 'Staff Behaviour', 'Others'
    @SerialName("description") val description: String,  // 10-1000 characters
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("complaint_status") val complaintStatus: String? = null,  // 'Pending' (default), 'In Review', 'Resolved', 'Dismissed'
    @SerialName("created_at") val createdAt: String? = null,  // set by database
    @SerialName("updated_at") val updatedAt: String? = null  // set by database
)
