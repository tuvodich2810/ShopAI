package com.example.shopai.data.repository

import android.util.Log
import com.example.shopai.data.local.dao.CartDao
import com.example.shopai.data.local.dao.FavoriteDao
import com.example.shopai.data.local.entity.CartItemEntity
import com.example.shopai.data.local.entity.FavoriteEntity
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.data.remote.dto.toCartItemEntity
import com.example.shopai.data.remote.dto.toFavoriteEntity
import com.example.shopai.utils.Constants
import com.example.shopai.utils.discountedPrice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CartRepository(
    private val cartDao: CartDao,
    private val favoriteDao: FavoriteDao
) {

    fun observeCart(): Flow<List<CartItemEntity>> = cartDao.observeAll()

    suspend fun addToCart(product: ProductDto) = withContext(Dispatchers.IO) {
        addCartItem(product.toCartItemEntity(quantity = 1))
    }

    suspend fun addCartItem(item: CartItemEntity) = withContext(Dispatchers.IO) {
        val existing = cartDao.getById(item.productId)
        if (existing != null) {
            val newQty = existing.quantity + item.quantity
            cartDao.updateQuantity(item.productId, newQty)
            Log.d(Constants.LOG_TAG, "CartRepository.addCartItem updated id=${item.productId} qty=$newQty")
        } else {
            cartDao.insertOrReplace(item)
            Log.d(Constants.LOG_TAG, "CartRepository.addCartItem inserted id=${item.productId}")
        }
    }

    suspend fun changeQuantity(productId: Int, delta: Int) = withContext(Dispatchers.IO) {
        val existing = cartDao.getById(productId) ?: return@withContext
        val newQty = existing.quantity + delta
        if (newQty <= 0) {
            cartDao.delete(productId)
            Log.d(Constants.LOG_TAG, "CartRepository.changeQuantity removed id=$productId")
        } else {
            cartDao.updateQuantity(productId, newQty)
            Log.d(Constants.LOG_TAG, "CartRepository.changeQuantity updated id=$productId qty=$newQty")
        }
    }

    suspend fun removeFromCart(productId: Int) = withContext(Dispatchers.IO) {
        cartDao.delete(productId)
        Log.d(Constants.LOG_TAG, "CartRepository.removeFromCart id=$productId")
    }

    suspend fun clearCart() = withContext(Dispatchers.IO) {
        cartDao.clear()
        Log.d(Constants.LOG_TAG, "CartRepository.clearCart")
    }

    fun observeFavorites(): Flow<List<FavoriteEntity>> = favoriteDao.observeAll()

    fun isFavorite(productId: Int): Flow<Boolean> = favoriteDao.isFavorite(productId)

    suspend fun toggleFavorite(product: ProductDto) = withContext(Dispatchers.IO) {
        val existing = favoriteDao.getById(product.id)
        if (existing != null) {
            favoriteDao.delete(product.id)
            Log.d(Constants.LOG_TAG, "CartRepository.toggleFavorite removed id=${product.id}")
        } else {
            favoriteDao.insert(product.toFavoriteEntity())
            Log.d(Constants.LOG_TAG, "CartRepository.toggleFavorite added id=${product.id}")
        }
    }

    suspend fun removeFavorite(productId: Int) = withContext(Dispatchers.IO) {
        favoriteDao.delete(productId)
        Log.d(Constants.LOG_TAG, "CartRepository.removeFavorite id=$productId")
    }

    fun calculateTotal(items: List<CartItemEntity>): Double =
        items.sumOf { item ->
            item.price.discountedPrice(item.discountPercentage) * item.quantity
        }
}
