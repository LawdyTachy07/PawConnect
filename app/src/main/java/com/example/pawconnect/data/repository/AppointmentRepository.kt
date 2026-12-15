package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AppointmentDto
import com.example.pawconnect.data.remote.dto.OpenSlotDto
import com.example.pawconnect.data.remote.dto.ServiceDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class AppointmentRepository {
    private val client = SupabaseClient.client

    suspend fun fetchOpenSlots(serviceId: String, date: String, excludeAppointmentId: String? = null): Result<List<OpenSlotDto>> =
        withContext(Dispatchers.IO) {
            try {
                val slots = client.postgrest
                    .rpc("open_slots", buildJsonObject {
                        put("p_service_id", serviceId)
                        put("p_date", date)
                        if (excludeAppointmentId != null) put("p_exclude_appointment_id", excludeAppointmentId)
                    })
                    .decodeList<OpenSlotDto>()
                Result.success(slots)
            } catch (e: Exception) {
                Log.e("AppointmentRepository", "fetchOpenSlots error: ${e.message}", e)
                Result.failure(Exception(friendlyError(e, "Could not load time slots.")))
            }
        }

    suspend fun bookAppointment(appointment: AppointmentDto): Result<AppointmentDto> = withContext(Dispatchers.IO) {
        try {
            val saved = client.from("appointments")
                .insert(appointment.copy(appointmentId = null, appointmentStatus = null)) { select() }
                .decodeSingle<AppointmentDto>()
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("AppointmentRepository", "bookAppointment error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to book appointment.")))
        }
    }

    suspend fun rescheduleAppointment(appointmentId: String, date: String, startTime: String): Result<AppointmentDto> =
        withContext(Dispatchers.IO) {
            try {
                val saved = client.from("appointments")
                    .update({
                        set("appointment_date", date)
                        set("start_time", startTime)
                    }) {
                        select()
                        filter { eq("appointment_id", appointmentId) }
                    }
                    .decodeList<AppointmentDto>()
                    .firstOrNull() ?: throw IllegalStateException("Appointment not found or you are not allowed to change it.")
                Result.success(saved)
            } catch (e: Exception) {
                Log.e("AppointmentRepository", "rescheduleAppointment error: ${e.message}", e)
                Result.failure(Exception(friendlyError(e, "Failed to reschedule appointment.")))
            }
        }

    suspend fun expireUnconfirmedAppointments() = withContext(Dispatchers.IO) {
        try {
            client.postgrest.rpc("expire_pending_appointments")
        } catch (e: Exception) {
            Log.e("AppointmentRepository", "expireUnconfirmedAppointments error: ${e.message}", e)
        }
    }

    suspend fun fetchMyAppointments(): List<AppointmentDto> = withContext(Dispatchers.IO) {
        val uid = UserSession.userId ?: return@withContext emptyList()
        expireUnconfirmedAppointments()
        try {
            client.from("appointments")
                .select {
                    filter { eq("user_id", uid) }
                    order("appointment_date", Order.DESCENDING)
                    order("start_time", Order.DESCENDING)
                }
                .decodeList<AppointmentDto>()
        } catch (e: Exception) {
            Log.e("AppointmentRepository", "fetchMyAppointments error: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun fetchBusinessAppointments(businessId: String? = UserSession.businessId): List<AppointmentDto> =
        withContext(Dispatchers.IO) {
            if (businessId == null) return@withContext emptyList()
            expireUnconfirmedAppointments()
            try {
                val serviceIds = client.from("services")
                    .select { filter { eq("business_id", businessId) } }
                    .decodeList<ServiceDto>()
                    .mapNotNull { it.serviceId }
                if (serviceIds.isEmpty()) return@withContext emptyList()

                client.from("appointments")
                    .select {
                        filter { isIn("service_id", serviceIds) }
                        order("appointment_date", Order.ASCENDING)
                        order("start_time", Order.ASCENDING)
                    }
                    .decodeList<AppointmentDto>()
            } catch (e: Exception) {
                Log.e("AppointmentRepository", "fetchBusinessAppointments error: ${e.message}", e)
                emptyList()
            }
        }

    suspend fun updateStatus(appointmentId: String, status: String): Result<AppointmentDto> = withContext(Dispatchers.IO) {
        try {
            val saved = client.from("appointments")
                .update({ set("appointment_status", status) }) {
                    select()
                    filter { eq("appointment_id", appointmentId) }
                }
                .decodeList<AppointmentDto>()
                .firstOrNull() ?: throw IllegalStateException("Appointment not found or you are not allowed to change it.")
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("AppointmentRepository", "updateStatus error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update appointment.")))
        }
    }

    suspend fun cancelAppointment(appointmentId: String): Result<AppointmentDto> = updateStatus(appointmentId, "Cancelled")
}
