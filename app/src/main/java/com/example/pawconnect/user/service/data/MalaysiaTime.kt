package com.example.pawconnect.user.service.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object MalaysiaTime {
    val ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
    val DAY_CODES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    private fun format(pattern: String, zone: TimeZone = ZONE) =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = zone }

    fun nowKey(): String = format("yyyy-MM-dd HH:mm").format(Calendar.getInstance(ZONE).time)

    fun today(): String = format("yyyy-MM-dd").format(Calendar.getInstance(ZONE).time)

    fun hhmm(time: String): String = time.take(5)

    fun key(date: String, time: String): String = "$date ${hhmm(time)}"

    fun dayCode(date: String): String {
        val parsed = format("yyyy-MM-dd").parse(date) ?: return ""
        val cal = Calendar.getInstance(ZONE).apply { time = parsed }
        return DAY_CODES[(cal.get(Calendar.DAY_OF_WEEK) + 5) % 7]
    }

    fun dayCodeOfUtcMillis(utcMillis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        return DAY_CODES[(cal.get(Calendar.DAY_OF_WEEK) + 5) % 7]
    }

    fun dateOfUtcMillis(utcMillis: Long): String = format("yyyy-MM-dd", TimeZone.getTimeZone("UTC")).format(utcMillis)

    fun utcMillisOfDate(date: String): Long? = format("yyyy-MM-dd", TimeZone.getTimeZone("UTC")).parse(date)?.time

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

    fun formatDays(days: List<String>): String =
        if (days.size == 7) "Every day" else DAY_CODES.filter { it in days }.joinToString(", ")
}
