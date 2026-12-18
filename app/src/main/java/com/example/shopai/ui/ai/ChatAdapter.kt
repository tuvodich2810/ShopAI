package com.example.shopai.ui.ai

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.shopai.data.local.entity.ChatHistoryEntity
import com.example.shopai.databinding.ItemChatAiBinding
import com.example.shopai.databinding.ItemChatUserBinding

class ChatAdapter :
    ListAdapter<ChatHistoryEntity, RecyclerView.ViewHolder>(DiffCallback) {

    override fun getItemViewType(position: Int): Int {
        return if (getItem(position).role == "user") VIEW_TYPE_USER else VIEW_TYPE_AI
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_USER) {
            UserViewHolder(ItemChatUserBinding.inflate(inflater, parent, false))
        } else {
            AiViewHolder(ItemChatAiBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = getItem(position)
        when (holder) {
            is UserViewHolder -> holder.bind(item)
            is AiViewHolder -> holder.bind(item)
        }
    }

    class UserViewHolder(
        private val binding: ItemChatUserBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ChatHistoryEntity) {
            binding.tvMessage.text = item.message
        }
    }

    class AiViewHolder(
        private val binding: ItemChatAiBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ChatHistoryEntity) {
            binding.tvMessage.text = item.message
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ChatHistoryEntity>() {
        override fun areItemsTheSame(
            oldItem: ChatHistoryEntity,
            newItem: ChatHistoryEntity
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: ChatHistoryEntity,
            newItem: ChatHistoryEntity
        ): Boolean = oldItem == newItem
    }

    private companion object {
        const val VIEW_TYPE_USER = 1
        const val VIEW_TYPE_AI = 2
    }
}
