package com.example.pawconnect.business.service.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.business.service.data.BusinessService
import com.example.pawconnect.business.service.data.PetServiceUiState
import com.example.pawconnect.business.service.ui.PetServiceUiEvent
import com.example.pawconnect.data.mapper.toBusinessService
import com.example.pawconnect.data.mapper.toServiceDto
import com.example.pawconnect.data.mapper.toUserServiceAppointment
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AppointmentDto
import com.example.pawconnect.data.repository.AppointmentRepository
import com.example.pawconnect.data.repository.ServiceRepository
import com.example.pawconnect.data.repository.UserRepository
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import com.example.pawconnect.user.service.data.UserServiceAppointment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Business side of Module 7 (Service Listing) and Module 8 (Appointment Booking). */
class PetServiceBusinessViewModel(
    private val serviceRepository: ServiceRepository = ServiceRepository(),
    private val appointmentRepository: AppointmentRepository = AppointmentRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    // user_id -> full name of each customer who booked one of this business's services (FR 8.3)
    private var customerNames: Map<String, String> = emptyMap()

    private val _uiState = MutableStateFlow(PetServiceUiState(isLoading = true))
    val uiState: StateFlow<PetServiceUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun onEvent(event: PetServiceUiEvent) {
        when (event) {
            is PetServiceUiEvent.OnRefresh -> loadData()
            is PetServiceUiEvent.OnSaveService -> saveService(event.service)
            is PetServiceUiEvent.OnServiceSavedHandled -> _uiState.update { it.copy(isServiceSaved = false) }
            is PetServiceUiEvent.OnDeleteService -> removeService(event.serviceId)
            is PetServiceUiEvent.OnUpdateAppointmentStatus -> updateAppointmentStatus(event.appointmentId, event.status)
            is PetServiceUiEvent.OnCancelBookingsOutsideSchedule -> cancelBookingsOutsideSchedule()
            is PetServiceUiEvent.OnKeepBookingsOutsideSchedule -> _uiState.update { it.copy(bookingsOutsideSchedule = emptyList()) }
            is PetServiceUiEvent.OnDismissMessage -> _uiState.update { it.copy(errorMessage = null, successMessage = null) }
        }
    }

    private fun AppointmentDto.toBusinessAppointment(services: List<BusinessService> = _uiState.value.services): UserServiceAppointment {
        val service = services.firstOrNull { it.id == serviceId }
        return toUserServiceAppointment().copy(
            serviceName = service?.name ?: "Service $serviceId",
            category = service?.category ?: "Others",
            providerName = "Your Business",
            customerName = customerNames[userId] ?: "Customer $userId"
        )
    }

    // Looks up the names of customers not loaded yet, in one query (UserRepository.fetchUsersByIds)
    private suspend fun loadCustomerNames(appointments: List<AppointmentDto>) {
        val missing = appointments.map { it.userId }.filter { it !in customerNames }.distinct()
        if (missing.isEmpty()) return
        customerNames = customerNames + userRepository.fetchUsersByIds(missing)
            .mapNotNull { user -> user.userId?.let { it to user.fullName } }
    }

    private fun loadData() {
        viewModelScope.launch {
            val businessId = UserSession.businessId
            if (businessId == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        services = emptyList(),
                        appointments = emptyList(),
                        errorMessage = "Please log in as a business partner to manage services and bookings."
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isLoading = true) }

            val services = serviceRepository.fetchMyServices(businessId).map { it.toBusinessService() }
            val appointmentDtos = appointmentRepository.fetchBusinessAppointments(businessId)
            loadCustomerNames(appointmentDtos)
            val appointments = appointmentDtos.map { it.toBusinessAppointment(services) }

            _uiState.update {
                it.copy(isLoading = false, services = services, appointments = appointments)
            }
        }
    }

    // FR 7.1 (publish) and FR 7.4 (update)
    private fun saveService(service: BusinessService) {
        val businessId = UserSession.businessId
        if (businessId == null) {
            _uiState.update { it.copy(errorMessage = "Business session not found. Please log in again.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }

            val isNew = service.id.isBlank()
            val dto = service.toServiceDto(businessId)
            val result = if (isNew) serviceRepository.addService(dto) else serviceRepository.updateService(dto)

            result.onSuccess { savedDto ->
                val saved = savedDto.toBusinessService()
                // FR 7.4: list upcoming bookings that no longer fit the new days / hours
                val outsideSchedule = if (isNew) emptyList() else
                    serviceRepository.fetchAppointmentsOutsideSchedule(saved.id)
                        .also { loadCustomerNames(it) }
                        .map { it.toBusinessAppointment() }

                _uiState.update { state ->
                    val updatedList = if (isNew) {
                        listOf(saved) + state.services.filter { it.id != saved.id }
                    } else {
                        state.services.map { if (it.id == saved.id) saved else it }
                    }
                    state.copy(
                        isSaving = false,
                        isServiceSaved = true,
                        services = updatedList,
                        bookingsOutsideSchedule = outsideSchedule,
                        successMessage = when {
                            isNew -> "${saved.name} published."
                            else -> "${saved.name} updated. Price, duration, day and hour changes apply to new bookings only."
                        }
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = e.message ?: "Failed to save service.")
                }
            }
        }
    }

    // FR 7.4: cancel the bookings that fall outside the new schedule (users are notified of the change)
    private fun cancelBookingsOutsideSchedule() {
        val toCancel = _uiState.value.bookingsOutsideSchedule
        _uiState.update { it.copy(bookingsOutsideSchedule = emptyList()) }
        if (toCancel.isEmpty()) return

        viewModelScope.launch {
            var failed = 0
            toCancel.forEach { appt ->
                appointmentRepository.cancelAppointment(appt.appointmentId)
                    .onSuccess { dto -> replaceAppointment(dto) }
                    .onFailure { failed++ }
            }
            val cancelled = toCancel.size - failed
            _uiState.update {
                it.copy(
                    successMessage = if (failed == 0) "$cancelled booking(s) cancelled. The customers will be notified." else null,
                    errorMessage = if (failed > 0) "$cancelled cancelled, $failed could not be cancelled. Please check the bookings list." else null
                )
            }
        }
    }

    // FR 7.5: never booked -> deleted; has history -> deactivated; upcoming bookings -> refused
    private fun removeService(serviceId: String) {
        viewModelScope.launch {
            serviceRepository.removeService(serviceId)
                .onSuccess { outcome ->
                    _uiState.update { state ->
                        when (outcome) {
                            ServiceRepository.RemoveResult.DELETED -> state.copy(
                                services = state.services.filter { it.id != serviceId },
                                successMessage = "Service deleted."
                            )
                            ServiceRepository.RemoveResult.DEACTIVATED -> state.copy(
                                services = state.services.map { if (it.id == serviceId) it.copy(isActive = false) else it },
                                successMessage = "Service has booking history, so it was deactivated: users can no longer see it, and its history is kept."
                            )
                        }
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to remove service.") }
                }
        }
    }

    // FR 8.3 (Confirm / Reject), FR 8.6 (Cancel), FR 8.7 (Completed / No-Show)
    private fun updateAppointmentStatus(appointmentId: String, status: ServiceAppointmentStatus) {
        viewModelScope.launch {
            appointmentRepository.updateStatus(appointmentId, status.label)
                .onSuccess { dto ->
                    replaceAppointment(dto)
                    _uiState.update { it.copy(successMessage = "Booking #$appointmentId is now ${status.label}. The customer will be notified.") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to update appointment status.") }
                }
        }
    }

    private fun replaceAppointment(dto: AppointmentDto) {
        val updated = dto.toBusinessAppointment()
        _uiState.update { state ->
            state.copy(appointments = state.appointments.map { if (it.appointmentId == updated.appointmentId) updated else it })
        }
    }
}
