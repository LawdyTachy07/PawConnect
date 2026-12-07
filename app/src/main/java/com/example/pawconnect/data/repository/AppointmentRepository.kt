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

/**
 * APPOINTMENT table - Module 8: Appointment Booking Management and
 * Unique Feature 4: Smart Appointment Scheduling.
 *
 * The rules live in the database (trigger "prepare_appointment"), so they hold no matter
 * which screen saves the booking. Its messages (e.g. "This time slot is fully booked.")
 * reach the user through friendlyError().
 */
class AppointmentRepository {
    private val client = SupabaseClient.client

    // FR 8.1 / 8.8 - every slot of the service on a date, with places left.
    // When rescheduling, pass the booking's own id so it does not block itself.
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

    // FR 8.1 / 8.2 - saved as Pending at the current price; the database assigns the AP#### reference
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

    // FR 8.5 - the database re-runs the scheduling checks and puts the booking back to Pending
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

    // FR 8.9 - cancels Pending bookings that reached their start time without being confirmed.
    // pg_cron runs this every minute; calling it before loading keeps the lists correct even without it.
    suspend fun expireUnconfirmedAppointments() = withContext(Dispatchers.IO) {
        try {
            client.postgrest.rpc("expire_pending_appointments")
        } catch (e: Exception) {
            Log.e("AppointmentRepository", "expireUnconfirmedAppointments error: ${e.message}", e)
        }
    }

    // FR 8.4 - appointments of the logged-in user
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

    // FR 8.4 - appointments for all services of the logged-in business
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

    // FR 8.3 / 8.6 / 8.7 - 'Confirmed', 'Rejected', 'Cancelled', 'Completed' or 'No-Show'.
    // The database checks who may make the change and when, and records who cancelled.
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
