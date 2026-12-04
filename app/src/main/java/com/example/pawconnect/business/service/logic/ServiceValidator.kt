package com.example.pawconnect.business.service.logic

/**
 * Validation rules for Module 7 (Service Listing Management).
 * Ensures positive pricing (> RM 0.00) and positive duration (> 0 mins) inputs.
 */
object ServiceValidator {

    const val MIN_NAME_LENGTH = 3
    const val MAX_NAME_LENGTH = 50
    const val MIN_DESC_LENGTH = 10
    const val MAX_DESC_LENGTH = 200
    const val MAX_FEE = 10_000.0
    const val MAX_DURATION_MINS = 1440 // 24 hours

    val CATEGORIES = listOf("Grooming", "Bathing", "Boarding", "Training", "Veterinary", "Others")

    private val priceFormat = Regex("""^\d+(\.\d{1,2})?$""")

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

    fun validateCategory(category: String): String? =
        if (category.isBlank()) "Please select a service category." else null

    fun validateDescription(description: String): String? {
        val trimmed = description.trim()
        return when {
            trimmed.isEmpty() -> "Service description is required."
            trimmed.length < MIN_DESC_LENGTH -> "Description must be at least $MIN_DESC_LENGTH characters."
            trimmed.length > MAX_DESC_LENGTH -> "Description cannot exceed $MAX_DESC_LENGTH characters."
            else -> null
        }
    }

    fun validateFee(feeText: String): String? {
        val trimmed = feeText.trim()
        val value = trimmed.toDoubleOrNull()
        return when {
            trimmed.isEmpty() -> "Service fee is required."
            value == null -> "Service fee must be a valid number, e.g. 55.00."
            value <= 0.0 -> "Service fee must be a positive price greater than RM 0.00."
            !priceFormat.matches(trimmed) -> "Service fee can have up to 2 decimal places."
            value > MAX_FEE -> "Service fee cannot exceed RM 10,000.00."
            else -> null
        }
    }

    fun validateDuration(durationText: String): String? {
        val trimmed = durationText.trim()
        val value = trimmed.toIntOrNull()
        return when {
            trimmed.isEmpty() -> "Duration is required."
            trimmed.contains('.') || trimmed.contains(',') -> "Duration must be a positive whole number in minutes."
            value == null -> "Duration must be a valid number."
            value <= 0 -> "Duration must be a positive number greater than 0 minutes."
            value > MAX_DURATION_MINS -> "Duration cannot exceed 1,440 minutes (24 hours)."
            else -> null
        }
    }

    fun validateDays(days: String): String? =
        if (days.isBlank()) "Please select at least one operating day." else null

    fun validateTimeRange(startTime: String, endTime: String): String? {
        if (startTime.isBlank() || endTime.isBlank()) return "Start time and end time are required."
        return if (startTime >= endTime) "End time must be later than start time." else null
    }
}
