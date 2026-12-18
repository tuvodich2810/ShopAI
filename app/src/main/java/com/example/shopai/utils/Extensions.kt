package com.example.shopai.utils

import java.util.Locale
import kotlin.math.max

/**
 * Formats a numeric price consistently in USD (e.g. $19.99).
 */
fun Double.toPriceText(): String {
    val safePrice = max(0.0, this)
    return String.format(Locale.US, "$%.2f", safePrice)
}

/**
 * Computes the final price after applying [discountPercentage].
 */
fun Double.discountedPrice(discountPercentage: Double): Double {
    val clampedDiscount = discountPercentage.coerceIn(0.0, 99.0)
    return max(0.0, this * (1.0 - clampedDiscount / 100.0))
}
