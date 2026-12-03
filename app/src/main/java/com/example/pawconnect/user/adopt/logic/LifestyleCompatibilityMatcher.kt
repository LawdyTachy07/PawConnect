package com.example.pawconnect.user.adopt.logic

import com.example.pawconnect.user.adopt.data.AdopterProfile
import com.example.pawconnect.user.adopt.data.Pet
import kotlin.math.roundToInt

/**
 * Calculates lifestyle compatibility match score between an adopter profile and a pet.
 */
object LifestyleCompatibilityMatcher {

    /**
     * Returns a score from 0 to 100 based on:
     * - 40% Housing space fit
     * - 40% Daily free hours vs pet activity level fit
     * - 20% Prior pet experience
     */
    fun calculateMatchScore(adopter: AdopterProfile, pet: Pet): Int {
        val housingScore = calculateHousingScore(adopter.housingType, pet.idealSpace)
        val activityScore = calculateActivityScore(adopter.dailyFreeHours, pet.activityLevel)
        val experienceScore = if (adopter.hasExperience) 100.0 else 40.0

        val totalScore = (housingScore * 0.40) + (activityScore * 0.40) + (experienceScore * 0.20)
        return totalScore.roundToInt().coerceIn(0, 100)
    }

    fun calculateSpaceFit(adopter: AdopterProfile, pet: Pet): Int {
        return calculateHousingScore(adopter.housingType, pet.idealSpace).roundToInt()
    }

    fun calculateTimeFit(adopter: AdopterProfile, pet: Pet): Int {
        return calculateActivityScore(adopter.dailyFreeHours, pet.activityLevel).roundToInt()
    }

    fun calculateExperienceFit(adopter: AdopterProfile): Int {
        return if (adopter.hasExperience) 100 else 40
    }

    private fun calculateHousingScore(adopterHousing: String, petIdealSpace: String): Double {
        val housing = adopterHousing.trim().lowercase()
        val space = petIdealSpace.trim().lowercase()

        if (housing.isEmpty() || space.isEmpty()) return 70.0

        val isPetLargeSpace = space.contains("yard") || space.contains("house") || space.contains("landed") || space == "large"
        val isAdopterApartment = housing.contains("apartment") || housing.contains("condo") || housing == "flat"

        if (isPetLargeSpace && isAdopterApartment) {
            return 20.0
        }
        if (housing.contains("yard") || housing.contains("house") || housing.contains("landed")) {
            return 100.0
        }
        if (space.contains("apartment") || space.contains("small") || space.contains("condo")) {
            return 100.0
        }
        return 80.0
    }

    private fun calculateActivityScore(freeHours: Int, petActivityLevel: String): Double {
        val activity = petActivityLevel.trim().lowercase()
        return when {
            activity.contains("high") || activity.contains("active") -> when {
                freeHours >= 4 -> 100.0
                freeHours == 3 -> 75.0
                freeHours == 2 -> 50.0
                else -> 20.0
            }
            activity.contains("medium") || activity.contains("moderate") -> when {
                freeHours >= 2 -> 100.0
                freeHours == 1 -> 60.0
                else -> 30.0
            }
            activity.contains("low") || activity.contains("calm") -> when {
                freeHours >= 1 -> 100.0
                else -> 60.0
            }
            else -> when {
                freeHours >= 4 -> 100.0
                freeHours >= 2 -> 80.0
                else -> 50.0
            }
        }
    }
}
