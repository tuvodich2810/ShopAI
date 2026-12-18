package com.example.shopai.data.repository

import android.util.Log
import com.example.shopai.data.remote.api.ProductApiService
import com.example.shopai.data.remote.dto.CategoryDto
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.data.remote.dto.ProductListResponse
import com.example.shopai.utils.Constants
import com.example.shopai.utils.Resource
import com.example.shopai.utils.safeApiCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ProductRepository(
    private val api: ProductApiService
) {

    suspend fun getProducts(page: Int): Resource<ProductListResponse> = withContext(Dispatchers.IO) {
        val skip = page * Constants.PAGE_SIZE
        Log.d(Constants.LOG_TAG, "ProductRepository.getProducts start page=$page skip=$skip")
        safeApiCall { api.getProducts(limit = Constants.PAGE_SIZE, skip = skip) }.also {
            Log.d(Constants.LOG_TAG, "ProductRepository.getProducts end result=${it::class.simpleName}")
        }
    }

    suspend fun search(query: String, page: Int): Resource<ProductListResponse> =
        withContext(Dispatchers.IO) {
            val skip = page * Constants.PAGE_SIZE
            Log.d(Constants.LOG_TAG, "ProductRepository.search start q=$query page=$page")
            safeApiCall {
                api.searchProducts(q = query, limit = Constants.PAGE_SIZE, skip = skip)
            }.also {
                Log.d(Constants.LOG_TAG, "ProductRepository.search end result=${it::class.simpleName}")
            }
        }

    suspend fun getByCategory(slug: String, page: Int): Resource<ProductListResponse> =
        withContext(Dispatchers.IO) {
            val skip = page * Constants.PAGE_SIZE
            Log.d(Constants.LOG_TAG, "ProductRepository.getByCategory start slug=$slug page=$page")
            safeApiCall {
                api.getProductsByCategory(slug = slug, limit = Constants.PAGE_SIZE, skip = skip)
            }.also {
                Log.d(
                    Constants.LOG_TAG,
                    "ProductRepository.getByCategory end result=${it::class.simpleName}"
                )
            }
        }

    suspend fun getCategories(): Resource<List<CategoryDto>> = withContext(Dispatchers.IO) {
        Log.d(Constants.LOG_TAG, "ProductRepository.getCategories start")
        safeApiCall { api.getCategories() }.also {
            Log.d(
                Constants.LOG_TAG,
                "ProductRepository.getCategories end result=${it::class.simpleName}"
            )
        }
    }

    suspend fun getProduct(id: Int): Resource<ProductDto> = withContext(Dispatchers.IO) {
        Log.d(Constants.LOG_TAG, "ProductRepository.getProduct start id=$id")
        safeApiCall { api.getProductById(id) }.also {
            Log.d(Constants.LOG_TAG, "ProductRepository.getProduct end result=${it::class.simpleName}")
        }
    }
}
