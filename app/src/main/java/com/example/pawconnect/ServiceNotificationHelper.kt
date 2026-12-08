package com.example.pawconnect

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import com.example.pawconnect.user.service.data.UserServiceAppointment

/**
 * Phone notifications for Module 7 (Service Listing) and Module 8 (Appointment Booking).
 * Same style as ShopNotificationHelper (Member 3).
 *
 *  USER     - every status change made by the provider or the system (FR 8.3),
 *             incl. bookings cancelled because the service schedule changed (FR 7.4)
 *  BUSINESS - new bookings, bookings the customer rescheduled or cancelled
 *
 * The app remembers what it already announced (per account), so each event is shown only once.
 */
object ServiceNotificationHelper {
    private const val CHANNEL_ID = "pawconnect_service_appointments"
    private const val CHANNEL_NAME = "Pet-Care Appointments"
    private const val PREFS = "pawconnect_service_notifications"
    private const val PAW_BLUE = 0xFF3A7CB8.toInt()

    /** Called whenever the user's appointments are loaded. */
    fun checkUserAppointmentUpdates(context: Context, appointments: List<UserServiceAppointment>) {
        val firstTime = !hasHistory(context, "user")
        appointments.forEach { appt ->
            val old = lastSnapshot(context, "user", appt.appointmentId)
            val oldStatus = old?.substringBefore('|')
            if (!firstTime && oldStatus != null && oldStatus != appt.status.name) {
                val where = "${appt.serviceName} on ${appt.appointmentDate} at ${appt.startTime}"
                val message = when (appt.status) {
                    ServiceAppointmentStatus.CONFIRMED -> "Your booking #${appt.appointmentId} for $where has been confirmed."
                    ServiceAppointmentStatus.REJECTED -> "Your booking #${appt.appointmentId} for $where was rejected by the provider."
                    ServiceAppointmentStatus.COMPLETED -> "Your appointment #${appt.appointmentId} for ${appt.serviceName} is completed. Thank you!"
                    ServiceAppointmentStatus.NO_SHOW -> "Appointment #${appt.appointmentId} for $where was marked as a no-show."
                    ServiceAppointmentStatus.CANCELLED -> when (appt.cancelledBy) {
                        "Business" -> "The provider cancelled your booking #${appt.appointmentId} for $where."
                        "System" -> "Booking #${appt.appointmentId} for $where was cancelled because the provider did not confirm it in time."
                        else -> null // the user cancelled it themselves
                    }
                    ServiceAppointmentStatus.PENDING -> null // the user rescheduled it themselves
                }
                if (message != null) {
                    show(context, 9000 + idNumber(appt.appointmentId), "Appointment ${appt.statusDescription}", message)
                }
            }
            remember(context, "user", appt)
        }
        markHistory(context, "user")
    }

    /** Called whenever the business's appointments are loaded. */
    fun checkBusinessAppointmentUpdates(context: Context, appointments: List<UserServiceAppointment>) {
        val firstTime = !hasHistory(context, "business")
        appointments.forEach { appt ->
            val old = lastSnapshot(context, "business", appt.appointmentId)
            if (!firstTime) {
                val where = "${appt.serviceName} for ${appt.petName.ifBlank { "a pet" }} on ${appt.appointmentDate} at ${appt.startTime}"
                when {
                    old == null && appt.status == ServiceAppointmentStatus.PENDING ->
                        show(context, 8000 + idNumber(appt.appointmentId), "New Service Booking #${appt.appointmentId}",
                            "$where. Please confirm or reject it.")

                    old != null && old != snapshot(appt) && appt.status == ServiceAppointmentStatus.PENDING &&
                        old.substringAfter('|') != snapshot(appt).substringAfter('|') ->
                        show(context, 8000 + idNumber(appt.appointmentId), "Booking #${appt.appointmentId} Rescheduled",
                            "Now $where. Please confirm or reject it.")

                    old != null && old.substringBefore('|') != ServiceAppointmentStatus.CANCELLED.name &&
                        appt.status == ServiceAppointmentStatus.CANCELLED && appt.cancelledBy == "User" ->
                        show(context, 8000 + idNumber(appt.appointmentId), "Booking #${appt.appointmentId} Cancelled",
                            "The customer cancelled $where. The slot is free again.")
                }
            }
            remember(context, "business", appt)
        }
        markHistory(context, "business")
    }

    // ---------------- shared ----------------

    private fun show(context: Context, notificationId: Int, title: String, message: String) {
        createNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_paw)
            .setColor(PAW_BLUE)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Booking confirmations, changes and cancellations for pet-care services"
                enableVibration(true)
                enableLights(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    // Remembers "STATUS|date time" per appointment and account, e.g. "AP0012" -> "CONFIRMED|2026-12-08 10:00"
    private fun snapshot(appt: UserServiceAppointment) = "${appt.status.name}|${appt.appointmentDate} ${appt.startTime}"
    private fun key(role: String, id: String) = "appt_${role}_${UserSession.accountId}_$id"
    private fun historyKey(role: String) = "history_${role}_${UserSession.accountId}"

    private fun lastSnapshot(context: Context, role: String, id: String): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key(role, id), null)

    private fun remember(context: Context, role: String, appt: UserServiceAppointment) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(key(role, appt.appointmentId), snapshot(appt)).apply()
    }

    // The first time an account opens its bookings, everything is just remembered (no flood of old alerts)
    private fun hasHistory(context: Context, role: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(historyKey(role), false)

    private fun markHistory(context: Context, role: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(historyKey(role), true).apply()
    }

    /** "AP0012" -> 12, gives every booking its own notification */
    private fun idNumber(id: String): Int = id.filter { it.isDigit() }.toIntOrNull() ?: (id.hashCode() and 0xFFF)
}
