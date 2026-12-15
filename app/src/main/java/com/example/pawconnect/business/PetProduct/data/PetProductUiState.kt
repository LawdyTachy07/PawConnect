package com.example.pawconnect.business.PetProduct.data

data class PetProductUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val products: List<BusinessProduct> = emptyList(),
    val ordersToShip: Int = 0,
    val isProductSaved: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
) {
    val totalProducts: Int
        get() = products.size

    val totalUnits: Int
        get() = products.sumOf { it.stockQuantity }

    val lowStockProducts: List<BusinessProduct>
        get() = products.filter { it.isLowStock }

    val lowStockCount: Int
        get() = lowStockProducts.size
}
