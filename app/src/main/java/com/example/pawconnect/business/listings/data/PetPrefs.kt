package com.example.pawconnect.business.listings.data

import android.content.Context
import android.content.SharedPreferences

/**
 * SharedPreferences helper to persist local pet metadata (activityLevel, idealSpace, healthStatus, description, location, state, city, pickup location).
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
        description: String,
        location: String = "",
        state: String = "",
        city: String = "",
        useCustomPickup: Boolean = false,
        customPickupAddress: String = ""
    ) {
        if (petKey.isBlank()) return
        getPrefs(context).edit().apply {
            putString("${petKey}_activity", activityLevel)
            putString("${petKey}_space", idealSpace)
            putString("${petKey}_health", healthStatus)
            putString("${petKey}_desc", description)
            if (location.isNotBlank()) putString("${petKey}_location", location)
            if (state.isNotBlank()) putString("${petKey}_state", state)
            if (city.isNotBlank()) putString("${petKey}_city", city)
            putBoolean("${petKey}_use_custom_pickup", useCustomPickup)
            putString("${petKey}_custom_pickup_address", customPickupAddress)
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

    fun getLocation(context: Context, petKey: String, defaultVal: String = ""): String {
        return getPrefs(context).getString("${petKey}_location", defaultVal) ?: defaultVal
    }

    fun getState(context: Context, petKey: String, defaultVal: String = "Selangor"): String {
        return getPrefs(context).getString("${petKey}_state", defaultVal) ?: defaultVal
    }

    fun getCity(context: Context, petKey: String, defaultVal: String = "Petaling Jaya"): String {
        return getPrefs(context).getString("${petKey}_city", defaultVal) ?: defaultVal
    }

    fun getUseCustomPickup(context: Context, petKey: String, defaultVal: Boolean = false): Boolean {
        return getPrefs(context).getBoolean("${petKey}_use_custom_pickup", defaultVal)
    }

    fun getCustomPickupAddress(context: Context, petKey: String, defaultVal: String = ""): String {
        return getPrefs(context).getString("${petKey}_custom_pickup_address", defaultVal) ?: defaultVal
    }
}
