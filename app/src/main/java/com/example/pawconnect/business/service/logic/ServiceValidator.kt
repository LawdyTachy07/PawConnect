package com.example.pawconnect.business.service.logic

/**
 * Validation rules for Module 7 (Service Listing Management), FR 7.2 and Data Dictionary Table 3.10.
 * The database enforces the same limits, so a bad value can never be saved.
 */
object ServiceValidator {

    const val MIN_NAME_LENGTH = 2
    const val MAX_NAME_LENGTH = 100
    const val MIN_DESC_LENGTH = 10
    const val MAX_DESC_LENGTH = 1000
    const val MAX_FEE = 10_000.0
    const val MIN_DURATION_MINS = 5
    const val MAX_DURATION_MINS = 480
    const val MIN_CAPACITY = 1
    const val MAX_CAPACITY = 20

    // Same values as the database check on services.category
    val CATEGORIES = listOf("Grooming", "Veterinary", "Boarding", "Training", "Others")

    private val priceFormat = Regex("""^\d+(\.\d{1,2})?$""")
    private val timeFormat = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

    fun validateName(name: String, existingNames: List<String> = emptyList()): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Service name is required."
            trimmed.length < MIN_NAME_LENGTH -> "Service name must be at least $MIN_NAME_LENGTH characters."
            trimmed.length > MAX_NAME_LENGTH -> "Service name cannot exceed $MAX_NAME_LENGTH characters."
            existingNames.any { it.equals(trimmed, ignoreCase = true) } ->
                "You already have a service named \"$trimmed\"."
            else -> null
        }
    }

    fun validateCategory(category: String): String? = when {
        category.isBlank() -> "Please select a service category."
        category !in CATEGORIES -> "Please choose one of: ${CATEGORIES.joinToString(", ")}."
        else -> null
    }

    fun validateDescription(description: String): String? {
        val trimmed = description.trim()
        return when {
            trimmed.isEmpty() -> "Service description is required."
            trimmed.length < MIN_DESC_LENGTH -> "Description must be at least $MIN_DESC_LENGTH characters."
            trimmed.length > MAX_DESC_LENGTH -> "Description cannot exceed $MAX_DESC_LENGTH characters."
            else -> null
        }
    }

    // FR 7.2 - price greater than RM 0.00
    fun validateFee(feeText: String): String? {
        val trimmed = feeText.trim()
        val value = trimmed.toDoubleOrNull()
        return when {
            trimmed.isEmpty() -> "Service fee is required."
            value == null -> "Service fee must be a valid number, e.g. 55.00."
            value <= 0.0 -> "Service fee must be greater than RM 0.00."
            !priceFormat.matches(trimmed) -> "Service fee can have up to 2 decimal places."
            value > MAX_FEE -> "Service fee cannot exceed RM 10,000.00."
            else -> null
        }
    }

    // FR 7.2 - duration 5-480 minutes
    fun validateDuration(durationText: String): String? {
        val trimmed = durationText.trim()
        val value = trimmed.toIntOrNull()
        return when {
            trimmed.isEmpty() -> "Duration is required."
            value == null -> "Duration must be a whole number of minutes."
            value < MIN_DURATION_MINS || value > MAX_DURATION_MINS ->
                "Duration must be between $MIN_DURATION_MINS and $MAX_DURATION_MINS minutes."
            else -> null
        }
    }

    // FR 7.2 - capacity 1-20
    fun validateCapacity(capacityText: String): String? {
        val trimmed = capacityText.trim()
        val value = trimmed.toIntOrNull()
        return when {
            trimmed.isEmpty() -> "Capacity is required."
            value == null -> "Capacity must be a whole number."
            value < MIN_CAPACITY || value > MAX_CAPACITY ->
                "Capacity must be between $MIN_CAPACITY and $MAX_CAPACITY bookings per time slot."
            else -> null
        }
    }

    // FR 7.2 - at least one available day
    fun validateDays(days: List<String>): String? =
        if (days.isEmpty()) "Please select at least one available day." else null

    // FR 7.2 - closing time leaves room for at least one full booking after opening time
    fun validateTimeRange(startTime: String, endTime: String, durationText: String): String? {
        if (!timeFormat.matches(startTime) || !timeFormat.matches(endTime)) {
            return "Opening and closing times are required (HH:MM)."
        }
        val open = minutesOf(startTime)
        val close = minutesOf(endTime)
        val duration = durationText.trim().toIntOrNull()
        return when {
            close <= open -> "Closing time must be later than opening time."
            duration != null && close - open < duration ->
                "Closing time must leave room for at least one full $duration-minute booking after opening time."
            else -> null
        }
    }

    private fun minutesOf(time: String): Int = time.substring(0, 2).toInt() * 60 + time.substring(3, 5).toInt()
}
