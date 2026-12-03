package com.example.pawconnect.user.order.ui

/** Everything the customer can do on My Orders. */
sealed interface UserOrdersUiEvent {
    data object OnRefresh : UserOrdersUiEvent
    data class OnCancelOrder(val orderId: String) : UserOrdersUiEvent
    data object OnDismissMessage : UserOrdersUiEvent

    /** Navigation (handled by the Route, not the ViewModel) */
    data object OnNavigateBack : UserOrdersUiEvent
}
