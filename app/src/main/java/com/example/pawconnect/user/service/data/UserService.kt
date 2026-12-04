package com.example.pawconnect.user.service.data

data class UserService(
    val id: String,
    val businessId: String = "",
    val name: String,
    val providerName: String = "PawConnect Care Partner",
    val category: String,
    val description: String,
    val durationMinutes: Int,
    val fee: Double,
    val availableDays: String = "Mon-Sat",
    val startTime: String = "09:00",
    val endTime: String = "18:00",
    val imageUrl: String? = null
) {
    val formattedDuration: String
        get() = when {
            durationMinutes >= 60 -> {
                val hours = durationMinutes / 60
                val mins = durationMinutes % 60
                if (mins == 0) "$hours hr" else "$hours hr $mins mins"
            }
            else -> "$durationMinutes mins"
        }

    val formattedSchedule: String
        get() = "$availableDays • $startTime to $endTime"
}

data class UserServiceUiState(
    val isLoading: Boolean = false,
    val searchText: String = "",
    val selectedCategory: String = "All",
    val selectedSortOption: String = "Default",
    val services: List<UserService> = emptyList(),
    val myAppointments: List<UserServiceAppointment> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null
) {
    val categories: List<String> = listOf("All", "Grooming", "Bathing", "Boarding", "Training", "Veterinary", "Others")
    val sortOptions: List<String> = listOf("Default", "Price: Low to High", "Price: High to Low", "Duration: Shortest First")

    val filteredServices: List<UserService>
        get() {
            var list = services.filter { service ->
                val matchesSearch = searchText.isBlank() ||
                        service.name.contains(searchText, ignoreCase = true) ||
                        service.description.contains(searchText, ignoreCase = true) ||
                        service.providerName.contains(searchText, ignoreCase = true)

                val matchesCategory = selectedCategory == "All" ||
                        service.category.equals(selectedCategory, ignoreCase = true)

                matchesSearch && matchesCategory
            }

            return when (selectedSortOption) {
                "Price: Low to High" -> list.sortedBy { it.fee }
                "Price: High to Low" -> list.sortedByDescending { it.fee }
                "Duration: Shortest First" -> list.sortedBy { it.durationMinutes }
                else -> list
            }
        }
}
