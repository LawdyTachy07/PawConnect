package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.ProductDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PRODUCT table - Module 5 Product Listing + Unique Feature 3 Low-Stock Notification. */
class ProductRepository {
    private val client = SupabaseClient.client

    // 1. Shop page: all products, optional name search and category filter
    suspend fun fetchProducts(search: String? = null, category: String? = null): List<ProductDto> =
        withContext(Dispatchers.IO) {
            try {
                client.from("products")
                    .select {
                        filter {
                            if (!search.isNullOrBlank()) ilike("product_name", "%${search.trim()}%")
                            if (category != null) eq("category", category)
                        }
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<ProductDto>()
            } catch (e: Exception) {
                Log.e("ProductRepository", "fetchProducts error: ${e.message}", e)
                emptyList()
            }
        }

    // 2. Product detail screen
    suspend fun fetchProductById(productId: String): ProductDto? = withContext(Dispatchers.IO) {
        try {
            client.from("products")
                .select { filter { eq("product_id", productId) } }
                .decodeSingle<ProductDto>()
        } catch (e: Exception) {
            Log.e("ProductRepository", "fetchProductById error for $productId: ${e.message}", e)
            null
        }
    }

    // 3. Business listing page: products of the logged-in business (or the businessId given)
    suspend fun fetchMyProducts(businessId: String? = UserSession.businessId): List<ProductDto> =
        withContext(Dispatchers.IO) {
            if (businessId == null) return@withContext emptyList()
            try {
                client.from("products")
                    .select {
                        filter { eq("business_id", businessId) }
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<ProductDto>()
            } catch (e: Exception) {
                Log.e("ProductRepository", "fetchMyProducts error: ${e.message}", e)
                emptyList()
            }
        }

    // 4. Unique Feature 3: products whose stock_quantity <= minimum_stock_level
    //    (Supabase cannot compare two columns in a filter, so it is checked here)
    suspend fun fetchLowStockProducts(businessId: String? = UserSession.businessId): List<ProductDto> =
        fetchMyProducts(businessId)
            .filter { it.stockQuantity <= it.minimumStockLevel }
            .sortedBy { it.stockQuantity }

    // 5. Add a product (leave productId null - the database creates PR####)
    suspend fun addProduct(product: ProductDto): Result<ProductDto> = withContext(Dispatchers.IO) {
        try {
            val saved = client.from("products")
                .insert(product) { select() }
                .decodeSingle<ProductDto>()
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("ProductRepository", "addProduct error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to add product.")))
        }
    }

    // 6. Save an edited product (product.productId must be set)
    suspend fun updateProduct(product: ProductDto): Result<ProductDto> = withContext(Dispatchers.IO) {
        try {
            val productId = product.productId ?: throw IllegalStateException("Product ID is missing.")
            val saved = client.from("products")
                .update(product) {
                    select()
                    filter { eq("product_id", productId) }
                }
                .decodeList<ProductDto>()
                .firstOrNull() ?: throw IllegalStateException("Product not found or you are not allowed to edit it.")
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("ProductRepository", "updateProduct error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update product.")))
        }
    }

    // 7. Restock: set a new stock number
    suspend fun updateStock(productId: String, newStock: Int): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (newStock < 0) throw IllegalStateException("Stock cannot be negative.")
            client.from("products")
                .update({ set("stock_quantity", newStock) }) {
                    filter { eq("product_id", productId) }
                }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ProductRepository", "updateStock error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to update stock.")))
        }
    }

    // 8. Delete (fails if the product is already in an order - order history is kept)
    suspend fun deleteProduct(productId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            client.from("products")
                .delete { filter { eq("product_id", productId) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ProductRepository", "deleteProduct error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to delete product.")))
        }
    }
}
