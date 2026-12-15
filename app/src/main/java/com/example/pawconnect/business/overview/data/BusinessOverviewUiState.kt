package com.example.pawconnect.business.overview.data

import com.example.pawconnect.business.PetProduct.data.BusinessProduct
import com.example.pawconnect.user.order.data.UserOrder

data class BusinessOverviewUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,

    val businessName: String = "",
    val businessType: String = "",

    val totalProducts: Int = 0,
    val lowStockProducts: List<BusinessProduct> = emptyList(),
    val ordersToShip: Int = 0,
    val salesThisMonth: Double = 0.0,
    val recentOrders: List<UserOrder> = emptyList(),

    val petsAvailable: Int = 0,
    val pendingApplications: Int = 0,

    val upcomingBookings: Int = 0,
    val openComplaints: Int = 0
) {
    val lowStockCount: Int
        get() = lowStockProducts.size

    val hasAlerts: Boolean
        get() = lowStockCount > 0 || ordersToShip > 0 || pendingApplications > 0
}
