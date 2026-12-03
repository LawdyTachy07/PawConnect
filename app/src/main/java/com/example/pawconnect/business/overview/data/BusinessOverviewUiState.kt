package com.example.pawconnect.business.overview.data

import com.example.pawconnect.business.PetProduct.data.BusinessProduct
import com.example.pawconnect.user.order.data.UserOrder

/**
 * Whole UI state observed by BusinessOverviewScreen (the business dashboard).
 * Every number comes from Supabase for the logged-in business.
 */
data class BusinessOverviewUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,

    // Header
    val businessName: String = "",
    val businessType: String = "",

    // Shop - Module 5 & 6
    val totalProducts: Int = 0,
    val lowStockProducts: List<BusinessProduct> = emptyList(),
    val ordersToShip: Int = 0,
    val salesThisMonth: Double = 0.0,
    val recentOrders: List<UserOrder> = emptyList(),

    // Adoption
    val petsAvailable: Int = 0,
    val pendingApplications: Int = 0,

    // Services
    val upcomingBookings: Int = 0,
    val openComplaints: Int = 0
) {
    val lowStockCount: Int
        get() = lowStockProducts.size

    /** Something needs the business's attention */
    val hasAlerts: Boolean
        get() = lowStockCount > 0 || ordersToShip > 0 || pendingApplications > 0
}
