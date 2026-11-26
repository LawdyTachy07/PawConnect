package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AppointmentDto
import com.example.pawconnect.data.remote.dto.BookedSlotDto
import com.example.pawconnect.data.remote.dto.ServiceDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** APPOINTMENT table - Unique Feature 4: Smart Appointment Scheduling. */
class AppointmentRepository {
    private val client = SupabaseClient.client

    // Time slots already taken for a service on a date (YYYY-MM-DD) - use it to grey out busy times
    suspend fun fetchBookedSlots(serviceId: String, date: String): List<BookedSlotDto> = withContext(Dispatchers.IO) {
        try {
            client.postgrest
                .rpc("booked_slots", buildJsonObject {
                    put("p_service_id", serviceId)
                    put("p_date", date)
                })
                .decodeList<BookedSlotDto>()
        } catch (e: Exception) {
            Log.e("AppointmentRepository", "fetchBookedSlots error: ${e.message}", e)
            emptyList()
        }
    }

    // The database sets end_time and rejects a past date, a closed day, a time outside
    // opening hours, or a clash ("This time slot is already booked. Please choose another time.")
    suspend fun bookAppointment(appointment: AppointmentDto): Result<AppointmentDto> = withContext(Dispatchers.IO) {
        try {
            val saved = client.from("appointments")
                .insert(appointment) { select() }
                .decodeSingle<AppointmentDto>()
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("AppointmentRepository", "bookAppointment error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to book appointment.")))
        }
    }

    // Appointments of the logged-in user
    suspend fun fetchMyAppointments(): List<AppointmentDto> = withContext(Dispatchers.IO) {
        val uid = UserSession.userId ?: return@withContext emptyList()
        try {
            client.from("appointments")
                .select {
                    filter { eq("user_id", uid) }
                    order("appointment_date", Order.DESCENDING)
                }
                .decodeList<AppointmentDto>()
        } catch (e: Exception) {
            Log.e("AppointmentRepository", "fetchMyAppointments error: ${e.message}", e)
            emptyList()
        }
    }

    // Appointments for all services of the logged-in business
    suspend fun fetchBusinessAppointments(businessId: String? = UserSession.businessId): List<AppointmentDto> =
        withContext(Dispatchers.IO) {
            if (businessId == null) return@withContext emptyList()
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
                    }
                    .decodeList<AppointmentDto>()
            } catch (e: Exception) {
                Log.e("AppointmentRepository", "fetchBusinessAppointments error: ${e.message}", e)
                emptyList()
            }
        }

    // 'Pending', 'Confirmed', 'Completed' or 'Cancelled'
    suspend fun updateStatus(appointmentId: String, status: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            client.from("appointments")
                .update({ set("appointment_status", status) }) { filter { eq("appointment_id", appointmentId) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("AppointmentRepository", "updateStatus error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update appointment.")))
        }
    }

    suspend fun cancelAppointment(appointmentId: String): Result<Unit> = updateStatus(appointmentId, "Cancelled")
}
