package com.example.pawconnect.data.mapper

import com.example.pawconnect.business.PetProduct.data.BusinessProduct
import com.example.pawconnect.data.remote.dto.ProductDto
import com.example.pawconnect.user.product.data.UserPetProduct

/** Supabase PRODUCT row -> product card on the business inventory page */
fun ProductDto.toBusinessProduct(): BusinessProduct = BusinessProduct(
    id = productId.orEmpty(),
    name = productName,
    category = category,
    subtitle = description.orEmpty(),
    price = price,
    stockQuantity = stockQuantity,
    minStockLevel = minimumStockLevel,
    imageUrl = imageUrl
)

/** Supabase PRODUCT row -> product card in the customer's shop (shopName from the BUSINESS row) */
fun ProductDto.toUserPetProduct(shopName: String = ""): UserPetProduct = UserPetProduct(
    id = productId.orEmpty(),
    name = productName,
    description = description.orEmpty(),
    category = category,
    price = price,
    stockQuantity = stockQuantity,
    minStockLevel = minimumStockLevel,
    imageUrl = imageUrl,
    businessId = businessId,
    businessName = shopName
)

/**
 * Product from the Add / Edit form -> Supabase PRODUCT row.
 * A new product has an empty id, so productId = null and the database creates PR####.
 */
fun BusinessProduct.toProductDto(businessId: String, photoUrl: String?): ProductDto = ProductDto(
    productId = id.ifBlank { null },
    businessId = businessId,
    productName = name.trim(),
    category = category,
    description = subtitle.trim().ifBlank { null },
    price = price,
    stockQuantity = stockQuantity,
    minimumStockLevel = minStockLevel,
    imageUrl = photoUrl
)
