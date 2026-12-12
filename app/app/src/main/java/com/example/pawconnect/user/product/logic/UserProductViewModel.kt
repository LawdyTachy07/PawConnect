package com.example.pawconnect.user.product.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.data.mapper.toUserPetProduct
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.repository.BusinessRepository
import com.example.pawconnect.data.repository.ProductRepository
import com.example.pawconnect.user.product.data.CartPrefs
import com.example.pawconnect.user.product.data.UserShopUiState
import com.example.pawconnect.user.product.ui.UserShopUiEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UserProductViewModel(
    private val productRepository: ProductRepository = ProductRepository(),
    private val businessRepository: BusinessRepository = BusinessRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserShopUiState(isLoading = true))
    val uiState: StateFlow<UserShopUiState> = _uiState.asStateFlow()

    // The cart belongs to one customer - it is emptied if someone else logs in
    private var cartOwnerId: String? = UserSession.userId

    // True once the cart saved on the phone has been loaded back
    private var cartRestored = false

    init {
        loadProducts()
    }

    // THE SWITCHBOARD
    fun onEvent(event: UserShopUiEvent) {
        when (event) {
            is UserShopUiEvent.OnRefresh -> loadProducts()
            is UserShopUiEvent.OnSearchTextChange -> _uiState.update { it.copy(searchText = event.text) }
            is UserShopUiEvent.OnCategorySelected -> _uiState.update { it.copy(selectedCategory = event.category) }
            is UserShopUiEvent.OnAddToCart -> addToCart(event.productId)
            is UserShopUiEvent.OnRemoveFromCart -> removeFromCart(event.productId)
            is UserShopUiEvent.OnClearCart -> {
                _uiState.update { it.copy(cart = emptyMap()) }
                saveCart()
            }
            is UserShopUiEvent.OnDismissError -> _uiState.update { it.copy(errorMessage = null) }
            is UserShopUiEvent.OnProductClicked -> _uiState.update { it.copy(selectedProductId = event.productId) }
            is UserShopUiEvent.OnPriceSortSelected -> _uiState.update { it.copy(selectedPriceSort = event.sort) }
            is UserShopUiEvent.OnCartClicked,
            is UserShopUiEvent.OnProfileClicked -> {
                // Navigation is handled by UserShopRoute
            }
        }
    }

    // READ: all products from Supabase (the same rows the businesses manage)
    private fun loadProducts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            if (cartOwnerId != UserSession.userId) {
                cartOwnerId = UserSession.userId
                cartRestored = false
                _uiState.update { it.copy(cart = emptyMap()) }
            }

            // Bring back the cart this customer had before logging out / closing the app
            if (!cartRestored && CartPrefs.isReady) {
                val savedCart = CartPrefs.load(cartOwnerId)
                cartRestored = true
                _uiState.update { it.copy(cart = savedCart) }
            }

            // Shop names, so the details page can show who sells each product
            val shopNames = businessRepository.fetchBusinesses()
                .associate { it.businessId.orEmpty() to it.businessName }
            val products = productRepository.fetchProducts()
                .map { it.toUserPetProduct(shopNames[it.businessId].orEmpty()) }

            _uiState.update { state ->
                // Keep the cart valid: drop deleted / sold-out products, and never more than the stock
                val stockById = products.associate { it.id to it.stockQuantity }
                val checkedCart = state.cart
                    .mapValues { (productId, quantity) -> minOf(quantity, stockById[productId] ?: 0) }
                    .filterValues { it > 0 }

                state.copy(isLoading = false, products = products, cart = checkedCart)
            }
            saveCart()
        }
    }

    // Keep the phone copy of the cart the same as the cart on screen
    private fun saveCart() {
        if (cartRestored) CartPrefs.save(cartOwnerId, _uiState.value.cart)
    }

    private fun addToCart(productId: String) {
        _uiState.update { state ->
            val product = state.products.find { it.id == productId } ?: return@update state
            val inCart = state.quantityInCart(productId)
            when {
                product.isSoldOut ->
                    state.copy(errorMessage = "${product.name} is sold out.")
                inCart >= product.stockQuantity ->
                    state.copy(errorMessage = "Only ${product.stockQuantity} unit(s) of ${product.name} in stock.")
                else ->
                    state.copy(cart = state.cart + (productId to inCart + 1))
            }
        }
        saveCart()
    }

    private fun removeFromCart(productId: String) {
        _uiState.update { state ->
            val inCart = state.quantityInCart(productId)
            when {
                inCart <= 0 -> state
                inCart == 1 -> state.copy(cart = state.cart - productId)
                else -> state.copy(cart = state.cart + (productId to inCart - 1))
            }
        }
        saveCart()
    }
}