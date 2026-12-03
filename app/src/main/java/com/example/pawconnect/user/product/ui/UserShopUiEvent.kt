package com.example.pawconnect.user.product.ui


/** Everything the customer can do in the shop and cart. */
sealed interface UserShopUiEvent {
    data object OnRefresh : UserShopUiEvent
    data class OnSearchTextChange(val text: String) : UserShopUiEvent
    data class OnCategorySelected(val category: String) : UserShopUiEvent
    data class OnPriceSortSelected(val sort: String) : UserShopUiEvent
    data class OnAddToCart(val productId: String) : UserShopUiEvent
    data class OnRemoveFromCart(val productId: String) : UserShopUiEvent
    data object OnClearCart : UserShopUiEvent
    data object OnDismissError : UserShopUiEvent
    data class OnProductClicked(val productId: String) : UserShopUiEvent

    /** Navigation (handled by the Route, not the ViewModel) */
    data object OnCartClicked : UserShopUiEvent
    data object OnProfileClicked : UserShopUiEvent
}
