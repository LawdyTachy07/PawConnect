package com.example.pawconnect.data.repository

import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException

fun friendlyError(e: Throwable, fallback: String): String = when (e) {
    is PostgrestRestException -> when (e.code) {
        "P0001" -> e.error.removePrefix("PHONE_TAKEN:").trim()
        "23505" -> "This record already exists."
        "23503" -> "This record is linked to other data and cannot be saved or deleted."
        "23502" -> "Please fill in all required fields."
        "23514" -> "Some details are not valid. Please check your input."
        "42501" -> "You are not allowed to do this."
        "PGRST301", "PGRST303" -> "Your session has expired. Please log in again."
        else -> e.error.ifBlank { fallback }
    }
    is HttpRequestException -> "Cannot connect to the server. Please check your internet connection."
    is IllegalStateException -> e.message ?: fallback
    else -> fallback
}

fun isMissingFunction(e: Throwable): Boolean =
    e is PostgrestRestException && (e.code == "PGRST202" || e.code == "42883")
