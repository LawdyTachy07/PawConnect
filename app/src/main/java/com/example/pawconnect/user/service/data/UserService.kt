package com.example.pawconnect.user.service.data

data class UserService(
    val id: String,
    val businessId: String = "",
    val name: String,
    val providerName: String = "",
    val category: String,
    val description: String,
    val durationMinutes: Int,
    val fee: Double,
    val capacity: Int = 1,
    val availableDays: List<String> = emptyList(),
    val startTime: String = "09:00", // HH:MM
    val endTime: String = "18:00", // HH:MM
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

    val formattedDays: String get() = MalaysiaTime.formatDays(availableDays)

    val formattedHours: String get() = "$startTime to $endTime"

    val formattedSchedule: String
        get() = "$formattedDays • $formattedHours"
}

data class UserServiceUiState(
    val isLoading: Boolean = false,
    val searchText: String = "",
    val selectedCategory: String = "All",
    val selectedSortOption: String = "Default",
    val services: List<UserService> = emptyList(),
    val myAppointments: List<UserServiceAppointment> = emptyList(),
    val isSubmittingBooking: Boolean = false,
    val bookingError: String? = null,
    val bookingConfirmation: UserServiceAppointment? = null, // FR 8.2 - shown with its reference number
    val errorMessage: String? = null,
    val successMessage: String? = null
) {
    // Same values as services.category in the database (Data Dictionary Table 3.10)
    val categories: List<String> = listOf("All", "Grooming", "Veterinary", "Boarding", "Training", "Others")
    val sortOptions: List<String> = listOf("Default", "Price: Low to High", "Price: High to Low", "Duration: Shortest First")

    val filteredServices: List<UserService>
        get() {
            val list = services.filter { service ->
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

    // FR 8.4
    fun upcomingAppointments(nowKey: String = MalaysiaTime.nowKey()): List<UserServiceAppointment> =
        myAppointments.filter { it.isUpcoming(nowKey) }
            .sortedWith(compareBy({ it.appointmentDate }, { it.startTime }))

    fun pastAppointments(nowKey: String = MalaysiaTime.nowKey()): List<UserServiceAppointment> =
        myAppointments.filterNot { it.isUpcoming(nowKey) }
            .sortedWith(compareByDescending<UserServiceAppointment> { it.appointmentDate }.thenByDescending { it.startTime })
}
