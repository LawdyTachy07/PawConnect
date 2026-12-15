package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AppointmentDto
import com.example.pawconnect.data.remote.dto.ServiceDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class ServiceRepository {
    private val client = SupabaseClient.client

    enum class RemoveResult { DELETED, DEACTIVATED }

    suspend fun fetchServices(search: String? = null, category: String? = null): List<ServiceDto> =
        withContext(Dispatchers.IO) {
            try {
                client.from("services")
                    .select {
                        filter {
                            eq("is_active", true)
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

    suspend fun fetchServicesByIds(serviceIds: List<String>): List<ServiceDto> = withContext(Dispatchers.IO) {
        if (serviceIds.isEmpty()) return@withContext emptyList()
        try {
            client.from("services")
                .select { filter { isIn("service_id", serviceIds) } }
                .decodeList<ServiceDto>()
        } catch (e: Exception) {
            Log.e("ServiceRepository", "fetchServicesByIds error: ${e.message}", e)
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

    suspend fun fetchAppointmentsOutsideSchedule(serviceId: String): List<AppointmentDto> = withContext(Dispatchers.IO) {
        try {
            client.postgrest
                .rpc("appointments_outside_schedule", buildJsonObject { put("p_service_id", serviceId) })
                .decodeList<AppointmentDto>()
        } catch (e: Exception) {
            Log.e("ServiceRepository", "fetchAppointmentsOutsideSchedule error: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun removeService(serviceId: String): Result<RemoveResult> = withContext(Dispatchers.IO) {
        try {
            val outcome = client.postgrest
                .rpc("remove_service", buildJsonObject { put("p_service_id", serviceId) })
                .decodeAs<String>()
            Result.success(if (outcome == "deactivated") RemoveResult.DEACTIVATED else RemoveResult.DELETED)
        } catch (e: Exception) {
            Log.e("ServiceRepository", "removeService error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to remove service.")))
        }
    }
}
