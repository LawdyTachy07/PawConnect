package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AdoptionApplicationDto
import com.example.pawconnect.data.remote.dto.PetDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** ADOPTION_APPLICATION table - users apply, the pet's business approves or rejects. */
class AdoptionRepository {
    private val client = SupabaseClient.client

    // Fails with "This pet is no longer available for adoption." if the pet is not Available
    suspend fun submitApplication(application: AdoptionApplicationDto): Result<AdoptionApplicationDto> =
        withContext(Dispatchers.IO) {
            try {
                val saved = client.from("adoption_applications")
                    .insert(application) { select() }
                    .decodeSingle<AdoptionApplicationDto>()
                Result.success(saved)
            } catch (e: Exception) {
                Log.e("AdoptionRepository", "submitApplication error: ${e.message}", e)
                Result.failure(Exception(friendlyError(e, "Failed to submit application.")))
            }
        }

    // Applications of the logged-in user
    suspend fun fetchMyApplications(): List<AdoptionApplicationDto> = withContext(Dispatchers.IO) {
        val uid = UserSession.userId ?: return@withContext emptyList()
        try {
            client.from("adoption_applications")
                .select {
                    filter { eq("user_id", uid) }
                    order("submitted_at", Order.DESCENDING)
                }
                .decodeList<AdoptionApplicationDto>()
        } catch (e: Exception) {
            Log.e("AdoptionRepository", "fetchMyApplications error: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun fetchApplicationsForPet(petId: String): List<AdoptionApplicationDto> = withContext(Dispatchers.IO) {
        try {
            client.from("adoption_applications")
                .select {
                    filter { eq("pet_id", petId) }
                    order("submitted_at", Order.DESCENDING)
                }
                .decodeList<AdoptionApplicationDto>()
        } catch (e: Exception) {
            Log.e("AdoptionRepository", "fetchApplicationsForPet error: ${e.message}", e)
            emptyList()
        }
    }

    // Applications for all pets of the logged-in business
    suspend fun fetchBusinessApplications(businessId: String? = UserSession.businessId): List<AdoptionApplicationDto> =
        withContext(Dispatchers.IO) {
            if (businessId == null) return@withContext emptyList()
            try {
                val petIds = client.from("pets")
                    .select { filter { eq("business_id", businessId) } }
                    .decodeList<PetDto>()
                    .mapNotNull { it.petId }
                if (petIds.isEmpty()) return@withContext emptyList()

                client.from("adoption_applications")
                    .select {
                        filter { isIn("pet_id", petIds) }
                        order("submitted_at", Order.DESCENDING)
                    }
                    .decodeList<AdoptionApplicationDto>()
            } catch (e: Exception) {
                Log.e("AdoptionRepository", "fetchBusinessApplications error: ${e.message}", e)
                emptyList()
            }
        }

    // Business approves or rejects. When approved, the pet is marked 'Adopted' too.
    suspend fun reviewApplication(
        application: AdoptionApplicationDto,
        approve: Boolean,
        markPetAdopted: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val id = application.applicationId ?: throw IllegalStateException("Application ID is missing.")
            val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                .apply { timeZone = TimeZone.getTimeZone("UTC") }
                .format(Date())
            client.from("adoption_applications")
                .update({
                    set("application_status", if (approve) "Approved" else "Rejected")
                    set("reviewed_at", now)
                }) { filter { eq("application_id", id) } }

            if (approve && markPetAdopted) {
                client.from("pets")
                    .update({ set("adoption_status", "Adopted") }) { filter { eq("pet_id", application.petId) } }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("AdoptionRepository", "reviewApplication error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update application.")))
        }
    }

    suspend fun updateApplication(application: AdoptionApplicationDto): Result<AdoptionApplicationDto> =
        withContext(Dispatchers.IO) {
            try {
                val id = application.applicationId ?: throw IllegalStateException("Application ID is missing.")
                val saved = client.from("adoption_applications")
                    .update(application) {
                        select()
                        filter { eq("application_id", id) }
                    }
                    .decodeSingle<AdoptionApplicationDto>()
                Result.success(saved)
            } catch (e: Exception) {
                Log.e("AdoptionRepository", "updateApplication error: ${e.message}", e)
                Result.failure(Exception(friendlyError(e, "Failed to update application.")))
            }
        }

    suspend fun withdrawApplication(applicationId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                client.from("adoption_applications")
                    .delete { filter { eq("application_id", applicationId) } }
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e("AdoptionRepository", "withdrawApplication error: ${e.message}", e)
                Result.failure(Exception(friendlyError(e, "Failed to withdraw application.")))
            }
        }
}
