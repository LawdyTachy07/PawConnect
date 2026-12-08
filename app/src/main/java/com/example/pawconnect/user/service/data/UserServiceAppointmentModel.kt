package com.example.pawconnect.user.service.data

/** Allowed values of appointments.appointment_status (Data Dictionary Table 3.11). */
enum class ServiceAppointmentStatus(val label: String) {
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    REJECTED("Rejected"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    NO_SHOW("No-Show");

    companion object {
        fun fromLabel(label: String?): ServiceAppointmentStatus =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: PENDING
    }
}

data class UserServiceAppointment(
    val appointmentId: String,
    val serviceId: String,
    val serviceName: String,
    val providerName: String = "",
    val customerName: String = "", // shown to the business (FR 8.3)
    val category: String,
    val appointmentDate: String, // YYYY-MM-DD
    val startTime: String, // HH:MM
    val endTime: String = "", // HH:MM
    val petName: String = "",
    val fee: Double, // booked_price - the price at the time of booking (FR 8.2)
    val remarks: String = "",
    val status: ServiceAppointmentStatus = ServiceAppointmentStatus.PENDING,
    val cancelledBy: String? = null // 'User', 'Business' or 'System'
) {
    val formattedTimeRange: String
        get() = if (endTime.isNotBlank()) "$startTime - $endTime" else startTime

    private val startKey: String get() = MalaysiaTime.key(appointmentDate, startTime)
    private val endKey: String get() = MalaysiaTime.key(appointmentDate, endTime.ifBlank { startTime })

    private val isOpenStatus: Boolean
        get() = status == ServiceAppointmentStatus.PENDING || status == ServiceAppointmentStatus.CONFIRMED

    /** Not started yet (Malaysia time) */
    fun hasStarted(nowKey: String = MalaysiaTime.nowKey()): Boolean = nowKey >= startKey
    fun hasEnded(nowKey: String = MalaysiaTime.nowKey()): Boolean = nowKey >= endKey

    /** FR 8.4 - Upcoming = Pending/Confirmed and not finished yet; everything else is Past */
    fun isUpcoming(nowKey: String = MalaysiaTime.nowKey()): Boolean = isOpenStatus && !hasEnded(nowKey)

    /** FR 8.5 / 8.6 - only Pending or Confirmed, before the start time */
    fun canCancel(nowKey: String = MalaysiaTime.nowKey()): Boolean = isOpenStatus && !hasStarted(nowKey)
    fun canReschedule(nowKey: String = MalaysiaTime.nowKey()): Boolean = canCancel(nowKey)

    /** FR 8.3 - Business confirms or rejects Pending bookings before they start */
    fun canConfirmOrReject(nowKey: String = MalaysiaTime.nowKey()): Boolean =
        status == ServiceAppointmentStatus.PENDING && !hasStarted(nowKey)

    /** FR 8.7 */
    fun canMarkCompleted(nowKey: String = MalaysiaTime.nowKey()): Boolean =
        status == ServiceAppointmentStatus.CONFIRMED && hasEnded(nowKey)
    fun canMarkNoShow(nowKey: String = MalaysiaTime.nowKey()): Boolean =
        status == ServiceAppointmentStatus.CONFIRMED && hasStarted(nowKey)

    val statusDescription: String
        get() = when (status) {
            ServiceAppointmentStatus.CANCELLED -> when (cancelledBy) {
                "User" -> "Cancelled by customer"
                "Business" -> "Cancelled by provider"
                "System" -> "Auto-cancelled (not confirmed in time)"
                else -> "Cancelled"
            }
            else -> status.label
        }
}
