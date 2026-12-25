package com.example.shopai.data.remote

import com.example.shopai.BuildConfig
import com.example.shopai.data.remote.api.GeminiApiService
import com.example.shopai.data.remote.api.ProductApiService
import com.example.shopai.utils.Constants
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val okHttp: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("x-goog-api-key")
        }
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(okHttp)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val productApi: ProductApiService by lazy {
        retrofit(Constants.PRODUCT_BASE_URL).create(ProductApiService::class.java)
    }

    val geminiApi: GeminiApiService by lazy {
        retrofit(Constants.GEMINI_BASE_URL).create(GeminiApiService::class.java)
    }
}
