package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.ProductDto
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PRODUCT table - Module 5 Product Listing + Unique Feature 3 Low-Stock Notification. */
class ProductRepository {
    private val client = SupabaseClient.client

    // 1. Shop page (customer): every product from every business (removed products are hidden)
    suspend fun fetchProducts(): List<ProductDto> = withContext(Dispatchers.IO) {
        try {
            client.from("products")
                .select {
                    filter { eq("is_active", true) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ProductDto>()
        } catch (e: Exception) {
            Log.e("ProductRepository", "fetchProducts error: ${e.message}", e)
            emptyList()
        }
    }

    // 2. Product detail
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

    // 3. Several products at once, e.g. to show product names inside an order
    suspend fun fetchProductsByIds(productIds: List<String>): List<ProductDto> = withContext(Dispatchers.IO) {
        if (productIds.isEmpty()) return@withContext emptyList()
        try {
            client.from("products")
                .select { filter { isIn("product_id", productIds.distinct()) } }
                .decodeList<ProductDto>()
        } catch (e: Exception) {
            Log.e("ProductRepository", "fetchProductsByIds error: ${e.message}", e)
            emptyList()
        }
    }

    // 4. Business listing page: products of the logged-in business
    suspend fun fetchMyProducts(): List<ProductDto> = withContext(Dispatchers.IO) {
        val businessId = UserSession.businessId ?: return@withContext emptyList()
        try {
            client.from("products")
                .select {
                    filter {
                        eq("business_id", businessId)
                        eq("is_active", true)          // removed products are hidden
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ProductDto>()
        } catch (e: Exception) {
            Log.e("ProductRepository", "fetchMyProducts error: ${e.message}", e)
            emptyList()
        }
    }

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

    // 8. Delete a product.
    //    Never ordered -> deleted completely (returns true).
    //    Already in an order -> cannot be deleted (it keeps the order history), so it is
    //    hidden instead with is_active = false (returns false).
    suspend fun deleteProduct(productId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            try {
                client.from("products")
                    .delete { filter { eq("product_id", productId) } }
                Result.success(true)
            } catch (e: PostgrestRestException) {
                if (e.code != "23503") throw e          // 23503 = still used by ORDER_ITEM
                client.from("products")
                    .update({ set("is_active", false) }) { filter { eq("product_id", productId) } }
                Result.success(false)
            }
        } catch (e: Exception) {
            Log.e("ProductRepository", "deleteProduct error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to delete product.")))
        }
    }

    // 9. Upload a product photo to the "product_images" bucket and return its public link
    //    (same way Member 2 uploads pet photos to "pet_images")
    suspend fun uploadProductImage(imageBytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        try {
            val fileName = "product_${UserSession.businessId ?: "shop"}_${System.currentTimeMillis()}.jpg"
            val bucket = client.storage.from("product_images")
            bucket.upload(fileName, imageBytes) {
                upsert = true
            }
            Result.success(bucket.publicUrl(fileName))
        } catch (e: Exception) {
            Log.e("ProductRepository", "uploadProductImage error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to upload product photo.")))
        }
    }
}
