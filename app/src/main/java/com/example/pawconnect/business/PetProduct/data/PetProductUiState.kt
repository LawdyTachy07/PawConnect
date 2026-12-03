package com.example.pawconnect.business.PetProduct.data

/**
 * Whole UI state observed by PetProductBusinessScreen (Module 5 - business side).
 */
data class PetProductUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val products: List<BusinessProduct> = emptyList(),
    val ordersToShip: Int = 0,                    // orders still waiting to be shipped (banner at the top)
    val isProductSaved: Boolean = false,          // true right after Add / Edit is saved -> close the form
    val errorMessage: String? = null,
    val successMessage: String? = null
) {
    val totalProducts: Int
        get() = products.size

    val totalUnits: Int
        get() = products.sumOf { it.stockQuantity }

    /** Unique Feature 3: products at or below their minimum stock level */
    val lowStockProducts: List<BusinessProduct>
        get() = products.filter { it.isLowStock }

    val lowStockCount: Int
        get() = lowStockProducts.size
}
