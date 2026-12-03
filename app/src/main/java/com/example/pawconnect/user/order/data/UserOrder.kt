package com.example.pawconnect.user.order.data

/** Order status shown in the app (database: Pending/Processing -> PROCESSING). */
enum class OrderStatus(val label: String) {
    PROCESSING("Processing"),
    SHIPPED("Shipped"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

/** One product line inside an order (from ORDER_ITEM). */
data class OrderItem(
    val productId: String,
    val productName: String,
    val price: Double,
    val quantity: Int
) {
    val lineTotal: Double
        get() = price * quantity
}

/** One order card (made from ORDER + ORDER_ITEM rows by OrderMapper). */
data class UserOrder(
    val orderId: String,
    val customerName: String,
    val customerPhone: String,
    val deliveryAddress: String,
    val items: List<OrderItem>,
    val subtotal: Double,
    val deliveryFee: Double = 0.0,      // FR 6.2: RM 5.00, or 0.00 when the items cost RM 100+
    val commissionRate: Double = 0.05, // 5% platform commission
    val orderDate: String = "",
    val status: OrderStatus = OrderStatus.PROCESSING
) {
    val commissionAmount: Double get() = subtotal * commissionRate
    val partnerPayout: Double get() = subtotal - commissionAmount

    /** What the customer paid: items + delivery fee */
    val totalPaid: Double get() = subtotal + deliveryFee

    /** The customer can cancel until the business ships the order. */
    val canCancel: Boolean get() = status == OrderStatus.PROCESSING
}
