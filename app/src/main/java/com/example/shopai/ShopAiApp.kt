package com.example.shopai

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.shopai.data.local.AppDatabase
import com.example.shopai.data.remote.RetrofitClient
import com.example.shopai.data.repository.AiRepository
import com.example.shopai.data.repository.CartRepository
import com.example.shopai.data.repository.OcrRepository
import com.example.shopai.data.repository.ProductRepository
import com.example.shopai.ui.ai.AiViewModel
import com.example.shopai.ui.camera.OcrViewModel
import com.example.shopai.ui.cart.CartViewModel
import com.example.shopai.ui.detail.DetailViewModel
import com.example.shopai.ui.home.HomeViewModel

class ShopAiApp : Application() {

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(this)
    }

    val productRepository: ProductRepository by lazy {
        ProductRepository(RetrofitClient.productApi)
    }

    val cartRepository: CartRepository by lazy {
        CartRepository(database.cartDao(), database.favoriteDao())
    }

    val aiRepository: AiRepository by lazy {
        AiRepository(RetrofitClient.geminiApi, database.chatDao())
    }

    val viewModelFactory: ViewModelProvider.Factory by lazy {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return when {
                    modelClass.isAssignableFrom(HomeViewModel::class.java) -> {
                        HomeViewModel(productRepository) as T
                    }
                    modelClass.isAssignableFrom(DetailViewModel::class.java) -> {
                        DetailViewModel(
                            savedStateHandle = extras.createSavedStateHandle(),
                            productRepository = productRepository,
                            cartRepository = cartRepository,
                            aiRepository = aiRepository
                        ) as T
                    }
                    modelClass.isAssignableFrom(AiViewModel::class.java) -> {
                        AiViewModel(aiRepository, productRepository) as T
                    }
                    modelClass.isAssignableFrom(CartViewModel::class.java) -> {
                        CartViewModel(cartRepository) as T
                    }
                    modelClass.isAssignableFrom(OcrViewModel::class.java) -> {
                        OcrViewModel(OcrRepository()) as T
                    }
                    else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }
}
