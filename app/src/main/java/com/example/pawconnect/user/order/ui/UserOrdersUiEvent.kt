package com.example.pawconnect.user.order.ui

sealed interface UserOrdersUiEvent {
    data object OnRefresh : UserOrdersUiEvent
    data class OnCancelOrder(val orderId: String) : UserOrdersUiEvent
    data object OnDismissMessage : UserOrdersUiEvent

    data object OnNavigateBack : UserOrdersUiEvent
}
