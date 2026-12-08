package com.example.pawconnect.business.PetProduct.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.business.PetProduct.data.BusinessProduct
import com.example.pawconnect.business.PetProduct.data.PetProductUiState
import com.example.pawconnect.business.PetProduct.ui.PetProductUiEvent
import com.example.pawconnect.data.mapper.toBusinessProduct
import com.example.pawconnect.data.mapper.toProductDto
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.repository.OrderRepository
import com.example.pawconnect.data.repository.ProductRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PetProductBusinessViewModel(
    private val productRepository: ProductRepository = ProductRepository(),
    private val orderRepository: OrderRepository = OrderRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PetProductUiState(isLoading = true))
    val uiState: StateFlow<PetProductUiState> = _uiState.asStateFlow()

    init {
        loadProducts()
    }

    // THE SWITCHBOARD
    fun onEvent(event: PetProductUiEvent) {
        when (event) {
            is PetProductUiEvent.OnRefresh -> loadProducts()
            is PetProductUiEvent.OnSaveProduct -> saveProduct(event.product, event.imageBytes)
            is PetProductUiEvent.OnProductSavedHandled -> _uiState.update { it.copy(isProductSaved = false) }
            is PetProductUiEvent.OnDeleteProduct -> deleteProduct(event.productId)
            is PetProductUiEvent.OnRestockProduct -> restockProduct(event.productId, event.amount)
            is PetProductUiEvent.OnDismissMessage -> _uiState.update { it.copy(errorMessage = null, successMessage = null) }
            is PetProductUiEvent.OnViewOrderClicked -> {
                // Navigation is handled by PetProductBusinessRoute
            }
        }
    }

    // READ: this business's products (from Supabase) + its latest order
    private fun loadProducts() {
        viewModelScope.launch {
            if (UserSession.businessId == null) {
                _uiState.update {
                    it.copy(isLoading = false, products = emptyList(), errorMessage = "Please log in as a business to manage products.")
                }
                return@launch
            }
            _uiState.update { it.copy(isLoading = true) }

            val products = productRepository.fetchMyProducts().map { it.toBusinessProduct() }

            // How many orders still need to be shipped (Pending / Processing)
            val ordersToShip = orderRepository.fetchBusinessOrders()
                .count { it.orderStatus == null || it.orderStatus == "Pending" || it.orderStatus == "Processing" }

            _uiState.update {
                it.copy(isLoading = false, products = products, ordersToShip = ordersToShip)
            }
        }
    }

    // CREATE / UPDATE: upload the photo (if a new one was picked), then save the product
    private fun saveProduct(product: BusinessProduct, imageBytes: ByteArray?) {
        val businessId = UserSession.businessId
        if (businessId == null) {
            _uiState.update { it.copy(errorMessage = "Please log in as a business to manage products.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }

            // 1. Photo: upload the new one, or keep the photo it already has
            var photoUrl = product.imageUrl
            if (imageBytes != null) {
                val upload = productRepository.uploadProductImage(imageBytes)
                if (upload.isFailure) {
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = upload.exceptionOrNull()?.message)
                    }
                    return@launch
                }
                photoUrl = upload.getOrNull()
            }

            // 2. Stock: if the business did not change it in the form, keep the latest stock in Supabase
            //    (customers may have bought some while the form was open)
            val isNew = product.id.isBlank()
            var productToSave = product
            if (!isNew) {
                val shownStock = _uiState.value.products.find { it.id == product.id }?.stockQuantity
                if (product.stockQuantity == shownStock) {
                    productRepository.fetchProductById(product.id)?.let { latest ->
                        productToSave = product.copy(stockQuantity = latest.stockQuantity)
                    }
                }
            }

            // 3. Save: new product -> insert, existing product -> update
            val dto = productToSave.toProductDto(businessId, photoUrl)
            val result = if (isNew) productRepository.addProduct(dto) else productRepository.updateProduct(dto)

            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        isProductSaved = true,
                        successMessage = if (isNew) "${product.name} added." else "${product.name} updated."
                    )
                }
                loadProducts()
            } else {
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.exceptionOrNull()?.message)
                }
            }
        }
    }

    // DELETE
    private fun deleteProduct(productId: String) {
        viewModelScope.launch {
            val result = productRepository.deleteProduct(productId)
            if (result.isSuccess) {
                // true  = deleted completely
                // false = it was in past orders, so it is hidden from the shop but kept in those orders
                val fullyDeleted = result.getOrNull() == true
                _uiState.update { state ->
                    state.copy(
                        products = state.products.filter { it.id != productId },
                        successMessage = if (fullyDeleted) "Product deleted."
                                         else "Product removed from your shop. It is still shown in past orders."
                    )
                }
            } else {
                _uiState.update { it.copy(errorMessage = result.exceptionOrNull()?.message) }
            }
        }
    }

    // UPDATE: restock = current stock + amount
    private fun restockProduct(productId: String, amount: Int) {
        if (amount <= 0) return
        val current = _uiState.value.products.find { it.id == productId } ?: return

        viewModelScope.launch {
            // Read the latest stock first: a customer may have bought some since this page was loaded
            val latestStock = productRepository.fetchProductById(productId)?.stockQuantity ?: current.stockQuantity
            val newTotal = latestStock + amount
            if (newTotal > ProductValidator.MAX_STOCK) {
                _uiState.update {
                    it.copy(errorMessage = "Total stock cannot exceed ${ProductValidator.MAX_STOCK} units (you have $latestStock now).")
                }
                return@launch
            }

            val result = productRepository.updateStock(productId, newTotal)
            if (result.isSuccess) {
                _uiState.update { state ->
                    state.copy(
                        products = state.products.map {
                            if (it.id == productId) it.copy(stockQuantity = newTotal) else it
                        },
                        successMessage = "${current.name} restocked to $newTotal units."
                    )
                }
            } else {
                _uiState.update { it.copy(errorMessage = result.exceptionOrNull()?.message) }
            }
        }
    }
}
