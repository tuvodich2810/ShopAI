package com.example.shopai

import com.example.shopai.data.local.entity.CartItemEntity
import com.example.shopai.data.remote.dto.Candidate
import com.example.shopai.data.remote.dto.Content
import com.example.shopai.data.remote.dto.GeminiResponse
import com.example.shopai.data.remote.dto.Part
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.data.remote.dto.firstText
import com.example.shopai.data.remote.dto.toCartItemEntity
import com.example.shopai.data.remote.dto.toFavoriteEntity
import com.example.shopai.utils.discountedPrice
import com.example.shopai.utils.toPriceText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShopAiUnitTest {

    @Test
    fun `price formatting and discount calculation are accurate`() {
        assertEquals("$19.99", 19.99.toPriceText())
        assertEquals("$0.00", (-5.0).toPriceText())
        assertEquals(80.0, 100.0.discountedPrice(20.0), 0.001)
    }

    @Test
    fun `gemini response firstText handles empty or blocked candidates safely`() {
        val emptyResponse = GeminiResponse(candidates = null)
        assertNull(emptyResponse.firstText())

        val validResponse = GeminiResponse(
            candidates = listOf(
                Candidate(
                    content = Content(
                        role = "model",
                        parts = listOf(Part("  Gợi ý sản phẩm phù hợp  "))
                    )
                )
            )
        )
        assertEquals("Gợi ý sản phẩm phù hợp", validResponse.firstText())
    }

    @Test
    fun `product dto maps cleanly to cart and favorite entities`() {
        val dto = ProductDto(
            id = 42,
            title = "Wireless Headphones",
            price = 200.0,
            discountPercentage = 10.0,
            rating = 4.7,
            thumbnail = null
        )
        val cartEntity = dto.toCartItemEntity(quantity = 2)
        assertEquals(42, cartEntity.productId)
        assertEquals("", cartEntity.thumbnail)
        assertEquals(2, cartEntity.quantity)

        val favEntity = dto.toFavoriteEntity(addedAt = 12345L)
        assertEquals(42, favEntity.productId)
        assertEquals(4.7, favEntity.rating, 0.001)
        assertEquals(12345L, favEntity.addedAt)
    }

    @Test
    fun `cart total respects quantity and discount`() {
        val items = listOf(
            CartItemEntity(1, "A", 100.0, 10.0, "", 2), // 90 * 2 = 180
            CartItemEntity(2, "B", 50.0, 0.0, "", 1)    // 50 * 1 = 50
        )
        val total = items.sumOf { it.price.discountedPrice(it.discountPercentage) * it.quantity }
        assertEquals(230.0, total, 0.001)
    }
}
