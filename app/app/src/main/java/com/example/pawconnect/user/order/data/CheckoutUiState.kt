package com.example.pawconnect.user.order.data

import com.example.pawconnect.user.order.logic.DeliveryFee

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
    val placedTotal: Double? = null,           // total saved by Supabase (uses the prices at the moment of ordering)
    val isOrderPlaced: Boolean = false
) {
    val subtotal: Double
        get() = cartItems.sumOf { it.lineTotal }

    /** FR 6.2: RM 5.00 delivery, free when the items cost RM 100 or more */
    val deliveryFee: Double
        get() = DeliveryFee.forSubtotal(subtotal)

    /** What the customer pays: items + delivery fee */
    val total: Double
        get() = subtotal + deliveryFee

    /** 5% platform fee (already included in the item prices, taken from the shop's payout) */
    val platformFee: Double
        get() = subtotal * 0.05
}
