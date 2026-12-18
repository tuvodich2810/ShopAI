package com.example.shopai.data.remote.api

import com.example.shopai.data.remote.dto.CategoryDto
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.data.remote.dto.ProductListResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface ProductApiService {

    @GET("products")
    suspend fun getProducts(
        @Query("limit") limit: Int,
        @Query("skip") skip: Int
    ): ProductListResponse

    @GET("products/search")
    suspend fun searchProducts(
        @Query("q") q: String,
        @Query("limit") limit: Int,
        @Query("skip") skip: Int
    ): ProductListResponse

    @GET("products/categories")
    suspend fun getCategories(): List<CategoryDto>

    @GET("products/category/{slug}")
    suspend fun getProductsByCategory(
        @Path("slug") slug: String,
        @Query("limit") limit: Int,
        @Query("skip") skip: Int
    ): ProductListResponse

    @GET("products/{id}")
    suspend fun getProductById(
        @Path("id") id: Int
    ): ProductDto
}
