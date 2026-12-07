package com.example.pawconnect.business.service.ui

import com.example.pawconnect.business.service.data.BusinessService
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus

sealed interface PetServiceUiEvent {
    object OnRefresh : PetServiceUiEvent
    data class OnSaveService(val service: BusinessService, val imageBytes: ByteArray? = null) : PetServiceUiEvent
    object OnServiceSavedHandled : PetServiceUiEvent
    data class OnDeleteService(val serviceId: String) : PetServiceUiEvent
    data class OnUpdateAppointmentStatus(val appointmentId: String, val status: ServiceAppointmentStatus) : PetServiceUiEvent
    object OnCancelBookingsOutsideSchedule : PetServiceUiEvent // FR 7.4
    object OnKeepBookingsOutsideSchedule : PetServiceUiEvent  // FR 7.4
    object OnDismissMessage : PetServiceUiEvent
}
