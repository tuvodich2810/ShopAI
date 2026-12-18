package com.example.shopai.ui.cart

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.shopai.R
import com.example.shopai.data.local.entity.CartItemEntity
import com.example.shopai.databinding.ItemCartBinding
import com.example.shopai.utils.discountedPrice
import com.example.shopai.utils.toPriceText

class CartAdapter(
    private val onIncrease: (Int) -> Unit,
    private val onDecrease: (Int) -> Unit,
    private val onRemove: (Int) -> Unit,
    private val onItemClick: (Int) -> Unit
) : ListAdapter<CartItemEntity, CartAdapter.CartViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CartViewHolder {
        val binding = ItemCartBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CartViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CartViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class CartViewHolder(
        private val binding: ItemCartBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CartItemEntity) {
            binding.tvTitle.text = item.title
            val unitPrice = item.price.discountedPrice(item.discountPercentage)
            binding.tvPrice.text = (unitPrice * item.quantity).toPriceText()
            binding.tvQuantity.text = item.quantity.toString()

            Glide.with(binding.ivThumbnail)
                .load(item.thumbnail)
                .placeholder(R.drawable.ic_empty)
                .error(R.drawable.ic_error)
                .centerCrop()
                .into(binding.ivThumbnail)

            binding.btnIncrease.setOnClickListener { onIncrease(item.productId) }
            binding.btnDecrease.setOnClickListener { onDecrease(item.productId) }
            binding.btnRemove.setOnClickListener { onRemove(item.productId) }
            binding.root.setOnClickListener { onItemClick(item.productId) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CartItemEntity>() {
        override fun areItemsTheSame(oldItem: CartItemEntity, newItem: CartItemEntity): Boolean =
            oldItem.productId == newItem.productId

        override fun areContentsTheSame(oldItem: CartItemEntity, newItem: CartItemEntity): Boolean =
            oldItem == newItem
    }
}
