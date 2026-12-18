package com.example.shopai.ui.home

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.shopai.R
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.databinding.ItemProductBinding
import com.example.shopai.utils.discountedPrice
import com.example.shopai.utils.toPriceText
import kotlin.math.roundToInt

class ProductAdapter(
    private val onItemClick: (Int) -> Unit
) : ListAdapter<ProductDto, ProductAdapter.ProductViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val binding = ItemProductBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ProductViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ProductViewHolder(
        private val binding: ItemProductBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ProductDto) {
            val context = binding.root.context
            binding.tvTitle.text = item.title

            val finalPrice = item.price.discountedPrice(item.discountPercentage)
            binding.tvFinalPrice.text = finalPrice.toPriceText()

            val discountInt = item.discountPercentage.roundToInt()
            binding.tvDiscountBadge.isVisible = discountInt > 0
            binding.tvOriginalPrice.isVisible = discountInt > 0
            if (discountInt > 0) {
                binding.tvDiscountBadge.text = context.getString(R.string.discount_format, discountInt)
                binding.tvOriginalPrice.text = item.price.toPriceText()
                binding.tvOriginalPrice.paintFlags =
                    binding.tvOriginalPrice.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                binding.tvOriginalPrice.paintFlags =
                    binding.tvOriginalPrice.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }

            binding.tvRating.text = context.getString(R.string.rating_format, item.rating)

            Glide.with(binding.ivThumbnail)
                .load(item.thumbnail ?: item.images?.firstOrNull())
                .placeholder(R.drawable.ic_empty)
                .error(R.drawable.ic_error)
                .centerCrop()
                .into(binding.ivThumbnail)

            binding.root.setOnClickListener {
                onItemClick(item.id)
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ProductDto>() {
        override fun areItemsTheSame(oldItem: ProductDto, newItem: ProductDto): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: ProductDto, newItem: ProductDto): Boolean =
            oldItem == newItem
    }
}
