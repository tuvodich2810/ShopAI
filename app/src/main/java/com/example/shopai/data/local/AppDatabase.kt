package com.example.shopai.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.shopai.data.local.dao.CartDao
import com.example.shopai.data.local.dao.ChatDao
import com.example.shopai.data.local.dao.FavoriteDao
import com.example.shopai.data.local.entity.CartItemEntity
import com.example.shopai.data.local.entity.ChatHistoryEntity
import com.example.shopai.data.local.entity.FavoriteEntity

@Database(
    entities = [
        CartItemEntity::class,
        FavoriteEntity::class,
        ChatHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun cartDao(): CartDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "shopai.db"
                )
                    .fallbackToDestructiveMigration()
                    .build().also { instance = it }
            }
        }
    }
}
