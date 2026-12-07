package com.example.pawconnect.business.listings.data

object PetLocationData {
    // Preset data for Malaysia States & Cities
    val malaysiaStates = listOf(
        "Selangor", "Kuala Lumpur", "Penang", "Johor", "Perak",
        "Kedah", "Malacca", "Negeri Sembilan", "Pahang", "Sabah",
        "Sarawak", "Kelantan", "Terengganu", "Perlis", "Putrajaya", "Labuan"
    )

    val malaysiaCitiesMap = mapOf(
        "Selangor" to listOf("Petaling Jaya", "Subang Jaya", "Shah Alam", "Puchong", "Klang", "Cyberjaya", "Rawang", "Kajang", "Other"),
        "Kuala Lumpur" to listOf("Bangsar", "Mont Kiara", "Cheras", "Kepong", "Bukit Bintang", "Setapak", "Ampang", "Other"),
        "Penang" to listOf("George Town", "Tanjong Bungah", "Bayan Lepas", "Butterworth", "Bukit Mertajam", "Other"),
        "Johor" to listOf("Johor Bahru", "Batu Pahat", "Muar", "Skudai", "Kluang", "Iskandar Puteri", "Other"),
        "Perak" to listOf("Ipoh", "Taiping", "Teluk Intan", "Kampar", "Sitiawan", "Other"),
        "Kedah" to listOf("Alor Setar", "Sungai Petani", "Kulim", "Langkawi", "Other"),
        "Malacca" to listOf("Melaka City", "Ayer Keroh", "Alor Gajah", "Jasin", "Other"),
        "Negeri Sembilan" to listOf("Seremban", "Port Dickson", "Nilai", "Other"),
        "Pahang" to listOf("Kuantan", "Temerloh", "Bentong", "Cameron Highlands", "Other"),
        "Sabah" to listOf("Kota Kinabalu", "Sandakan", "Tawau", "Other"),
        "Sarawak" to listOf("Kuching", "Miri", "Sibu", "Bintulu", "Other"),
        "Kelantan" to listOf("Kota Bharu", "Tanah Merah", "Other"),
        "Terengganu" to listOf("Kuala Terengganu", "Dungun", "Other"),
        "Perlis" to listOf("Kangar", "Arau", "Other"),
        "Putrajaya" to listOf("Precinct 1", "Precinct 8", "Precinct 11", "Precinct 15", "Other"),
        "Labuan" to listOf("Victoria", "Other")
    )

    val breedPresets = listOf(
        "Dog",
        "Cat",
        "Rabbit",
        "Bird",
        "Hamster",
        "Other"
    )

    /**
     * Resolves registered state and city from business address string against Malaysia location data.
     */
    fun resolveShelterStateAndCity(businessAddress: String?): Pair<String, String> {
        if (businessAddress.isNullOrBlank()) return "Selangor" to "Petaling Jaya"

        var matchedState = "Selangor"
        for (st in malaysiaStates) {
            if (businessAddress.contains(st, ignoreCase = true)) {
                matchedState = st
                break
            }
        }

        val cities = malaysiaCitiesMap[matchedState] ?: emptyList()
        var matchedCity = cities.firstOrNull { it != "Other" } ?: "Petaling Jaya"
        for (ct in cities) {
            if (ct != "Other" && businessAddress.contains(ct, ignoreCase = true)) {
                matchedCity = ct
                break
            }
        }

        return matchedState to matchedCity
    }
}
