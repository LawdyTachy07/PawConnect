package com.example.pawconnect.data.mapper

import com.example.pawconnect.business.PetProduct.data.BusinessProduct
import com.example.pawconnect.data.remote.dto.ProductDto
import com.example.pawconnect.user.product.data.UserPetProduct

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
