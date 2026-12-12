package com.example.pawconnect.user.service.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.UserManagement.ui.WalletManager
import com.example.pawconnect.data.mapper.toUserService
import com.example.pawconnect.data.mapper.toUserServiceAppointment
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AppointmentDto
import com.example.pawconnect.data.remote.dto.ServiceDto
import com.example.pawconnect.data.repository.AppointmentRepository
import com.example.pawconnect.data.repository.BusinessRepository
import com.example.pawconnect.data.repository.ServiceRepository
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import com.example.pawconnect.user.service.data.UserService
import com.example.pawconnect.user.service.data.UserServiceAppointment
import com.example.pawconnect.user.service.data.UserServiceUiState
import kotlinx.coroutines.async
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
    data class OnBookService(
        val service: UserService,
        val date: String,
        val startTime: String,
        val petName: String,
        val remarks: String
    ) : UserServiceUiEvent
    data class OnRescheduleAppointment(val appointment: UserServiceAppointment, val date: String, val startTime: String) : UserServiceUiEvent
    data class OnCancelAppointment(val appointmentId: String) : UserServiceUiEvent
    object OnClearBookingError : UserServiceUiEvent
    object OnDismissBookingConfirmation : UserServiceUiEvent
    object OnDismissMessage : UserServiceUiEvent
}

/** User side of Module 7 (browse services) and Module 8 (book, reschedule, cancel, history). */
class UserServiceViewModel(
    private val serviceRepository: ServiceRepository = ServiceRepository(),
    private val appointmentRepository: AppointmentRepository = AppointmentRepository(),
    private val businessRepository: BusinessRepository = BusinessRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserServiceUiState(isLoading = true))
    val uiState: StateFlow<UserServiceUiState> = _uiState.asStateFlow()

    // Services and provider names, also for deactivated services that still appear in booking history
    private val serviceCache = mutableMapOf<String, ServiceDto>()
    private var providerNames: Map<String, String> = emptyMap()

    init {
        loadData()
    }

    fun onEvent(event: UserServiceUiEvent) {
        when (event) {
            is UserServiceUiEvent.OnRefresh -> loadData()
            is UserServiceUiEvent.OnSearchTextChange -> _uiState.update { it.copy(searchText = event.text) }
            is UserServiceUiEvent.OnCategorySelected -> _uiState.update { it.copy(selectedCategory = event.category) }
            is UserServiceUiEvent.OnSortOptionSelected -> _uiState.update { it.copy(selectedSortOption = event.option) }
            is UserServiceUiEvent.OnBookService -> bookService(event.service, event.date, event.startTime, event.petName, event.remarks)
            is UserServiceUiEvent.OnRescheduleAppointment -> reschedule(event.appointment, event.date, event.startTime)
            is UserServiceUiEvent.OnCancelAppointment -> cancelAppointment(event.appointmentId)
            is UserServiceUiEvent.OnClearBookingError -> _uiState.update { it.copy(bookingError = null) }
            is UserServiceUiEvent.OnDismissBookingConfirmation -> _uiState.update { it.copy(bookingConfirmation = null) }
            is UserServiceUiEvent.OnDismissMessage -> _uiState.update { it.copy(errorMessage = null, successMessage = null) }
        }
    }

    private fun AppointmentDto.toAppointment(): UserServiceAppointment {
        val service = serviceCache[serviceId]
        return toUserServiceAppointment(
            serviceDto = service,
            providerName = service?.let { providerNames[it.businessId] } ?: ""
        )
    }

    private fun loadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            // FR 7.3: active services with each provider's real name
            val servicesJob = async { serviceRepository.fetchServices() }
            val businessesJob = async { businessRepository.fetchBusinesses() }
            val appointmentsJob = async { appointmentRepository.fetchMyAppointments() }

            val serviceDtos = servicesJob.await()
            providerNames = businessesJob.await().mapNotNull { b -> b.businessId?.let { it to b.businessName } }.toMap()
            val appointmentDtos = appointmentsJob.await()

            serviceDtos.forEach { dto -> dto.serviceId?.let { serviceCache[it] = dto } }
            val missing = appointmentDtos.map { it.serviceId }.distinct().filter { it !in serviceCache }
            serviceRepository.fetchServicesByIds(missing).forEach { dto -> dto.serviceId?.let { serviceCache[it] = dto } }

            val services = serviceDtos.map { it.toUserService(providerNames[it.businessId] ?: "PawConnect Partner") }
            val appointments = appointmentDtos.map { it.toAppointment() }

            _uiState.update {
                it.copy(isLoading = false, services = services, myAppointments = appointments)
            }
        }
    }

    // FR 8.1 / 8.2 - checks wallet balance, saves booking as Pending, then deducts wallet & logs transaction
    private fun bookService(service: UserService, date: String, startTime: String, petName: String, remarks: String) {
        val userId = UserSession.userId
        if (userId == null) {
            _uiState.update { it.copy(bookingError = "Please log in as a user to book a service.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingBooking = true, bookingError = null) }

            WalletManager.syncWithSupabase()
            if (service.fee > 0.0 && WalletManager.balance < service.fee) {
                _uiState.update {
                    it.copy(
                        isSubmittingBooking = false,
                        bookingError = "Insufficient wallet balance (RM %.2f). Please top up in My Wallet first.".format(WalletManager.balance)
                    )
                }
                return@launch
            }

            val request = AppointmentDto(
                userId = userId,
                serviceId = service.id,
                appointmentDate = date,
                startTime = "$startTime:00",
                petName = petName.trim(),
                remarks = remarks.trim().ifBlank { null }
            )
            appointmentRepository.bookAppointment(request)
                .onSuccess { saved ->
                    val appointment = saved.toAppointment()
                    if (service.fee > 0.0) {
                        val ref = appointment.appointmentId.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                        WalletManager.deduct(
                            amount = service.fee,
                            description = "Service Booking: ${service.name}$ref"
                        )
                    }
                    _uiState.update { state ->
                        state.copy(
                            isSubmittingBooking = false,
                            myAppointments = listOf(appointment) + state.myAppointments.filter { it.appointmentId != appointment.appointmentId },
                            bookingConfirmation = appointment
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isSubmittingBooking = false, bookingError = e.message ?: "Failed to book appointment.") }
                }
        }
    }

    // FR 8.5 - goes back to Pending; the database re-checks the new slot
    private fun reschedule(appointment: UserServiceAppointment, date: String, startTime: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingBooking = true, bookingError = null) }
            appointmentRepository.rescheduleAppointment(appointment.appointmentId, date, "$startTime:00")
                .onSuccess { saved ->
                    val updated = saved.toAppointment()
                    _uiState.update { state ->
                        state.copy(
                            isSubmittingBooking = false,
                            myAppointments = state.myAppointments.map { if (it.appointmentId == updated.appointmentId) updated else it },
                            bookingConfirmation = updated
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isSubmittingBooking = false, bookingError = e.message ?: "Failed to reschedule appointment.") }
                }
        }
    }

    // FR 8.6 - cancels the appointment, releases the slot, and refunds the fee back to the wallet
    private fun cancelAppointment(appointmentId: String) {
        viewModelScope.launch {
            val existing = _uiState.value.myAppointments.find { it.appointmentId == appointmentId }
            appointmentRepository.cancelAppointment(appointmentId)
                .onSuccess { saved ->
                    val updated = saved.toAppointment()
                    val refundAmount = saved.bookedPrice ?: existing?.fee ?: updated.fee
                    val alreadyCancelled = existing?.status == ServiceAppointmentStatus.CANCELLED

                    WalletManager.syncWithSupabase()
                    if (refundAmount > 0.0 && !alreadyCancelled && !WalletManager.hasRefundFor(appointmentId)) {
                        WalletManager.refund(
                            amount = refundAmount,
                            description = "Service Refund: ${updated.serviceName} (#$appointmentId)"
                        )
                        _uiState.update { state ->
                            state.copy(
                                myAppointments = state.myAppointments.map { if (it.appointmentId == updated.appointmentId) updated else it },
                                successMessage = "Appointment #$appointmentId cancelled & RM %.2f refunded to your wallet.".format(refundAmount)
                            )
                        }
                    } else {
                        _uiState.update { state ->
                            state.copy(
                                myAppointments = state.myAppointments.map { if (it.appointmentId == updated.appointmentId) updated else it },
                                successMessage = "Appointment #$appointmentId cancelled."
                            )
                        }
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to cancel appointment.") }
                }
        }
    }
}