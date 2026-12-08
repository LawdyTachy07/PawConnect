package com.example.pawconnect

import com.example.pawconnect.business.service.logic.ServiceValidator
import com.example.pawconnect.user.service.data.MalaysiaTime
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import com.example.pawconnect.user.service.data.UserServiceAppointment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Module 7 & 8 rules from the report (FR 7.2, FR 8.4 - 8.7). */
class PetCareServiceRulesTest {

    // ---------- FR 7.2 ----------

    @Test fun price_mustBeGreaterThanZero() {
        assertNotNull(ServiceValidator.validateFee("0"))
        assertNotNull(ServiceValidator.validateFee("0.00"))
        assertNull(ServiceValidator.validateFee("0.01"))
        assertNotNull(ServiceValidator.validateFee("10.123"))
    }

    @Test fun duration_mustBe5to480() {
        assertNotNull(ServiceValidator.validateDuration("4"))
        assertNull(ServiceValidator.validateDuration("5"))
        assertNull(ServiceValidator.validateDuration("480"))
        assertNotNull(ServiceValidator.validateDuration("481"))
    }

    @Test fun capacity_mustBe1to20() {
        assertNotNull(ServiceValidator.validateCapacity("0"))
        assertNull(ServiceValidator.validateCapacity("1"))
        assertNull(ServiceValidator.validateCapacity("20"))
        assertNotNull(ServiceValidator.validateCapacity("21"))
    }

    @Test fun atLeastOneDay() {
        assertNotNull(ServiceValidator.validateDays(emptyList()))
        assertNull(ServiceValidator.validateDays(listOf("Mon")))
    }

    @Test fun closingTime_leavesRoomForOneFullBooking() {
        assertNull(ServiceValidator.validateTimeRange("09:00", "10:00", "60"))
        assertNotNull(ServiceValidator.validateTimeRange("09:00", "09:59", "60"))
        assertNotNull(ServiceValidator.validateTimeRange("10:00", "09:00", "30"))
        assertNotNull(ServiceValidator.validateTimeRange("9am", "10:00", "30"))
    }

    @Test fun category_matchesDatabaseValues() {
        assertNull(ServiceValidator.validateCategory("Veterinary"))
        assertNotNull(ServiceValidator.validateCategory("Bathing"))
    }

    // ---------- FR 8.4 - 8.7 (Malaysia time keys "yyyy-MM-dd HH:mm") ----------

    private fun appt(status: ServiceAppointmentStatus) = UserServiceAppointment(
        appointmentId = "AP0001", serviceId = "S0001", serviceName = "Grooming", category = "Grooming",
        appointmentDate = "2026-12-10", startTime = "10:00", endTime = "11:00", petName = "Milo",
        fee = 85.0, status = status
    )

    private val before = "2026-12-10 09:59"
    private val during = "2026-12-10 10:30"
    private val after = "2026-12-10 11:00"

    @Test fun upcomingVsPast() {
        assertTrue(appt(ServiceAppointmentStatus.CONFIRMED).isUpcoming(before))
        assertTrue(appt(ServiceAppointmentStatus.CONFIRMED).isUpcoming(during))
        assertFalse(appt(ServiceAppointmentStatus.CONFIRMED).isUpcoming(after))
        assertFalse(appt(ServiceAppointmentStatus.CANCELLED).isUpcoming(before))
    }

    @Test fun cancelAndReschedule_onlyPendingOrConfirmed_beforeStart() {
        assertTrue(appt(ServiceAppointmentStatus.PENDING).canCancel(before))
        assertTrue(appt(ServiceAppointmentStatus.CONFIRMED).canReschedule(before))
        assertFalse(appt(ServiceAppointmentStatus.CONFIRMED).canCancel("2026-12-10 10:00"))
        assertFalse(appt(ServiceAppointmentStatus.COMPLETED).canCancel(before))
        assertFalse(appt(ServiceAppointmentStatus.REJECTED).canReschedule(before))
    }

    @Test fun confirmOrReject_onlyPending_beforeStart() {
        assertTrue(appt(ServiceAppointmentStatus.PENDING).canConfirmOrReject(before))
        assertFalse(appt(ServiceAppointmentStatus.PENDING).canConfirmOrReject(during))
        assertFalse(appt(ServiceAppointmentStatus.CONFIRMED).canConfirmOrReject(before))
    }

    @Test fun completedAfterEnd_noShowAfterStart() {
        val confirmed = appt(ServiceAppointmentStatus.CONFIRMED)
        assertFalse(confirmed.canMarkCompleted(during))
        assertTrue(confirmed.canMarkCompleted(after))
        assertFalse(confirmed.canMarkNoShow(before))
        assertTrue(confirmed.canMarkNoShow(during))
        assertFalse(appt(ServiceAppointmentStatus.PENDING).canMarkNoShow(during))
    }

    @Test fun statusLabels_matchDatabase() {
        assertEquals(ServiceAppointmentStatus.NO_SHOW, ServiceAppointmentStatus.fromLabel("No-Show"))
        assertEquals(ServiceAppointmentStatus.REJECTED, ServiceAppointmentStatus.fromLabel("Rejected"))
    }

    @Test fun dayCodes() {
        assertEquals("Mon", MalaysiaTime.dayCode("2026-12-07"))
        assertEquals("Sun", MalaysiaTime.dayCode("2026-12-13"))
        assertEquals("Mon", MalaysiaTime.dayCodeOfUtcMillis(MalaysiaTime.utcMillisOfDate("2026-12-07")!!))
    }
}
