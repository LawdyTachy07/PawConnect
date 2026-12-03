package com.example.pawconnect.business.listings.data

import android.content.Context
import android.content.SharedPreferences

/**
 * SharedPreferences helper to persist local pet metadata (activityLevel, idealSpace, healthStatus, description).
 */
object PetPrefs {
    private const val PREF_NAME = "pawconnect_pet_prefs"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun savePetMetadata(
        context: Context,
        petKey: String,
        activityLevel: String,
        idealSpace: String,
        healthStatus: String,
        description: String
    ) {
        if (petKey.isBlank()) return
        getPrefs(context).edit().apply {
            putString("${petKey}_activity", activityLevel)
            putString("${petKey}_space", idealSpace)
            putString("${petKey}_health", healthStatus)
            putString("${petKey}_desc", description)
            apply()
        }
    }

    fun getActivityLevel(context: Context, petKey: String, defaultVal: String = "Medium"): String {
        return getPrefs(context).getString("${petKey}_activity", defaultVal) ?: defaultVal
    }

    fun getIdealSpace(context: Context, petKey: String, defaultVal: String = "Apartment"): String {
        return getPrefs(context).getString("${petKey}_space", defaultVal) ?: defaultVal
    }

    fun getHealthStatus(context: Context, petKey: String, defaultVal: String = "Vaccinated • Neutered • Microchipped"): String {
        return getPrefs(context).getString("${petKey}_health", defaultVal) ?: defaultVal
    }

    fun getDescription(context: Context, petKey: String, defaultVal: String = ""): String {
        return getPrefs(context).getString("${petKey}_desc", defaultVal) ?: defaultVal
    }
}
