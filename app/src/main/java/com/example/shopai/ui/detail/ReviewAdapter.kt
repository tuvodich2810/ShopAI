package com.example.shopai.ui.detail

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.shopai.R
import com.example.shopai.data.remote.dto.ReviewDto
import com.example.shopai.databinding.ItemReviewBinding

class ReviewAdapter :
    ListAdapter<ReviewDto, ReviewAdapter.ReviewViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReviewViewHolder {
        val binding = ItemReviewBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ReviewViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ReviewViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ReviewViewHolder(
        private val binding: ItemReviewBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(review: ReviewDto) {
            val context = binding.root.context
            binding.tvReviewer.text =
                review.reviewerName ?: context.getString(R.string.detail_reviewer_anonymous)
            binding.tvReviewRating.text = "★ ${review.rating}"
            binding.tvReviewComment.text = review.comment.orEmpty()
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ReviewDto>() {
        override fun areItemsTheSame(oldItem: ReviewDto, newItem: ReviewDto): Boolean =
            oldItem.reviewerName == newItem.reviewerName && oldItem.date == newItem.date

        override fun areContentsTheSame(oldItem: ReviewDto, newItem: ReviewDto): Boolean =
            oldItem == newItem
    }
}
