package com.example.pawconnect.user.service.data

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
    val customerName: String = "",
    val category: String,
    val appointmentDate: String,
    val startTime: String,
    val endTime: String = "",
    val petName: String = "",
    val fee: Double,
    val remarks: String = "",
    val status: ServiceAppointmentStatus = ServiceAppointmentStatus.PENDING,
    val cancelledBy: String? = null
) {
    val formattedTimeRange: String
        get() = if (endTime.isNotBlank()) "$startTime - $endTime" else startTime

    private val startKey: String get() = MalaysiaTime.key(appointmentDate, startTime)
    private val endKey: String get() = MalaysiaTime.key(appointmentDate, endTime.ifBlank { startTime })

    private val isOpenStatus: Boolean
        get() = status == ServiceAppointmentStatus.PENDING || status == ServiceAppointmentStatus.CONFIRMED

    fun hasStarted(nowKey: String = MalaysiaTime.nowKey()): Boolean = nowKey >= startKey
    fun hasEnded(nowKey: String = MalaysiaTime.nowKey()): Boolean = nowKey >= endKey

    fun isUpcoming(nowKey: String = MalaysiaTime.nowKey()): Boolean = isOpenStatus && !hasEnded(nowKey)

    fun canCancel(nowKey: String = MalaysiaTime.nowKey()): Boolean = isOpenStatus && !hasStarted(nowKey)
    fun canReschedule(nowKey: String = MalaysiaTime.nowKey()): Boolean = canCancel(nowKey)

    fun canConfirmOrReject(nowKey: String = MalaysiaTime.nowKey()): Boolean =
        status == ServiceAppointmentStatus.PENDING && !hasStarted(nowKey)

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
