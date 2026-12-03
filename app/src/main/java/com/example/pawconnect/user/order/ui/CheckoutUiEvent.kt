package com.example.pawconnect.user.order.ui

/** Everything the customer can do on the checkout page. */
sealed interface CheckoutUiEvent {
    data class OnNameChange(val name: String) : CheckoutUiEvent
    data class OnPhoneChange(val phone: String) : CheckoutUiEvent
    data class OnAddressChange(val address: String) : CheckoutUiEvent
    data object OnConfirmOrderClicked : CheckoutUiEvent
    data object OnOrderPlacedHandled : CheckoutUiEvent

    /** Navigation (handled by the Route, not the ViewModel) */
    data object OnNavigateBack : CheckoutUiEvent
}
