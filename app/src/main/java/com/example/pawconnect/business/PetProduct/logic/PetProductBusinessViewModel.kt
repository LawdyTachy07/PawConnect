
package com.example.pawconnect.business.PetProduct.logic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.R
import com.example.pawconnect.business.PetProduct.data.BusinessProduct
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.ProductDto
import com.example.pawconnect.data.repository.ProductRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PetProductBusinessViewModel : ViewModel() {

    private val productRepository = ProductRepository()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // Sample inventory data (used directly or as fallback)
    private val _products = MutableStateFlow(
        listOf(
            BusinessProduct(
                id = "1",
                name = "Daily Balance",
                category = "Food",
                subtitle = "Dog food · 2 kg",
                price = 48.00,
                stockQuantity = 3,
                minStockLevel = 5,
                imageRes = R.drawable.dog_food
            ),
            BusinessProduct(
                id = "2",
                name = "Play Ball Duo",
                category = "Toys",
                subtitle = "Rubber toys · Set of 2",
                price = 18.00,
                stockQuantity = 18,
                minStockLevel = 5
            ),
            BusinessProduct(
                id = "3",
                name = "Feline Feast",
                category = "Food",
                subtitle = "Cat food · 1.5 kg",
                price = 42.00,
                stockQuantity = 12,
                minStockLevel = 5
            ),
            BusinessProduct(
                id = "4",
                name = "Twist & Tug",
                category = "Toys",
                subtitle = "Cotton rope · 30 cm",
                price = 15.00,
                stockQuantity = 4,
                minStockLevel = 5
            )
        )
    )

    val products: StateFlow<List<BusinessProduct>> = _products.asStateFlow()

    init {
        loadProducts()
    }

    fun loadProducts() {
        viewModelScope.launch {
            val businessId = UserSession.businessId ?: return@launch
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val remoteDtos = productRepository.fetchMyProducts(businessId)
                if (remoteDtos.isNotEmpty()) {
                    _products.value = remoteDtos.map { it.toBusinessProduct() }
                }
            } catch (e: Exception) {
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    // Inventory calculations
    val totalProducts: Int
        get() = _products.value.size

    val totalUnits: Int
        get() = _products.value.sumOf { it.stockQuantity }

    val lowStockProducts: List<BusinessProduct>
        get() = _products.value.filter { it.isLowStock }

    val lowStockCount: Int
        get() = lowStockProducts.size

    // Selected product for editing
    var selectedProductForEdit: BusinessProduct? by mutableStateOf(null)
        private set

    // CREATE: Add product
    fun addProduct(product: BusinessProduct) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val bId = UserSession.businessId ?: "B0001"
            productRepository.addProduct(product.toDto(bId))
            if (!_products.value.any { it.id == product.id || it.name.equals(product.name, ignoreCase = true) }) {
                _products.value = _products.value + product
            }
            _isLoading.value = false
        }
    }

    // READ: Find product
    fun getProductById(productId: String): BusinessProduct? {
        return _products.value.find { it.id == productId }
    }

    // UPDATE: Edit product
    fun updateProduct(updatedProduct: BusinessProduct) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val bId = UserSession.businessId ?: "B0001"
            productRepository.updateProduct(updatedProduct.toDto(bId))
            _products.value = _products.value.map { if (it.id == updatedProduct.id) updatedProduct else it }
            selectedProductForEdit = null
            _isLoading.value = false
        }
    }

    // DELETE: Remove product
    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            productRepository.deleteProduct(productId)
            _products.value = _products.value.filter { it.id != productId }
            _isLoading.value = false
        }
    }

    // UPDATE: Restock product
    fun restockProduct(productId: String, additionalStock: Int) {
        if (additionalStock <= 0) return
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val current = getProductById(productId)
            if (current != null) {
                val newTotal = current.stockQuantity + additionalStock
                productRepository.updateStock(productId, newTotal)
                _products.value = _products.value.map {
                    if (it.id == productId) it.copy(stockQuantity = newTotal) else it
                }
            }
            _isLoading.value = false
        }
    }

    // Prepare product for editing
    fun selectProductForEdit(productId: String) {
        selectedProductForEdit = getProductById(productId)
    }

    // Clear selected product
    fun clearSelectedProduct() {
        selectedProductForEdit = null
    }

    private fun ProductDto.toBusinessProduct(): BusinessProduct = BusinessProduct(
        id = productId ?: "",
        name = productName,
        category = category,
        subtitle = description ?: "",
        price = price,
        stockQuantity = stockQuantity,
        minStockLevel = minimumStockLevel,
        status = if (stockQuantity <= 0) "SOLD OUT" else "ACTIVE",
        imageUrl = imageUrl
    )

    private fun BusinessProduct.toDto(businessId: String): ProductDto = ProductDto(
        productId = id.ifBlank { null },
        businessId = businessId,
        productName = name,
        category = category,
        description = subtitle,
        price = price,
        stockQuantity = stockQuantity,
        minimumStockLevel = minStockLevel,
        imageUrl = imageUrl ?: imageUri
    )
}

