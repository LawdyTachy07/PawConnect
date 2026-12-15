package com.example.pawconnect.user.order.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.UserManagement.ui.WalletManager
import com.example.pawconnect.data.mapper.toUserOrder
import com.example.pawconnect.data.repository.OrderRepository
import com.example.pawconnect.data.repository.ProductRepository
import com.example.pawconnect.user.order.data.UserOrdersUiState
import com.example.pawconnect.user.order.ui.UserOrdersUiEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UserOrdersViewModel(
    private val orderRepository: OrderRepository = OrderRepository(),
    private val productRepository: ProductRepository = ProductRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserOrdersUiState(isLoading = true))
    val uiState: StateFlow<UserOrdersUiState> = _uiState.asStateFlow()

    init {
        loadOrders()
    }

    fun onEvent(event: UserOrdersUiEvent) {
        when (event) {
            is UserOrdersUiEvent.OnRefresh -> loadOrders()
            is UserOrdersUiEvent.OnCancelOrder -> cancelOrder(event.orderId)
            is UserOrdersUiEvent.OnDismissMessage -> _uiState.update { it.copy(errorMessage = null, successMessage = null) }
            is UserOrdersUiEvent.OnNavigateBack -> {

            }
        }
    }

    private fun loadOrders() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {

                val orders = orderRepository.fetchCustomerOrders()

                val items = orderRepository.fetchOrderItems(orders.mapNotNull { it.orderId })

                val productNames = productRepository
                    .fetchProductsByIds(items.map { it.productId })
                    .associate { it.productId.orEmpty() to it.productName }

                val orderCards = orders.map { order ->
                    order.toUserOrder(
                        items = items.filter { it.orderId == order.orderId },
                        productNames = productNames
                    )
                }

                _uiState.update { it.copy(isLoading = false, orders = orderCards) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load orders.") }
            }
        }
    }

    private fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            val targetOrder = orderRepository.fetchCustomerOrders().find { it.orderId == orderId }
            val result = orderRepository.cancelOrder(orderId)
            if (result.isSuccess) {

                val refundAmount = targetOrder?.totalAmount ?: 0.0
                val alreadyRefunded = targetOrder?.paymentStatus.equals("Refunded", ignoreCase = true)
                if (refundAmount > 0.0 && !alreadyRefunded) {
                    WalletManager.syncWithSupabase()
                    WalletManager.refund(refundAmount, "Order Refund (#$orderId)")
                    orderRepository.updatePaymentStatus(orderId, "Refunded")
                    _uiState.update {
                        it.copy(successMessage = "Order #$orderId cancelled & RM %.2f refunded to your wallet.".format(refundAmount))
                    }
                } else {
                    _uiState.update { it.copy(successMessage = "Order #$orderId cancelled.") }
                }
                loadOrders()
            } else {

                _uiState.update { it.copy(errorMessage = result.exceptionOrNull()?.message) }
            }
        }
    }
}