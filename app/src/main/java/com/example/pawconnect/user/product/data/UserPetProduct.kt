package com.example.pawconnect.user.product.data

/** One product card in the customer's shop (made from a PRODUCT row by ProductMapper). */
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
    val businessName: String = ""          // shop that sells it (shown on the details page)
) {
    val isSoldOut: Boolean
        get() = stockQuantity <= 0

    /** Small label on the card, e.g. "Only 3 left". */
    val badge: String
        get() = when {
            stockQuantity <= 0 -> "Sold out"
            stockQuantity <= minStockLevel -> "Only $stockQuantity left"
            else -> "In stock"
        }
}
