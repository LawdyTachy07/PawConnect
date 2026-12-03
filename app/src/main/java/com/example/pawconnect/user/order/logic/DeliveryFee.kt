package com.example.pawconnect.user.order.logic

/**
 * FR 6.2 - Delivery fee rule (Module 6 Shopping Order).
 * RM 5.00 per order, free when the items cost RM 100.00 or more.
 * The database uses the same rule (refresh_order_total in member3_delivery_fee.sql),
 * so the total saved in Supabase always matches what the customer sees.
 */
object DeliveryFee {
    const val FEE = 5.00
    const val FREE_FROM = 100.00

    /** Delivery fee for an order whose items add up to [itemsSubtotal]. */
    fun forSubtotal(itemsSubtotal: Double): Double = when {
        itemsSubtotal <= 0.0 -> 0.0
        itemsSubtotal >= FREE_FROM -> 0.0
        else -> FEE
    }

    /** How much more the customer needs to add for free delivery (0 when already free). */
    fun amountToFreeDelivery(itemsSubtotal: Double): Double =
        if (itemsSubtotal <= 0.0 || itemsSubtotal >= FREE_FROM) 0.0 else FREE_FROM - itemsSubtotal
}
