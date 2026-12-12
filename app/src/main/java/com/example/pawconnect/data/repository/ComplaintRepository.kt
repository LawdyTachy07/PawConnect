package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.ComplaintDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** COMPLAINT table - users complain about a business; the business updates the status. */
class ComplaintRepository {
    private val client = SupabaseClient.client

    // Upload evidence photo to Supabase Storage and return its public URL
    suspend fun uploadComplaintImage(imageBytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        val fileName = "complaint_${UserSession.userId ?: "user"}_${System.currentTimeMillis()}.jpg"
        val candidateBuckets = listOf("complaint_images", "pet_images", "product_images")
        var lastError: Exception? = null

        for (bucketName in candidateBuckets) {
            try {
                val bucket = client.storage.from(bucketName)
                bucket.upload(fileName, imageBytes) {
                    upsert = true
                }
                return@withContext Result.success(bucket.publicUrl(fileName))
            } catch (e: Exception) {
                lastError = e
                Log.w("ComplaintRepository", "Upload to bucket '$bucketName' failed: ${e.message}")
            }
        }
        Result.failure(Exception(friendlyError(lastError ?: Exception(), "Failed to upload evidence photo.")))
    }

    // Create: Submit a new complaint (FR 2.1, FR 2.2)
    suspend fun submitComplaint(complaint: ComplaintDto): Result<ComplaintDto> = withContext(Dispatchers.IO) {
        try {
            val saved = client.from("complaints")
                .insert(complaint) { select() }
                .decodeSingle<ComplaintDto>()
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("ComplaintRepository", "submitComplaint error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to submit complaint.")))
        }
    }

    // Read: Complaints filed by the logged-in user (FR 2.3)
    suspend fun fetchMyComplaints(): List<ComplaintDto> = withContext(Dispatchers.IO) {
        val uid = UserSession.userId ?: return@withContext emptyList()
        try {
            client.from("complaints")
                .select {
                    filter { eq("user_id", uid) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ComplaintDto>()
        } catch (e: Exception) {
            Log.e("ComplaintRepository", "fetchMyComplaints error: ${e.message}", e)
            emptyList()
        }
    }

    // Read: Complaints about the logged-in business (FR 2.3, RBAC)
    suspend fun fetchBusinessComplaints(businessId: String? = UserSession.businessId): List<ComplaintDto> =
        withContext(Dispatchers.IO) {
            if (businessId == null) return@withContext emptyList()
            try {
                client.from("complaints")
                    .select {
                        filter { eq("business_id", businessId) }
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<ComplaintDto>()
            } catch (e: Exception) {
                Log.e("ComplaintRepository", "fetchBusinessComplaints error: ${e.message}", e)
                emptyList()
            }
        }

    // Update: User edits their own Pending complaint details (FR 2.4)
    suspend fun updateComplaintDetails(
        complaintId: String,
        businessId: String,
        category: String,
        description: String,
        imageUrl: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val updated = client.from("complaints")
                .update({
                    set("business_id", businessId)
                    set("category", category)
                    set("description", description)
                    set("image_url", imageUrl)
                }) {
                    select()
                    filter {
                        eq("complaint_id", complaintId)
                        eq("complaint_status", "Pending")
                    }
                }
                .decodeList<ComplaintDto>()

            if (updated.isEmpty()) {
                throw IllegalStateException("Only your own Pending complaints can be edited.")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ComplaintRepository", "updateComplaintDetails error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update complaint.")))
        }
    }

    // Update: Business updates complaint status ('Pending', 'In Review', 'Resolved' or 'Dismissed') (FR 2.5)
    suspend fun updateStatus(complaintId: String, status: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val updated = client.from("complaints")
                .update({ set("complaint_status", status) }) {
                    select()
                    filter { eq("complaint_id", complaintId) }
                }
                .decodeList<ComplaintDto>()

            if (updated.isEmpty()) {
                throw IllegalStateException("Could not update complaint status.")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ComplaintRepository", "updateStatus error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update complaint.")))
        }
    }

    // Delete: User withdraws / deletes their own Pending complaint (FR 2.6)
    suspend fun deleteComplaint(complaintId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uid = UserSession.userId
            val deleted = client.from("complaints")
                .delete {
                    select()
                    filter {
                        eq("complaint_id", complaintId)
                        eq("complaint_status", "Pending")
                        if (!uid.isNullOrBlank()) {
                            eq("user_id", uid)
                        }
                    }
                }
                .decodeList<ComplaintDto>()

            if (deleted.isEmpty()) {
                throw IllegalStateException("Unable to withdraw complaint. Only Pending complaints can be withdrawn (check Supabase DELETE policy if issue persists).")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ComplaintRepository", "deleteComplaint error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to withdraw complaint.")))
        }
    }
}