package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.ComplaintDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** COMPLAINT table - users complain about a business; the business updates the status. */
class ComplaintRepository {
    private val client = SupabaseClient.client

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

    // Complaints filed by the logged-in user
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

    // Complaints about the logged-in business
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

    // 'Pending', 'In Review', 'Resolved' or 'Dismissed'
    suspend fun updateStatus(complaintId: String, status: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            client.from("complaints")
                .update({ set("complaint_status", status) }) { filter { eq("complaint_id", complaintId) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ComplaintRepository", "updateStatus error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update complaint.")))
        }
    }
}
