package com.example.shopai.ui.cart

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.shopai.R
import com.example.shopai.data.local.entity.FavoriteEntity
import com.example.shopai.databinding.ItemFavoriteBinding
import com.example.shopai.utils.discountedPrice
import com.example.shopai.utils.toPriceText

class FavoriteAdapter(
    private val onMoveToCart: (FavoriteEntity) -> Unit,
    private val onRemoveFavorite: (Int) -> Unit,
    private val onItemClick: (Int) -> Unit
) : ListAdapter<FavoriteEntity, FavoriteAdapter.FavoriteViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FavoriteViewHolder {
        val binding = ItemFavoriteBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FavoriteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FavoriteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class FavoriteViewHolder(
        private val binding: ItemFavoriteBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: FavoriteEntity) {
            binding.tvTitle.text = item.title
            val finalPrice = item.price.discountedPrice(item.discountPercentage)
            binding.tvPrice.text = finalPrice.toPriceText()

            Glide.with(binding.ivThumbnail)
                .load(item.thumbnail)
                .placeholder(R.drawable.ic_empty)
                .error(R.drawable.ic_error)
                .centerCrop()
                .into(binding.ivThumbnail)

            binding.btnMoveToCart.setOnClickListener { onMoveToCart(item) }
            binding.btnRemoveFavorite.setOnClickListener { onRemoveFavorite(item.productId) }
            binding.root.setOnClickListener { onItemClick(item.productId) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<FavoriteEntity>() {
        override fun areItemsTheSame(oldItem: FavoriteEntity, newItem: FavoriteEntity): Boolean =
            oldItem.productId == newItem.productId

        override fun areContentsTheSame(oldItem: FavoriteEntity, newItem: FavoriteEntity): Boolean =
            oldItem == newItem
    }
}
