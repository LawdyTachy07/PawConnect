package com.example.pawconnect.user.service.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.data.mapper.toAppointmentDto
import com.example.pawconnect.data.mapper.toUserService
import com.example.pawconnect.data.mapper.toUserServiceAppointment
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.ServiceDto
import com.example.pawconnect.data.repository.AppointmentRepository
import com.example.pawconnect.data.repository.ServiceRepository
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import com.example.pawconnect.user.service.data.UserService
import com.example.pawconnect.user.service.data.UserServiceAppointment
import com.example.pawconnect.user.service.data.UserServiceUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UserServiceUiEvent {
    object OnRefresh : UserServiceUiEvent
    data class OnSearchTextChange(val text: String) : UserServiceUiEvent
    data class OnCategorySelected(val category: String) : UserServiceUiEvent
    data class OnSortOptionSelected(val option: String) : UserServiceUiEvent
    data class OnBookService(val service: UserService, val date: String, val startTime: String, val remarks: String) : UserServiceUiEvent
    data class OnCancelAppointment(val appointmentId: String) : UserServiceUiEvent
    object OnDismissMessage : UserServiceUiEvent
}

class UserServiceViewModel(
    private val serviceRepository: ServiceRepository = ServiceRepository(),
    private val appointmentRepository: AppointmentRepository = AppointmentRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserServiceUiState(isLoading = true))
    val uiState: StateFlow<UserServiceUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun onEvent(event: UserServiceUiEvent) {
        when (event) {
            is UserServiceUiEvent.OnRefresh -> loadData()
            is UserServiceUiEvent.OnSearchTextChange -> _uiState.update { it.copy(searchText = event.text) }
            is UserServiceUiEvent.OnCategorySelected -> _uiState.update { it.copy(selectedCategory = event.category) }
            is UserServiceUiEvent.OnSortOptionSelected -> _uiState.update { it.copy(selectedSortOption = event.option) }
            is UserServiceUiEvent.OnBookService -> bookService(event.service, event.date, event.startTime, event.remarks)
            is UserServiceUiEvent.OnCancelAppointment -> cancelAppointment(event.appointmentId)
            is UserServiceUiEvent.OnDismissMessage -> _uiState.update { it.copy(errorMessage = null, successMessage = null) }
        }
    }

    private fun loadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            val remoteServices = serviceRepository.fetchServices().map { it.toUserService() }
            val finalServices = if (remoteServices.isNotEmpty()) remoteServices else getSampleServices()

            val dtos = appointmentRepository.fetchMyAppointments()
            val serviceMap = finalServices.associateBy { it.id }
            val mappedAppointments = dtos.map { dto ->
                val matchingService = serviceMap[dto.serviceId]
                dto.toUserServiceAppointment(
                    serviceDto = null,
                    providerName = matchingService?.providerName ?: "PawConnect Care Partner"
                ).copy(
                    serviceName = matchingService?.name ?: "Care Package #${dto.serviceId}",
                    category = matchingService?.category ?: "Grooming",
                    fee = matchingService?.fee ?: 0.0
                )
            }

            _uiState.update {
                it.copy(isLoading = false, services = finalServices, myAppointments = mappedAppointments)
            }
        }
    }

    private fun bookService(service: UserService, date: String, startTime: String, remarks: String) {
        val userId = UserSession.userId ?: "U0001"
        val newAppointment = UserServiceAppointment(
            appointmentId = "AP${(1000..9999).random()}",
            serviceId = service.id,
            serviceName = service.name,
            providerName = service.providerName,
            category = service.category,
            appointmentDate = date,
            startTime = startTime,
            fee = service.fee,
            remarks = remarks,
            status = ServiceAppointmentStatus.PENDING
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val dto = newAppointment.toAppointmentDto(userId)
            val result = appointmentRepository.bookAppointment(dto)

            if (result.isSuccess) {
                val savedDto = result.getOrNull()
                val serviceDto = ServiceDto(
                    serviceId = service.id,
                    businessId = service.businessId.ifBlank { "B0001" },
                    serviceName = service.name,
                    category = service.category,
                    description = service.description,
                    price = service.fee,
                    durationMinutes = 60,
                    availableDays = service.availableDays,
                    startTime = service.startTime,
                    endTime = service.endTime,
                    imageUrl = service.imageUrl
                )
                val finalAppointment = savedDto?.toUserServiceAppointment(
                    serviceDto = serviceDto,
                    providerName = service.providerName
                ) ?: newAppointment

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        myAppointments = listOf(finalAppointment) + state.myAppointments.filter { it.appointmentId != finalAppointment.appointmentId },
                        successMessage = "Appointment for ${service.name} successfully booked for $date at $startTime!"
                    )
                }
            } else {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Failed to book appointment."
                    )
                }
            }
        }
    }

    private fun cancelAppointment(appointmentId: String) {
        viewModelScope.launch {
            val result = appointmentRepository.cancelAppointment(appointmentId)
            if (result.isSuccess) {
                _uiState.update { state ->
                    val updated = state.myAppointments.map {
                        if (it.appointmentId == appointmentId) it.copy(status = ServiceAppointmentStatus.CANCELLED) else it
                    }
                    state.copy(myAppointments = updated, successMessage = "Appointment cancelled.")
                }
            } else {
                _uiState.update { state ->
                    state.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to cancel appointment.")
                }
            }
        }
    }

    private fun getSampleServices(): List<UserService> = listOf(
        UserService(
            id = "S1001",
            name = "Full Pet Grooming & Bath",
            providerName = "Happy Tails Pet Centre",
            category = "Grooming",
            description = "Complete coat wash, blow dry, nail clipping, ear cleaning, and styling.",
            durationMinutes = 60,
            fee = 85.00,
            availableDays = "Mon-Sat",
            startTime = "09:00",
            endTime = "18:00"
        ),
        UserService(
            id = "S1002",
            name = "Medicated Bath & Flea Treatment",
            providerName = "Furry Haven Grooming",
            category = "Bathing",
            description = "Specialized anti-flea shampoo wash, skin soothe treatment, and coat drying.",
            durationMinutes = 45,
            fee = 60.00,
            availableDays = "Mon-Fri",
            startTime = "10:00",
            endTime = "17:00"
        ),
        UserService(
            id = "S1003",
            name = "Overnight Luxury Pet Boarding",
            providerName = "PawStay Lodge Penang",
            category = "Boarding",
            description = "Air-conditioned private suite, 3 walk sessions daily, and live camera updates.",
            durationMinutes = 1440,
            fee = 120.00,
            availableDays = "Mon-Sun",
            startTime = "08:00",
            endTime = "20:00"
        ),
        UserService(
            id = "S1004",
            name = "Basic Obedience Dog Training",
            providerName = "Canine Master Academy",
            category = "Training",
            description = "One-on-one training for sit, stay, heel, recall, and leash manners.",
            durationMinutes = 90,
            fee = 150.00,
            availableDays = "Sat-Sun",
            startTime = "09:00",
            endTime = "16:00"
        )
    )
}
