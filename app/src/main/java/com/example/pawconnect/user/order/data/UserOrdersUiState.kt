package com.example.pawconnect.user.order.data

data class UserOrdersUiState(
    val isLoading: Boolean = false,
    val orders: List<UserOrder> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null
)
