package com.example.pawconnect.user.product.data

data class UserPetProduct(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val price: Double,
    val stockQuantity: Int = 10,
    val minStockLevel: Int = 5,
    val imageUrl: String? = null,
    val businessId: String = "",
    val businessName: String = ""
) {
    val isSoldOut: Boolean
        get() = stockQuantity <= 0

    val badge: String
        get() = when {
            stockQuantity <= 0 -> "Sold out"
            stockQuantity <= minStockLevel -> "Only $stockQuantity left"
            else -> "In stock"
        }
}
