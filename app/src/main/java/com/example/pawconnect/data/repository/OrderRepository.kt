package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.OrderDto
import com.example.pawconnect.data.remote.dto.OrderItemDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One line in the cart: which product and how many. */
data class CartLine(val productId: String, val quantity: Int)

/** ORDER + ORDER_ITEM tables - Module 6 Shopping Order. */
class OrderRepository {
    private val client = SupabaseClient.client

    // 1. Checkout: create the ORDER, then one ORDER_ITEM per cart line.
    //    The database copies unit_price from the product, checks the stock and
    //    calculates subtotal + total_amount. If a line fails, the order is marked 'Cancelled'.
    suspend fun placeOrder(cart: List<CartLine>): Result<OrderDto> = withContext(Dispatchers.IO) {
        try {
            val uid = UserSession.requireUserId()
            if (cart.isEmpty()) throw IllegalStateException("Your cart is empty.")

            val order = client.from("orders")
                .insert(OrderDto(userId = uid)) { select() }
                .decodeSingle<OrderDto>()
            val orderId = order.orderId ?: throw IllegalStateException("Order could not be created.")

            try {
                cart.forEach { line ->
                    client.from("order_items")
                        .insert(OrderItemDto(orderId = orderId, productId = line.productId, quantity = line.quantity))
                }
            } catch (e: Exception) {
                runCatching {
                    client.from("orders")
                        .update({ set("order_status", "Cancelled") }) { filter { eq("order_id", orderId) } }
                }
                throw e
            }

            // read it again to get total_amount calculated by the database
            val saved = client.from("orders")
                .select { filter { eq("order_id", orderId) } }
                .decodeSingle<OrderDto>()
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("OrderRepository", "placeOrder error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to place order.")))
        }
    }

    suspend fun fetchOrderById(orderId: String): OrderDto? = withContext(Dispatchers.IO) {
        try {
            client.from("orders")
                .select { filter { eq("order_id", orderId) } }
                .decodeSingle<OrderDto>()
        } catch (e: Exception) {
            Log.e("OrderRepository", "fetchOrderById error for ID $orderId: ${e.message}", e)
            null
        }
    }

    suspend fun fetchOrderItems(orderId: String): List<OrderItemDto> = withContext(Dispatchers.IO) {
        try {
            client.from("order_items")
                .select { filter { eq("order_id", orderId) } }
                .decodeList<OrderItemDto>()
        } catch (e: Exception) {
            Log.e("OrderRepository", "fetchOrderItems error: ${e.message}", e)
            emptyList()
        }
    }

    // Orders of the logged-in user
    suspend fun fetchCustomerOrders(): List<OrderDto> = withContext(Dispatchers.IO) {
        val currentUserId = UserSession.userId ?: return@withContext emptyList()
        try {
            client.from("orders")
                .select {
                    filter { eq("user_id", currentUserId) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<OrderDto>()
        } catch (e: Exception) {
            Log.e("OrderRepository", "fetchCustomerOrders error: ${e.message}", e)
            emptyList()
        }
    }

    // Orders that contain the logged-in business's products
    // (the database only returns order items of this business's own products)
    suspend fun fetchBusinessOrders(): List<OrderDto> = withContext(Dispatchers.IO) {
        if (UserSession.businessId == null) return@withContext emptyList()
        try {
            val orderIds = client.from("order_items")
                .select()
                .decodeList<OrderItemDto>()
                .map { it.orderId }
                .distinct()
            if (orderIds.isEmpty()) return@withContext emptyList()

            client.from("orders")
                .select {
                    filter { isIn("order_id", orderIds) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<OrderDto>()
        } catch (e: Exception) {
            Log.e("OrderRepository", "fetchBusinessOrders error: ${e.message}", e)
            emptyList()
        }
    }

    // 'Pending', 'Processing', 'Shipped', 'Completed' or 'Cancelled'
    suspend fun updateOrderStatus(orderId: String, status: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            client.from("orders")
                .update({ set("order_status", status) }) { filter { eq("order_id", orderId) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("OrderRepository", "updateOrderStatus error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update order.")))
        }
    }

    // 'Unpaid', 'Paid' or 'Refunded'
    suspend fun updatePaymentStatus(orderId: String, status: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            client.from("orders")
                .update({ set("payment_status", status) }) { filter { eq("order_id", orderId) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("OrderRepository", "updatePaymentStatus error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update payment.")))
        }
    }

    suspend fun cancelOrder(orderId: String): Result<Unit> = updateOrderStatus(orderId, "Cancelled")
}
