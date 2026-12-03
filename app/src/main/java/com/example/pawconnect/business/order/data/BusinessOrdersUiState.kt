package com.example.pawconnect.business.order.data

import com.example.pawconnect.user.order.data.UserOrder

/**
 * Whole UI state observed by BusinessOrdersScreen (Module 6 - business side).
 * Each order only contains this business's own products.
 */
data class BusinessOrdersUiState(
    val isLoading: Boolean = false,
    val orders: List<UserOrder> = emptyList(),
    val selectedFilter: String = "All",
    val errorMessage: String? = null,
    val successMessage: String? = null
) {
    val filters: List<String>
        get() = listOf("All", "Processing", "Shipped", "Completed", "Cancelled")

    val filteredOrders: List<UserOrder>
        get() = if (selectedFilter == "All") orders
                else orders.filter { it.status.label == selectedFilter }
}
