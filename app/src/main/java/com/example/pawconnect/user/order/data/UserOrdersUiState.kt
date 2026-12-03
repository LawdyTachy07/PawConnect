package com.example.pawconnect.user.order.data

/**
 * Whole UI state observed by UserOrdersScreen (Module 6 - customer's order history).
 */
data class UserOrdersUiState(
    val isLoading: Boolean = false,
    val orders: List<UserOrder> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null
)
