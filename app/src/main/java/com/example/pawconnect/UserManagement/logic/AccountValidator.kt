package com.example.pawconnect.UserManagement.logic

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class PasswordRuleStatus(
    val lengthValid: Boolean,      // 8 - 15 chars
    val noSpaces: Boolean,         // No whitespace
    val hasUppercase: Boolean,     // A-Z
    val hasLowercase: Boolean,     // a-z
    val hasDigit: Boolean,         // 0-9
    val hasSpecial: Boolean        // !@#$%^&* etc.
) {
    val isAllValid: Boolean
        get() = lengthValid && noSpaces && hasUppercase && hasLowercase && hasDigit && hasSpecial
}

object AccountValidator {

    val BUSINESS_TYPES = listOf("Shelter", "Pet Shop", "Veterinary Clinic", "Grooming Centre")

    // 严格校验邮箱格式：顶级域名（如 .com / .my / .edu.my）只能是纯字母，彻底拦截 .com8i
    private val emailFormat = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val phoneFormat = Regex("^\\+?[0-9]+$")
    private val nameFormat = Regex("^[A-Za-z .'-]+$")
    private val cityStateCountryFormat = Regex("^[A-Za-z .'-]+$")
    private val postCodeFormat = Regex("^[A-Za-z0-9 -]{4,10}$")

    fun cleanPhone(phone: String): String = phone.trim().replace(" ", "").replace("-", "")

    /** Normalizes Malaysian phone variants (e.g. 0123456789 / +60123456789 / 60123456789) for uniqueness checks. */
    fun phoneVariants(phone: String): List<String> {
        val cleaned = cleanPhone(phone)
        val digits = cleaned.removePrefix("+")
        val variants = mutableSetOf(cleaned, digits)
        if (digits.startsWith("60") && digits.length >= 10) {
            variants.add("0" + digits.removePrefix("60"))
            variants.add("+$digits")
        } else if (digits.startsWith("0") && digits.length >= 9) {
            val withoutZero = digits.removePrefix("0")
            variants.add("60$withoutZero")
            variants.add("+60$withoutZero")
        }
        return variants.toList()
    }

    fun email(value: String): String? {
        val trimmed = value.trim()
        return when {
            trimmed.isEmpty() -> "Email is required."
            trimmed.length > 100 -> "Email cannot exceed 100 characters."
            trimmed.contains("..") || !emailFormat.matches(trimmed) ->
                "Please enter a valid email, e.g. name@domain.com."
            else -> null
        }
    }

    fun evaluatePassword(value: String): PasswordRuleStatus {
        return PasswordRuleStatus(
            lengthValid = value.length in 8..15,
            noSpaces = value.isNotEmpty() && !value.any { it.isWhitespace() },
            hasUppercase = value.any { it.isUpperCase() },
            hasLowercase = value.any { it.isLowerCase() },
            hasDigit = value.any { it.isDigit() },
            hasSpecial = value.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        )
    }

    fun password(value: String): String? {
        if (value.isEmpty()) return "Password is required."
        if (value.any { it.isWhitespace() }) return "Password cannot contain spaces."
        if (value.length !in 8..15) return "Password must be 8 to 15 characters long."
        if (!value.any { it.isUpperCase() }) return "Password must include at least 1 uppercase letter (A-Z)."
        if (!value.any { it.isLowerCase() }) return "Password must include at least 1 lowercase letter (a-z)."
        if (!value.any { it.isDigit() }) return "Password must include at least 1 number (0-9)."
        if (!value.any { !it.isLetterOrDigit() && !it.isWhitespace() }) {
            return "Password must include at least 1 special character (e.g. @, #, !, $)."
        }
        return null
    }

    fun phone(value: String): String? {
        val cleaned = cleanPhone(value)
        return when {
            cleaned.isEmpty() -> "Phone number is required."
            !phoneFormat.matches(cleaned) -> "Phone number can only contain digits (and an optional + at the start)."
            cleaned.length !in 9..15 -> "Phone number must be 9 to 15 digits, e.g. 0123456789."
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
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val minDate = Calendar.getInstance().apply { time = today.time; add(Calendar.YEAR, -120) }
        val adultFrom = Calendar.getInstance().apply { time = today.time; add(Calendar.YEAR, -18) }

        return when {
            birth.before(minDate) -> "Date of birth cannot be earlier than ${minDate.get(Calendar.YEAR)}."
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

    fun structuredAddress(
        line1: String,
        city: String,
        state: String,
        postCode: String,
        country: String
    ): String? = listOfNotNull(
        addressLine1(line1),
        postCode(postCode),
        city(city),
        state(state),
        country(country)
    ).firstOrNull()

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