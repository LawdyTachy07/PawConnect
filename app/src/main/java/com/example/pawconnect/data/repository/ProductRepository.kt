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

class ProductRepository {
    private val client = SupabaseClient.client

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

    suspend fun fetchMyProducts(): List<ProductDto> = withContext(Dispatchers.IO) {
        val businessId = UserSession.businessId ?: return@withContext emptyList()
        try {
            client.from("products")
                .select {
                    filter {
                        eq("business_id", businessId)
                        eq("is_active", true)
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ProductDto>()
        } catch (e: Exception) {
            Log.e("ProductRepository", "fetchMyProducts error: ${e.message}", e)
            emptyList()
        }
    }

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

    suspend fun deleteProduct(productId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            try {
                client.from("products")
                    .delete { filter { eq("product_id", productId) } }
                Result.success(true)
            } catch (e: PostgrestRestException) {
                if (e.code != "23503") throw e
                client.from("products")
                    .update({ set("is_active", false) }) { filter { eq("product_id", productId) } }
                Result.success(false)
            }
        } catch (e: Exception) {
            Log.e("ProductRepository", "deleteProduct error: ${e.message}", e)
            Result.failure(Exception(friendlyError(e, "Failed to delete product.")))
        }
    }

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
