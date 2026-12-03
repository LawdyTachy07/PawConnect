package com.example.pawconnect.user.order.data

/**
 * Whole UI state observed by UserCheckoutScreen (Module 6 - customer side).
 */
data class CheckoutUiState(
    val cartItems: List<OrderItem> = emptyList(),
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val nameError: String? = null,
    val phoneError: String? = null,
    val addressError: String? = null,
    val attemptedSubmit: Boolean = false,      // after the first tap, fields are checked while typing
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val placedOrderId: String? = null,
    val isOrderPlaced: Boolean = false
) {
    val subtotal: Double
        get() = cartItems.sumOf { it.lineTotal }

    /** FR 6.2: RM 5.00 delivery fee, free when the items cost RM 100 or more */
    val deliveryFee: Double
        get() = if (subtotal == 0.0 || subtotal >= 100.0) 0.0 else 5.0

    /** What the customer pays: items + delivery fee */
    val total: Double
        get() = subtotal + deliveryFee

    /** 5% platform fee (already included in the total) */
    val platformFee: Double
        get() = subtotal * 0.05
}
