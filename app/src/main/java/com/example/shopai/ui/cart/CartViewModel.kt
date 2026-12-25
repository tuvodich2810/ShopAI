package com.example.shopai.ui.cart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.shopai.data.local.entity.CartItemEntity
import com.example.shopai.data.local.entity.FavoriteEntity
import com.example.shopai.data.repository.CartRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CartViewModel(
    private val cartRepository: CartRepository
) : ViewModel() {

    var selectedTabIndex: Int = 0

    val cartItems: StateFlow<List<CartItemEntity>> = cartRepository.observeCart()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<FavoriteEntity>> = cartRepository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalPrice: StateFlow<Double> = cartItems
        .map { items -> cartRepository.calculateTotal(items) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun increase(productId: Int) {
        viewModelScope.launch {
            cartRepository.changeQuantity(productId, delta = 1)
        }
    }

    fun decrease(productId: Int) {
        viewModelScope.launch {
            cartRepository.changeQuantity(productId, delta = -1)
        }
    }

    fun remove(productId: Int) {
        viewModelScope.launch {
            cartRepository.removeFromCart(productId)
        }
    }

    fun clearCart() {
        viewModelScope.launch {
            cartRepository.clearCart()
        }
    }

    fun removeFavorite(productId: Int) {
        viewModelScope.launch {
            cartRepository.removeFavorite(productId)
        }
    }

    fun moveFavoriteToCart(favorite: FavoriteEntity) {
        viewModelScope.launch {
            cartRepository.addCartItem(
                CartItemEntity(
                    productId = favorite.productId,
                    title = favorite.title,
                    price = favorite.price,
                    discountPercentage = favorite.discountPercentage,
                    thumbnail = favorite.thumbnail,
                    quantity = 1
                )
            )
        }
    }
}
