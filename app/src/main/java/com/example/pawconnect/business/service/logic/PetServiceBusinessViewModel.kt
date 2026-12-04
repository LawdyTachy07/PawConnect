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
import com.example.pawconnect.data.repository.AppointmentRepository
import com.example.pawconnect.data.repository.ServiceRepository
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PetServiceBusinessViewModel(
    private val serviceRepository: ServiceRepository = ServiceRepository(),
    private val appointmentRepository: AppointmentRepository = AppointmentRepository()
) : ViewModel() {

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
            is PetServiceUiEvent.OnDeleteService -> deleteService(event.serviceId)
            is PetServiceUiEvent.OnUpdateAppointmentStatus -> updateAppointmentStatus(event.appointmentId, event.status)
            is PetServiceUiEvent.OnDismissMessage -> _uiState.update { it.copy(errorMessage = null, successMessage = null) }
        }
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

            val remoteServices = serviceRepository.fetchMyServices(businessId).map { it.toBusinessService() }
            val serviceMap = remoteServices.associateBy { it.id }

            val appointmentDtos = appointmentRepository.fetchBusinessAppointments(businessId)
            val mappedAppointments = appointmentDtos.map { dto ->
                val matchingService = serviceMap[dto.serviceId]
                dto.toUserServiceAppointment(
                    serviceDto = null,
                    providerName = "Your Business"
                ).copy(
                    serviceName = matchingService?.name ?: "Care Package #${dto.serviceId}",
                    category = matchingService?.category ?: "Grooming",
                    fee = matchingService?.fee ?: 0.0
                )
            }

            _uiState.update {
                it.copy(isLoading = false, services = remoteServices, appointments = mappedAppointments)
            }
        }
    }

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

            if (result.isSuccess) {
                val savedService = result.getOrNull()?.toBusinessService() ?: service
                _uiState.update { state ->
                    val updatedList = if (isNew) {
                        listOf(savedService) + state.services.filter { it.id != savedService.id }
                    } else {
                        state.services.map { if (it.id == savedService.id) savedService else it }
                    }
                    state.copy(
                        isSaving = false,
                        isServiceSaved = true,
                        services = updatedList,
                        successMessage = if (isNew) "${service.name} published." else "${service.name} updated."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Failed to save service."
                    )
                }
            }
        }
    }

    private fun deleteService(serviceId: String) {
        viewModelScope.launch {
            val result = serviceRepository.deleteService(serviceId)
            if (result.isSuccess) {
                _uiState.update { state ->
                    state.copy(
                        services = state.services.filter { it.id != serviceId },
                        successMessage = "Service removed from active listings."
                    )
                }
            } else {
                _uiState.update { it.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to delete service.") }
            }
        }
    }

    private fun updateAppointmentStatus(appointmentId: String, status: ServiceAppointmentStatus) {
        viewModelScope.launch {
            val result = appointmentRepository.updateStatus(appointmentId, status.label)
            if (result.isSuccess) {
                _uiState.update { state ->
                    val updated = state.appointments.map {
                        if (it.appointmentId == appointmentId) it.copy(status = status) else it
                    }
                    state.copy(
                        appointments = updated,
                        successMessage = "Appointment status updated to ${status.label}."
                    )
                }
            } else {
                _uiState.update { it.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to update appointment status.") }
            }
        }
    }
}
