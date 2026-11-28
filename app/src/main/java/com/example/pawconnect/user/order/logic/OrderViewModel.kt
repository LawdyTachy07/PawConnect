package com.example.pawconnect.user.order.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.repository.CartLine
import com.example.pawconnect.data.repository.OrderRepository
import com.example.pawconnect.user.order.data.OrderItem
import com.example.pawconnect.user.order.data.OrderStatus
import com.example.pawconnect.user.order.data.UserOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OrderViewModel : ViewModel() {

    private val orderRepository = OrderRepository()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _orders = MutableStateFlow(
        listOf(
            UserOrder(
                orderId = "PC-2381",
                customerName = "Aisha Rahman",
                customerPhone = "+6012-345 6789",
                deliveryAddress = "123, Jalan Tanjung Bungah, 11200 Penang",
                items = listOf(
                    OrderItem("food-1", "Daily Balance Kibble (2kg)", 48.00, 1),
                    OrderItem("toy-1", "Play Ball Duo", 18.00, 2)
                ),
                subtotal = 84.00,
                orderDate = "17 Nov 2026",
                status = OrderStatus.PROCESSING
            ),
            UserOrder(
                orderId = "PC-2340",
                customerName = "Marcus Lim",
                customerPhone = "+6016-889 1022",
                deliveryAddress = "88, Gurney Drive, 10250 George Town, Penang",
                items = listOf(
                    OrderItem("acc-2", "Orthopedic Pet Bed (M)", 95.00, 1)
                ),
                subtotal = 95.00,
                orderDate = "15 Nov 2026",
                status = OrderStatus.COMPLETED
            )
        )
    )
    val orders: StateFlow<List<UserOrder>> = _orders.asStateFlow()

    init {
        loadOrders()
    }

    fun loadOrders() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                if (UserSession.userId != null) {
                    val dtos = orderRepository.fetchCustomerOrders()
                    if (dtos.isNotEmpty()) {
                        val mapped = dtos.map { dto ->
                            val items = orderRepository.fetchOrderItems(dto.orderId ?: "").map { itemDto ->
                                OrderItem(
                                    productId = itemDto.productId,
                                    productName = "Product ${itemDto.productId}",
                                    price = itemDto.unitPrice ?: 0.0,
                                    quantity = itemDto.quantity
                                )
                            }
                            UserOrder(
                                orderId = dto.orderId ?: "PC-0000",
                                customerName = "Logged In User",
                                customerPhone = "+6012-0000000",
                                deliveryAddress = "Registered Address",
                                items = items,
                                subtotal = dto.totalAmount ?: items.sumOf { it.price * it.quantity },
                                orderDate = dto.createdAt?.take(10) ?: "Today",
                                status = parseStatus(dto.orderStatus)
                            )
                        }
                        _orders.value = mapped
                    }
                } else if (UserSession.businessId != null) {
                    val dtos = orderRepository.fetchBusinessOrders()
                    if (dtos.isNotEmpty()) {
                        val mapped = dtos.map { dto ->
                            val items = orderRepository.fetchOrderItems(dto.orderId ?: "").map { itemDto ->
                                OrderItem(
                                    productId = itemDto.productId,
                                    productName = "Product ${itemDto.productId}",
                                    price = itemDto.unitPrice ?: 0.0,
                                    quantity = itemDto.quantity
                                )
                            }
                            UserOrder(
                                orderId = dto.orderId ?: "PC-0000",
                                customerName = "Customer",
                                customerPhone = "+6012-0000000",
                                deliveryAddress = "Customer Address",
                                items = items,
                                subtotal = dto.totalAmount ?: items.sumOf { it.price * it.quantity },
                                orderDate = dto.createdAt?.take(10) ?: "Today",
                                status = parseStatus(dto.orderStatus)
                            )
                        }
                        _orders.value = mapped
                    }
                }
            } catch (e: Exception) {
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun placeOrder(
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        items: List<OrderItem>,
        onOrderCreated: (String) -> Unit
    ) {
        if (items.isEmpty()) return

        val subtotal = items.sumOf { it.price * it.quantity }
        val generatedId = "PC-${(1000..9999).random()}"

        val newOrder = UserOrder(
            orderId = generatedId,
            customerName = customerName,
            customerPhone = customerPhone,
            deliveryAddress = deliveryAddress,
            items = items,
            subtotal = subtotal,
            orderDate = "17 Nov 2026",
            status = OrderStatus.PROCESSING
        )

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null

            if (UserSession.userId != null) {
                val cartLines = items.map { CartLine(it.productId, it.quantity) }
                val result = orderRepository.placeOrder(cartLines)
                result.onSuccess { orderDto ->
                    val finalOrderId = orderDto.orderId ?: generatedId
                    val createdOrder = newOrder.copy(
                        orderId = finalOrderId,
                        subtotal = orderDto.totalAmount ?: subtotal
                    )
                    _orders.update { listOf(createdOrder) + it }
                    onOrderCreated(finalOrderId)
                }.onFailure { err ->
                    _errorMessage.value = err.message
                    _orders.update { listOf(newOrder) + it }
                    onOrderCreated(generatedId)
                }
            } else {
                _orders.update { listOf(newOrder) + it }
                onOrderCreated(generatedId)
            }
            _isLoading.value = false
        }
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            if (UserSession.userId != null || UserSession.businessId != null) {
                orderRepository.cancelOrder(orderId)
            }
            _orders.update { list ->
                list.map { order ->
                    if (order.orderId == orderId && order.status == OrderStatus.PROCESSING) {
                        order.copy(status = OrderStatus.CANCELLED)
                    } else {
                        order
                    }
                }
            }
            _isLoading.value = false
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            if (UserSession.businessId != null || UserSession.userId != null) {
                orderRepository.updateOrderStatus(orderId, newStatus.label)
            }
            _orders.update { list ->
                list.map { order ->
                    if (order.orderId == orderId) order.copy(status = newStatus) else order
                }
            }
            _isLoading.value = false
        }
    }

    private fun parseStatus(status: String?): OrderStatus {
        return when (status?.lowercase()) {
            "shipped" -> OrderStatus.SHIPPED
            "completed" -> OrderStatus.COMPLETED
            "cancelled" -> OrderStatus.CANCELLED
            else -> OrderStatus.PROCESSING
        }
    }
}