package com.example.pawconnect.user.order.data

import com.example.pawconnect.user.order.logic.DeliveryFee

data class CheckoutUiState(
    val cartItems: List<OrderItem> = emptyList(),
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val nameError: String? = null,
    val phoneError: String? = null,
    val addressError: String? = null,
    val attemptedSubmit: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val placedOrderId: String? = null,
    val placedTotal: Double? = null,
    val isOrderPlaced: Boolean = false
) {
    val subtotal: Double
        get() = cartItems.sumOf { it.lineTotal }

    val deliveryFee: Double
        get() = DeliveryFee.forSubtotal(subtotal)

    val total: Double
        get() = subtotal + deliveryFee

    val platformFee: Double
        get() = subtotal * 0.05
}
