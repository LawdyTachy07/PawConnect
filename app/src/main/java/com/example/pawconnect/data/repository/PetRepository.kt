package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.PetDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PET table - pet listings added by shelters / businesses. */
class PetRepository {
    private val client = SupabaseClient.client

    // Pets that can be adopted, optional animal type / size filter
    suspend fun fetchAvailablePets(animalType: String? = null, size: String? = null): List<PetDto> =
        withContext(Dispatchers.IO) {
            try {
                client.from("pets")
                    .select {
                        filter {
                            eq("adoption_status", "Available")
                            if (animalType != null) eq("animal_type", animalType)
                            if (size != null) eq("size", size)
                        }
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<PetDto>()
            } catch (e: Exception) {
                Log.e("PetRepository", "fetchAvailablePets error: ${e.message}", e)
                emptyList()
            }
        }

    suspend fun fetchPetById(petId: String): PetDto? = withContext(Dispatchers.IO) {
        try {
            client.from("pets")
                .select { filter { eq("pet_id", petId) } }
                .decodeSingle<PetDto>()
        } catch (e: Exception) {
            Log.e("PetRepository", "fetchPetById error for $petId: ${e.message}", e)
            null
        }
    }

    suspend fun fetchPetsByIds(petIds: List<String>): List<PetDto> = withContext(Dispatchers.IO) {
        if (petIds.isEmpty()) return@withContext emptyList()
        try {
            client.from("pets")
                .select {
                    filter { isIn("pet_id", petIds) }
                }
                .decodeList<PetDto>()
        } catch (e: Exception) {
            Log.e("PetRepository", "fetchPetsByIds error: ${e.message}", e)
            emptyList()
        }
    }

    // All pets of the logged-in business (any status)
    suspend fun fetchMyPets(businessId: String? = UserSession.businessId): List<PetDto> =
        withContext(Dispatchers.IO) {
            if (businessId == null) return@withContext emptyList()
            try {
                client.from("pets")
                    .select {
                        filter { eq("business_id", businessId) }
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<PetDto>()
            } catch (e: Exception) {
                Log.e("PetRepository", "fetchMyPets error: ${e.message}", e)
                emptyList()
            }
        }

    // Leave petId null - the database creates P####
    suspend fun addPet(pet: PetDto): Result<PetDto> = withContext(Dispatchers.IO) {
        try {
            Result.success(client.from("pets").insert(pet) { select() }.decodeSingle<PetDto>())
        } catch (e: Exception) {
            Log.e("PetRepository", "addPet error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to add pet.")))
        }
    }

    suspend fun updatePet(pet: PetDto): Result<PetDto> = withContext(Dispatchers.IO) {
        try {
            val petId = pet.petId ?: throw IllegalStateException("Pet ID is missing.")
            val saved = client.from("pets")
                .update(pet) {
                    select()
                    filter { eq("pet_id", petId) }
                }
                .decodeList<PetDto>()
                .firstOrNull() ?: throw IllegalStateException("Pet not found or you are not allowed to edit it.")
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("PetRepository", "updatePet error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update pet.")))
        }
    }

    // 'Available', 'Pending' or 'Adopted'
    suspend fun updateAdoptionStatus(petId: String, status: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            client.from("pets")
                .update({ set("adoption_status", status) }) { filter { eq("pet_id", petId) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("PetRepository", "updateAdoptionStatus error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update pet status.")))
        }
    }

    suspend fun deletePet(petId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            client.from("pets").delete { filter { eq("pet_id", petId) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("PetRepository", "deletePet error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to delete pet.")))
        }
    }

    suspend fun uploadPetImage(imageBytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        try {
            val fileName = "pet_${System.currentTimeMillis()}.jpg"
            val bucket = client.storage.from("pet_images")
            bucket.upload(fileName, imageBytes) {
                upsert = true
            }
            val publicUrl = bucket.publicUrl(fileName)
            Result.success(publicUrl)
        } catch (e: Exception) {
            Log.e("PetRepository", "uploadPetImage error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to upload pet image.")))
        }
    }
}
