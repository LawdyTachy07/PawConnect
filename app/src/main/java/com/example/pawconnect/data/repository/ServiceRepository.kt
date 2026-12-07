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

/** SERVICE table - Module 7: Service Listing Management. */
class ServiceRepository {
    private val client = SupabaseClient.client

    /** Result of removing a service (FR 7.5). */
    enum class RemoveResult { DELETED, DEACTIVATED }

    // FR 7.3: Users only see active services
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

    // A business sees all its services, including deactivated ones (kept for booking history)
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

    // FR 7.1 - leave serviceId null, the database creates S####
    suspend fun addService(service: ServiceDto): Result<ServiceDto> = withContext(Dispatchers.IO) {
        try {
            Result.success(client.from("services").insert(service) { select() }.decodeSingle<ServiceDto>())
        } catch (e: Exception) {
            Log.e("ServiceRepository", "addService error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to add service.")))
        }
    }

    // FR 7.4 - existing bookings keep their own end time and booked price, so changes only affect new bookings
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

    // FR 7.4 - upcoming bookings that no longer fit the service's days or hours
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

    // FR 7.5 - deleted if never booked, deactivated if it has history, refused while it has upcoming bookings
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
