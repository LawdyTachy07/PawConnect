package com.example.pawconnect.user.order.ui

sealed interface CheckoutUiEvent {
    data class OnNameChange(val name: String) : CheckoutUiEvent
    data class OnPhoneChange(val phone: String) : CheckoutUiEvent
    data class OnAddressChange(val address: String) : CheckoutUiEvent
    data object OnConfirmOrderClicked : CheckoutUiEvent
    data object OnOrderPlacedHandled : CheckoutUiEvent

    data object OnNavigateBack : CheckoutUiEvent
}
