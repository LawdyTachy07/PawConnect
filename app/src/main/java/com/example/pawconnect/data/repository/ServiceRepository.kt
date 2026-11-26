package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.ServiceDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** SERVICE table - pet-care services (grooming, vet, boarding, training ...). */
class ServiceRepository {
    private val client = SupabaseClient.client

    suspend fun fetchServices(search: String? = null, category: String? = null): List<ServiceDto> =
        withContext(Dispatchers.IO) {
            try {
                client.from("services")
                    .select {
                        filter {
                            if (!search.isNullOrBlank()) ilike("service_name", "%${search.trim()}%")
                            if (category != null) eq("category", category)
                        }
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<ServiceDto>()
            } catch (e: Exception) {
                Log.e("ServiceRepository", "fetchServices error: ${e.message}", e)
                emptyList()
            }
        }

    suspend fun fetchServiceById(serviceId: String): ServiceDto? = withContext(Dispatchers.IO) {
        try {
            client.from("services")
                .select { filter { eq("service_id", serviceId) } }
                .decodeSingle<ServiceDto>()
        } catch (e: Exception) {
            Log.e("ServiceRepository", "fetchServiceById error for $serviceId: ${e.message}", e)
            null
        }
    }

    suspend fun fetchMyServices(businessId: String? = UserSession.businessId): List<ServiceDto> =
        withContext(Dispatchers.IO) {
            if (businessId == null) return@withContext emptyList()
            try {
                client.from("services")
                    .select {
                        filter { eq("business_id", businessId) }
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<ServiceDto>()
            } catch (e: Exception) {
                Log.e("ServiceRepository", "fetchMyServices error: ${e.message}", e)
                emptyList()
            }
        }

    // Leave serviceId null - the database creates S####
    suspend fun addService(service: ServiceDto): Result<ServiceDto> = withContext(Dispatchers.IO) {
        try {
            Result.success(client.from("services").insert(service) { select() }.decodeSingle<ServiceDto>())
        } catch (e: Exception) {
            Log.e("ServiceRepository", "addService error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to add service.")))
        }
    }

    suspend fun updateService(service: ServiceDto): Result<ServiceDto> = withContext(Dispatchers.IO) {
        try {
            val serviceId = service.serviceId ?: throw IllegalStateException("Service ID is missing.")
            val saved = client.from("services")
                .update(service) {
                    select()
                    filter { eq("service_id", serviceId) }
                }
                .decodeList<ServiceDto>()
                .firstOrNull() ?: throw IllegalStateException("Service not found or you are not allowed to edit it.")
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("ServiceRepository", "updateService error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update service.")))
        }
    }

    suspend fun deleteService(serviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            client.from("services").delete { filter { eq("service_id", serviceId) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ServiceRepository", "deleteService error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to delete service.")))
        }
    }
}
