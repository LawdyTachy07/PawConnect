package com.example.pawconnect.business.order.ui

/** Everything the business can do on the Orders tab. */
sealed interface BusinessOrdersUiEvent {
    data object OnRefresh : BusinessOrdersUiEvent
    data class OnFilterSelected(val filter: String) : BusinessOrdersUiEvent
    data class OnMarkShipped(val orderId: String) : BusinessOrdersUiEvent
    data class OnMarkCompleted(val orderId: String) : BusinessOrdersUiEvent
    data object OnDismissMessage : BusinessOrdersUiEvent
}
