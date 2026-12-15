package com.example.pawconnect.business.order.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.business.order.data.BusinessOrdersUiState
import com.example.pawconnect.business.order.ui.BusinessOrdersUiEvent
import com.example.pawconnect.data.mapper.toUserOrder
import com.example.pawconnect.data.repository.OrderRepository
import com.example.pawconnect.data.repository.ProductRepository
import com.example.pawconnect.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BusinessOrdersViewModel(
    private val orderRepository: OrderRepository = OrderRepository(),
    private val productRepository: ProductRepository = ProductRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(BusinessOrdersUiState(isLoading = true))
    val uiState: StateFlow<BusinessOrdersUiState> = _uiState.asStateFlow()

    init {
        loadOrders()
    }

    fun onEvent(event: BusinessOrdersUiEvent) {
        when (event) {
            is BusinessOrdersUiEvent.OnRefresh -> loadOrders()
            is BusinessOrdersUiEvent.OnFilterSelected -> _uiState.update { it.copy(selectedFilter = event.filter) }
            is BusinessOrdersUiEvent.OnMarkShipped -> updateStatus(event.orderId, "Shipped")
            is BusinessOrdersUiEvent.OnMarkCompleted -> updateStatus(event.orderId, "Completed")
            is BusinessOrdersUiEvent.OnDismissMessage -> _uiState.update { it.copy(errorMessage = null, successMessage = null) }
        }
    }

    private fun loadOrders() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {

                val orders = orderRepository.fetchBusinessOrders()

                val items = orderRepository.fetchOrderItems(orders.mapNotNull { it.orderId })

                val productNames = productRepository
                    .fetchProductsByIds(items.map { it.productId })
                    .associate { it.productId.orEmpty() to it.productName }
                val customers = userRepository
                    .fetchUsersByIds(orders.map { it.userId })
                    .associateBy { it.userId }

                val orderCards = orders.map { order ->
                    order.toUserOrder(
                        items = items.filter { it.orderId == order.orderId },
                        productNames = productNames,
                        customer = customers[order.userId]
                    )
                }

                _uiState.update { it.copy(isLoading = false, orders = orderCards) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load orders.") }
            }
        }
    }

    private fun updateStatus(orderId: String, newStatus: String) {
        viewModelScope.launch {
            val result = orderRepository.updateOrderStatus(orderId, newStatus)
            if (result.isSuccess) {
                _uiState.update { it.copy(successMessage = "Order #$orderId marked as ${newStatus.lowercase()}.") }
                loadOrders()
            } else {

                _uiState.update { it.copy(errorMessage = result.exceptionOrNull()?.message) }
                loadOrders()
            }
        }
    }
}
