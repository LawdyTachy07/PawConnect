package com.example.pawconnect.UserManagement.logic

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Same rules as the data dictionary (and the Supabase checks), so mistakes are
 * shown in the app before anything is sent. Each function returns an error
 * message, or null when the value is valid.
 */
object AccountValidator {

    val BUSINESS_TYPES = listOf("Shelter", "Pet Shop", "Veterinary Clinic", "Grooming Centre")

    private val emailFormat = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val phoneFormat = Regex("^\\+?[0-9]+$")
    private val nameFormat = Regex("^[A-Za-z .'-]+$")
    private val cityStateCountryFormat = Regex("^[A-Za-z .'-]+$")
    private val postCodeFormat = Regex("^[A-Za-z0-9 -]{4,10}$")

    /** Removes spaces and dashes the user may type, e.g. "012-345 6789" -> "0123456789". */
    fun cleanPhone(phone: String): String = phone.trim().replace(" ", "").replace("-", "")

    fun email(value: String): String? = when {
        value.isBlank() -> "Email is required."
        value.trim().length > 100 -> "Email cannot exceed 100 characters."
        !emailFormat.matches(value.trim()) -> "Please enter a valid email, e.g. name@domain.com."
        else -> null
    }

    fun password(value: String): String? =
        if (value.length < 6) "Password must be at least 6 characters." else null

    fun phone(value: String): String? {
        val cleaned = cleanPhone(value)
        return when {
            cleaned.isEmpty() -> "Phone number is required."
            !phoneFormat.matches(cleaned) -> "Phone number can only contain digits (and an optional + at the start)."
            cleaned.length !in 9..15 -> "Phone number must be 9 to 15 characters, e.g. 0123456789."
            else -> null
        }
    }

    fun fullName(value: String): String? {
        val name = value.trim()
        return when {
            name.isEmpty() -> "Full name is required."
            name.length !in 2..100 -> "Full name must be 2 to 100 characters."
            !nameFormat.matches(name) -> "Full name can only contain letters, spaces, apostrophes, hyphens and periods."
            else -> null
        }
    }

    /**
     * Date of birth in YYYY-MM-DD:
     * - Min Date: cannot be earlier than 120 years ago (e.g., 1906-12-01 in 2026), blocking invalid dates like 0001-12-01.
     * - Max Date: cannot be after today (<= Today) and user must be at least 18 years old.
     */
    fun dateOfBirth(value: String): String? {
        val text = value.trim()
        if (text.isEmpty()) return "Date of birth is required."
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(text)) return "Use the format YYYY-MM-DD, e.g. 2001-05-21."
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val date = try {
            format.parse(text)
        } catch (_: Exception) {
            null
        } ?: return "Please enter a real date, e.g. 2001-05-21."

        val birth = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val minDate = Calendar.getInstance().apply {
            time = today.time
            add(Calendar.YEAR, -120)
        }
        val adultFrom = Calendar.getInstance().apply {
            time = today.time
            add(Calendar.YEAR, -18)
        }

        return when {
            birth.before(minDate) -> {
                val minYear = minDate.get(Calendar.YEAR)
                "Date of birth cannot be earlier than $minYear (more than 120 years ago)."
            }
            birth.after(today) -> "Date of birth cannot be in the future."
            birth.after(adultFrom) -> "You must be at least 18 years old to register."
            else -> null
        }
    }

    fun addressLine1(value: String): String? {
        val text = value.trim()
        return when {
            text.isEmpty() -> "Address line 1 is required."
            text.length < 5 -> "Address line 1 must be at least 5 characters."
            text.length > 120 -> "Address line 1 cannot exceed 120 characters."
            else -> null
        }
    }

    fun city(value: String): String? {
        val text = value.trim()
        return when {
            text.isEmpty() -> "City is required."
            text.length !in 2..50 -> "City must be 2 to 50 characters."
            !cityStateCountryFormat.matches(text) -> "City can only contain letters, spaces, hyphens and periods."
            else -> null
        }
    }

    fun state(value: String): String? {
        val text = value.trim()
        return when {
            text.isEmpty() -> "State is required."
            text.length !in 2..50 -> "State must be 2 to 50 characters."
            !cityStateCountryFormat.matches(text) -> "State can only contain letters, spaces, hyphens and periods."
            else -> null
        }
    }

    fun postCode(value: String): String? {
        val text = value.trim()
        return when {
            text.isEmpty() -> "Post code is required."
            !postCodeFormat.matches(text) -> "Post code must be 4 to 10 alphanumeric characters (e.g. 53300)."
            else -> null
        }
    }

    fun country(value: String): String? {
        val text = value.trim()
        return when {
            text.isEmpty() -> "Country is required."
            text.length !in 2..50 -> "Country must be 2 to 50 characters."
            !cityStateCountryFormat.matches(text) -> "Country can only contain letters, spaces, hyphens and periods."
            else -> null
        }
    }

    /** Validates all 5 structured address parts and returns the first error message, or null if valid. */
    fun structuredAddress(
        line1: String,
        city: String,
        state: String,
        postCode: String,
        country: String
    ): String? = listOfNotNull(
        addressLine1(line1),
        city(city),
        state(state),
        postCode(postCode),
        country(country)
    ).firstOrNull()

    /** Combines structured address fields into a single formatted string for database storage. */
    fun formatFullAddress(
        line1: String,
        city: String,
        state: String,
        postCode: String,
        country: String
    ): String = listOf(
        line1.trim(),
        "${postCode.trim()} ${city.trim()}".trim(),
        state.trim(),
        country.trim()
    ).filter { it.isNotBlank() }.joinToString(", ")

    fun address(value: String, label: String = "Address"): String? {
        val text = value.trim()
        return when {
            text.isEmpty() -> "$label is required."
            text.length < 10 -> "$label must be at least 10 characters."
            text.length > 255 -> "$label cannot exceed 255 characters."
            else -> null
        }
    }

    fun businessName(value: String): String? {
        val name = value.trim()
        return when {
            name.isEmpty() -> "Business name is required."
            name.length !in 2..100 -> "Business name must be 2 to 100 characters."
            else -> null
        }
    }

    fun businessType(value: String): String? =
        if (value !in BUSINESS_TYPES) "Please choose a business type." else null

    fun businessDescription(value: String): String? =
        if (value.trim().length > 1000) "Description cannot exceed 1000 characters." else null
}