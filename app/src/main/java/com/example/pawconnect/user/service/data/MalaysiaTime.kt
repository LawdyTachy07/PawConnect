package com.example.pawconnect.user.service.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pet-care bookings are always judged in Malaysia time (FR 8.8), whatever the phone's time zone.
 * Dates are "yyyy-MM-dd" and times "HH:mm", so they can be compared as plain strings.
 */
object MalaysiaTime {
    val ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
    val DAY_CODES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    private fun format(pattern: String, zone: TimeZone = ZONE) =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = zone }

    /** e.g. "2026-12-08 14:30" */
    fun nowKey(): String = format("yyyy-MM-dd HH:mm").format(Calendar.getInstance(ZONE).time)

    fun today(): String = format("yyyy-MM-dd").format(Calendar.getInstance(ZONE).time)

    /** "09:00:00" -> "09:00" */
    fun hhmm(time: String): String = time.take(5)

    fun key(date: String, time: String): String = "$date ${hhmm(time)}"

    /** "Mon".."Sun" for a "yyyy-MM-dd" date */
    fun dayCode(date: String): String {
        val parsed = format("yyyy-MM-dd").parse(date) ?: return ""
        val cal = Calendar.getInstance(ZONE).apply { time = parsed }
        return DAY_CODES[(cal.get(Calendar.DAY_OF_WEEK) + 5) % 7]
    }

    /** Day code of a DatePicker value (milliseconds at UTC midnight of the chosen date) */
    fun dayCodeOfUtcMillis(utcMillis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        return DAY_CODES[(cal.get(Calendar.DAY_OF_WEEK) + 5) % 7]
    }

    fun dateOfUtcMillis(utcMillis: Long): String = format("yyyy-MM-dd", TimeZone.getTimeZone("UTC")).format(utcMillis)

    fun utcMillisOfDate(date: String): Long? = format("yyyy-MM-dd", TimeZone.getTimeZone("UTC")).parse(date)?.time

    /** First date from today (Malaysia) that falls on one of the days, looking up to a week ahead */
    fun firstAvailableDate(days: List<String>): String {
        val cal = Calendar.getInstance(ZONE)
        val fmt = format("yyyy-MM-dd")
        repeat(7) {
            val date = fmt.format(cal.time)
            if (dayCode(date) in days) return date
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return fmt.format(Calendar.getInstance(ZONE).time)
    }

    /** "Mon,Tue,Wed" style list in week order */
    fun formatDays(days: List<String>): String =
        if (days.size == 7) "Every day" else DAY_CODES.filter { it in days }.joinToString(", ")
}
