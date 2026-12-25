package com.example.shopai.data.remote.dto

import com.example.shopai.data.local.entity.CartItemEntity
import com.example.shopai.data.local.entity.FavoriteEntity

data class ProductListResponse(
    val products: List<ProductDto> = emptyList(),
    val total: Int = 0,
    val skip: Int = 0,
    val limit: Int = 0
)

data class ProductDto(
    val id: Int = 0,
    val title: String = "",
    val description: String? = null,
    val category: String? = null,
    val price: Double = 0.0,
    val discountPercentage: Double = 0.0,
    val rating: Double = 0.0,
    val stock: Int = 0,
    val brand: String? = null,
    val thumbnail: String? = null,
    val images: List<String>? = null,
    val reviews: List<ReviewDto>? = null
)

data class ReviewDto(
    val rating: Int = 0,
    val comment: String? = null,
    val reviewerName: String? = null,
    val date: String? = null
)

data class CategoryDto(
    val slug: String = "",
    val name: String = "",
    val url: String? = null
)

fun ProductDto.toCartItemEntity(quantity: Int = 1): CartItemEntity = CartItemEntity(
    productId = id,
    title = title,
    price = price,
    discountPercentage = discountPercentage,
    thumbnail = thumbnail.orEmpty(),
    quantity = quantity
)

fun ProductDto.toFavoriteEntity(addedAt: Long = System.currentTimeMillis()): FavoriteEntity =
    FavoriteEntity(
        productId = id,
        title = title,
        price = price,
        discountPercentage = discountPercentage,
        thumbnail = thumbnail.orEmpty(),
        rating = rating,
        addedAt = addedAt
    )
