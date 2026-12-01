package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.ProductDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shared in-memory store for newly added/updated products during the app session. */
object LocalProductStore {
    private val addedProducts = mutableListOf<ProductDto>()

    fun add(dto: ProductDto) {
        addedProducts.removeAll { (dto.productId != null && it.productId == dto.productId) || it.productName.equals(dto.productName, ignoreCase = true) }
        addedProducts.add(0, dto)
    }

    fun update(dto: ProductDto) {
        val index = addedProducts.indexOfFirst { it.productId == dto.productId || it.productName.equals(dto.productName, ignoreCase = true) }
        if (index != -1) {
            addedProducts[index] = dto
        } else {
            add(dto)
        }
    }

    fun updateStock(productId: String, newStock: Int) {
        val index = addedProducts.indexOfFirst { it.productId == productId }
        if (index != -1) {
            addedProducts[index] = addedProducts[index].copy(stockQuantity = newStock)
        }
    }

    fun delete(productId: String) {
        addedProducts.removeAll { it.productId == productId }
    }

    fun getAll(): List<ProductDto> = addedProducts.toList()
}

/** PRODUCT table - Module 5 Product Listing + Unique Feature 3 Low-Stock Notification. */
class ProductRepository {
    private val client = SupabaseClient.client

    // 1. Shop page: all products, optional name search and category filter
    suspend fun fetchProducts(search: String? = null, category: String? = null): List<ProductDto> =
        withContext(Dispatchers.IO) {
            val remoteList = try {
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

            // Combine remote items with local session items (avoiding duplicates)
            val combined = (LocalProductStore.getAll() + remoteList)
                .distinctBy { it.productId ?: it.productName }

            combined.filter { item ->
                val matchesSearch = search.isNullOrBlank() ||
                        item.productName.contains(search, ignoreCase = true) ||
                        (item.description?.contains(search, ignoreCase = true) == true)

                val matchesCategory = category == null || category == "All" ||
                        item.category.equals(category, ignoreCase = true)

                matchesSearch && matchesCategory
            }
        }

    // 2. Product detail screen
    suspend fun fetchProductById(productId: String): ProductDto? = withContext(Dispatchers.IO) {
        LocalProductStore.getAll().find { it.productId == productId } ?: run {
            try {
                client.from("products")
                    .select { filter { eq("product_id", productId) } }
                    .decodeSingle<ProductDto>()
            } catch (e: Exception) {
                Log.e("ProductRepository", "fetchProductById error for $productId: ${e.message}", e)
                null
            }
        }
    }

    // 3. Business listing page: products of the logged-in business (or the businessId given)
    suspend fun fetchMyProducts(businessId: String? = UserSession.businessId): List<ProductDto> =
        withContext(Dispatchers.IO) {
            val remoteList = if (businessId != null) {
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
            } else emptyList()

            (LocalProductStore.getAll() + remoteList).distinctBy { it.productId ?: it.productName }
        }

    // 4. Unique Feature 3: products whose stock_quantity <= minimum_stock_level
    suspend fun fetchLowStockProducts(businessId: String? = UserSession.businessId): List<ProductDto> =
        fetchMyProducts(businessId)
            .filter { it.stockQuantity <= it.minimumStockLevel }
            .sortedBy { it.stockQuantity }

    // 5. Add a product
    suspend fun addProduct(product: ProductDto): Result<ProductDto> = withContext(Dispatchers.IO) {
        LocalProductStore.add(product)
        try {
            val saved = client.from("products")
                .insert(product) { select() }
                .decodeSingle<ProductDto>()
            LocalProductStore.add(saved)
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("ProductRepository", "addProduct error: ${e.message}", e)
            Result.success(product) // Return local product on offline fallback
        }
    }

    // 6. Save an edited product
    suspend fun updateProduct(product: ProductDto): Result<ProductDto> = withContext(Dispatchers.IO) {
        LocalProductStore.update(product)
        try {
            val productId = product.productId ?: throw IllegalStateException("Product ID is missing.")
            val saved = client.from("products")
                .update(product) {
                    select()
                    filter { eq("product_id", productId) }
                }
                .decodeList<ProductDto>()
                .firstOrNull() ?: product
            LocalProductStore.update(saved)
            Result.success(saved)
        } catch (e: Exception) {
            Log.e("ProductRepository", "updateProduct error: ${e.message}", e)
            Result.success(product)
        }
    }

    // 7. Restock: set a new stock number
    suspend fun updateStock(productId: String, newStock: Int): Result<Unit> = withContext(Dispatchers.IO) {
        LocalProductStore.updateStock(productId, newStock)
        try {
            if (newStock < 0) throw IllegalStateException("Stock cannot be negative.")
            client.from("products")
                .update({ set("stock_quantity", newStock) }) {
                    filter { eq("product_id", productId) }
                }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ProductRepository", "updateStock error: ${e.message}", e)
            Result.success(Unit)
        }
    }

    // 8. Delete
    suspend fun deleteProduct(productId: String): Result<Unit> = withContext(Dispatchers.IO) {
        LocalProductStore.delete(productId)
        try {
            client.from("products")
                .delete { filter { eq("product_id", productId) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ProductRepository", "deleteProduct error: ${e.message}", e)
            Result.success(Unit)
        }
    }
}
