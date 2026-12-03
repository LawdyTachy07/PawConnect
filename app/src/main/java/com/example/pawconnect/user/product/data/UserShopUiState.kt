package com.example.pawconnect.user.product.data

import com.example.pawconnect.data.model.ProductCategory
import com.example.pawconnect.user.order.data.OrderItem

/**
 * Whole UI state observed by the customer's shop and cart (Module 5 - customer side).
 */
data class UserShopUiState(
    val isLoading: Boolean = false,
    val products: List<UserPetProduct> = emptyList(),
    val cart: Map<String, Int> = emptyMap(),          // product id -> quantity
    val searchText: String = "",
    val selectedCategory: String = "All",
    val selectedProductId: String? = null,          // product opened on the details page
    val errorMessage: String? = null
) {
    /** The product shown on the details page */
    val selectedProduct: UserPetProduct?
        get() = products.find { it.id == selectedProductId }

    val categories: List<String>
        get() = listOf("All") + ProductCategory.ALL

    /** Products after the search box and category chip are applied */
    val filteredProducts: List<UserPetProduct>
        get() = products.filter { product ->
            val matchesSearch = searchText.isBlank() ||
                    product.name.contains(searchText, ignoreCase = true) ||
                    product.description.contains(searchText, ignoreCase = true)
            val matchesCategory = selectedCategory == "All" ||
                    product.category.equals(selectedCategory, ignoreCase = true)
            matchesSearch && matchesCategory
        }

    val cartItemCount: Int
        get() = cart.values.sum()

    /** Products that are in the cart */
    val cartProducts: List<UserPetProduct>
        get() = products.filter { (cart[it.id] ?: 0) > 0 }

    val cartSubtotal: Double
        get() = cartProducts.sumOf { it.price * quantityInCart(it.id) }

    /** The cart as order lines, passed to Checkout (Module 6) */
    val cartItems: List<OrderItem>
        get() = cartProducts.map { product ->
            OrderItem(
                productId = product.id,
                productName = product.name,
                price = product.price,
                quantity = quantityInCart(product.id)
            )
        }

    fun quantityInCart(productId: String): Int = cart[productId] ?: 0
}
