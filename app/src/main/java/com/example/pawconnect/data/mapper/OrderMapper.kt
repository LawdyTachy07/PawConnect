package com.example.pawconnect.data.mapper

import com.example.pawconnect.data.remote.dto.OrderDto
import com.example.pawconnect.data.remote.dto.OrderItemDto
import com.example.pawconnect.data.remote.dto.UserDto
import com.example.pawconnect.user.order.data.OrderItem
import com.example.pawconnect.user.order.data.OrderStatus
import com.example.pawconnect.user.order.data.UserOrder
import java.text.SimpleDateFormat
import java.util.Locale

fun OrderDto.toUserOrder(
    items: List<OrderItemDto>,
    productNames: Map<String, String>,
    customer: UserDto? = null
): UserOrder {
    val orderItems = items.map { item ->
        OrderItem(
            productId = item.productId,
            productName = productNames[item.productId] ?: "Product ${item.productId}",
            price = item.unitPrice ?: 0.0,
            quantity = item.quantity
        )
    }

    return UserOrder(
        orderId = orderId.orEmpty(),
        customerName = recipientName ?: customer?.fullName ?: "Customer",
        customerPhone = recipientPhone ?: "-",
        deliveryAddress = deliveryAddress ?: customer?.address ?: "-",
        items = orderItems,

        subtotal = orderItems.sumOf { it.price * it.quantity },
        deliveryFee = deliveryFee ?: 0.0,
        orderDate = formatOrderDate(createdAt),
        status = toOrderStatus(orderStatus)
    )
}

fun toOrderStatus(status: String?): OrderStatus = when (status?.lowercase()) {
    "shipped" -> OrderStatus.SHIPPED
    "completed" -> OrderStatus.COMPLETED
    "cancelled" -> OrderStatus.CANCELLED
    else -> OrderStatus.PROCESSING
}

fun formatOrderDate(createdAt: String?): String {
    val datePart = createdAt?.take(10) ?: return "Today"
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(datePart)
        if (parsed != null) SimpleDateFormat("dd MMM yyyy", Locale.US).format(parsed) else datePart
    } catch (_: Exception) {
        datePart
    }
}
