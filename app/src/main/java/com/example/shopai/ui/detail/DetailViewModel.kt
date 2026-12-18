package com.example.shopai.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.data.repository.AiRepository
import com.example.shopai.data.repository.CartRepository
import com.example.shopai.data.repository.ProductRepository
import com.example.shopai.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val productRepository: ProductRepository,
    private val cartRepository: CartRepository,
    private val aiRepository: AiRepository
) : ViewModel() {

    private val productId: Int = savedStateHandle["productId"] ?: 0

    private val _product = MutableStateFlow<Resource<ProductDto>>(Resource.Loading)
    val product: StateFlow<Resource<ProductDto>> = _product.asStateFlow()

    val isFavorite: StateFlow<Boolean> = cartRepository.isFavorite(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _aiAdvice = MutableStateFlow<Resource<String>?>(null)
    val aiAdvice: StateFlow<Resource<String>?> = _aiAdvice.asStateFlow()

    init {
        load()
    }

    fun load() {
        if (productId <= 0) {
            _product.value = Resource.Error("Không tìm thấy mã sản phẩm hợp lệ.")
            return
        }
        viewModelScope.launch {
            _product.value = Resource.Loading
            _product.value = productRepository.getProduct(productId)
        }
    }

    fun retry() = load()

    fun addToCart() {
        val current = (_product.value as? Resource.Success)?.data ?: return
        viewModelScope.launch {
            cartRepository.addToCart(current)
        }
    }

    fun toggleFavorite() {
        val current = (_product.value as? Resource.Success)?.data ?: return
        viewModelScope.launch {
            cartRepository.toggleFavorite(current)
        }
    }

    fun askAi() {
        val current = (_product.value as? Resource.Success)?.data ?: return
        if (_aiAdvice.value is Resource.Loading) return
        viewModelScope.launch {
            _aiAdvice.value = Resource.Loading
            _aiAdvice.value = aiRepository.askAboutProduct(current)
        }
    }
}
