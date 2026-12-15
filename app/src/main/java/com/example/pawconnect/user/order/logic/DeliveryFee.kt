package com.example.pawconnect.user.order.logic

object DeliveryFee {
    const val FEE = 5.00
    const val FREE_FROM = 100.00

    fun forSubtotal(itemsSubtotal: Double): Double = when {
        itemsSubtotal <= 0.0 -> 0.0
        itemsSubtotal >= FREE_FROM -> 0.0
        else -> FEE
    }

    fun amountToFreeDelivery(itemsSubtotal: Double): Double =
        if (itemsSubtotal <= 0.0 || itemsSubtotal >= FREE_FROM) 0.0 else FREE_FROM - itemsSubtotal
}
