package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.OrderDto
import com.example.pawconnect.data.remote.dto.OrderItemDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class CartLine(val productId: String, val quantity: Int)

class OrderRepository {
    private val client = SupabaseClient.client

    suspend fun placeOrder(
        cart: List<CartLine>,
        recipientName: String,
        recipientPhone: String,
        deliveryAddress: String
    ): Result<OrderDto> = withContext(Dispatchers.IO) {
        try {
            val uid = UserSession.requireUserId()
            if (cart.isEmpty()) throw IllegalStateException("Your cart is empty.")

            val saved = try {
                client.postgrest
                    .rpc("place_order", buildJsonObject {
                        put("p_recipient_name", recipientName)
                        put("p_recipient_phone", recipientPhone)
                        put("p_delivery_address", deliveryAddress)
                        put("p_items", buildJsonArray {
                            cart.forEach { line ->
                                add(buildJsonObject {
                                    put("product_id", line.productId)
                                    put("quantity", line.quantity)
                                })
                            }
                        })
                    })
                    .decodeAs<OrderDto>()
            } catch (e: Exception) {
                if (!isMissingFunction(e)) throw e
                placeOrderStepByStep(uid, cart, recipientName, recipientPhone, deliveryAddress)
            }
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("OrderRepository", "placeOrder error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to place order.")))
        }
    }

    private suspend fun placeOrderStepByStep(
        uid: String,
        cart: List<CartLine>,
        recipientName: String,
        recipientPhone: String,
        deliveryAddress: String
    ): OrderDto {
        val newOrder = OrderDto(
            userId = uid,
            recipientName = recipientName,
            recipientPhone = recipientPhone,
            deliveryAddress = deliveryAddress
        )
        val order = client.from("orders")
            .insert(newOrder) { select() }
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

        return client.from("orders")
            .select { filter { eq("order_id", orderId) } }
            .decodeSingle<OrderDto>()
    }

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

    suspend fun fetchOrderItems(orderIds: List<String>): List<OrderItemDto> = withContext(Dispatchers.IO) {
        if (orderIds.isEmpty()) return@withContext emptyList()
        try {
            client.from("order_items")
                .select { filter { isIn("order_id", orderIds) } }
                .decodeList<OrderItemDto>()
        } catch (e: Exception) {
            Log.e("OrderRepository", "fetchOrderItems error: ${e.message}", e)
            emptyList()
        }
    }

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
