package com.example.shopai.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val productId: Int,
    val title: String,
    val price: Double,
    val discountPercentage: Double = 0.0,
    val thumbnail: String,
    val rating: Double,
    val addedAt: Long
)
