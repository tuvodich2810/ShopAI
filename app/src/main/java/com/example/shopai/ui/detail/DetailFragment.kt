package com.example.shopai.ui.detail

import android.content.Intent
import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.example.shopai.R
import com.example.shopai.ShopAiApp
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.databinding.FragmentDetailBinding
import com.example.shopai.utils.Resource
import com.example.shopai.utils.discountedPrice
import com.example.shopai.utils.toPriceText
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class DetailFragment : Fragment() {

    private var _binding: FragmentDetailBinding? = null
    private val binding get() = _binding ?: error("Binding accessed outside view lifecycle")

    private val viewModel: DetailViewModel by viewModels {
        (requireActivity().application as ShopAiApp).viewModelFactory
    }

    private val imageAdapter = DetailImageAdapter()
    private val reviewAdapter = ReviewAdapter()
    private var imageCount = 0

    private val pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            updateImageIndicator(position)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupViews()
        setupListeners()
        observeState()
    }

    private fun setupViews() {
        binding.vpImages.adapter = imageAdapter
        binding.vpImages.registerOnPageChangeCallback(pageChangeCallback)
        binding.rvReviews.layoutManager = LinearLayoutManager(requireContext())
        binding.rvReviews.adapter = reviewAdapter
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener {
            findNavController().navigateUp()
        }
        binding.layoutError.btnRetry.setOnClickListener {
            viewModel.retry()
        }
        binding.btnAddToCart.setOnClickListener {
            viewModel.addToCart()
            Snackbar.make(binding.root, R.string.detail_added_to_cart, Snackbar.LENGTH_SHORT).show()
        }
        binding.btnFavorite.setOnClickListener {
            val wasFavorite = viewModel.isFavorite.value
            viewModel.toggleFavorite()
            val messageRes = if (wasFavorite) {
                R.string.detail_favorite_removed
            } else {
                R.string.detail_favorite_added
            }
            Snackbar.make(binding.root, messageRes, Snackbar.LENGTH_SHORT).show()
        }
        binding.btnShare.setOnClickListener {
            shareCurrentProduct()
        }
        binding.btnAskAi.setOnClickListener {
            viewModel.askAi()
        }
        binding.btnAiRetry.setOnClickListener {
            viewModel.askAi()
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.product.collect { state ->
                        when (state) {
                            is Resource.Loading -> {
                                binding.pbLoading.isVisible = true
                                binding.scrollContent.isVisible = false
                                binding.bottomActionBar.isVisible = false
                                binding.layoutError.root.isVisible = false
                            }
                            is Resource.Success -> {
                                binding.pbLoading.isVisible = false
                                binding.layoutError.root.isVisible = false
                                binding.scrollContent.isVisible = true
                                binding.bottomActionBar.isVisible = true
                                bindProduct(state.data)
                            }
                            is Resource.Error -> {
                                binding.pbLoading.isVisible = false
                                binding.scrollContent.isVisible = false
                                binding.bottomActionBar.isVisible = false
                                binding.layoutError.root.isVisible = true
                                binding.layoutError.tvErrorMessage.text = state.message
                            }
                        }
                    }
                }

                launch {
                    viewModel.isFavorite.collect { favorite ->
                        binding.btnFavorite.setImageResource(
                            if (favorite) R.drawable.ic_favorite_filled
                            else R.drawable.ic_favorite_border
                        )
                    }
                }

                launch {
                    viewModel.aiAdvice.collect { adviceState ->
                        when (adviceState) {
                            null -> {
                                binding.cardAiAdvice.isVisible = false
                                binding.btnAskAi.isEnabled = true
                            }
                            is Resource.Loading -> {
                                binding.cardAiAdvice.isVisible = true
                                binding.pbAiLoading.isVisible = true
                                binding.tvAiAdviceBody.text = getString(R.string.detail_ai_loading)
                                binding.btnAiRetry.isVisible = false
                                binding.btnAskAi.isEnabled = false
                            }
                            is Resource.Success -> {
                                binding.cardAiAdvice.isVisible = true
                                binding.pbAiLoading.isVisible = false
                                binding.tvAiAdviceBody.text = adviceState.data
                                binding.btnAiRetry.isVisible = false
                                binding.btnAskAi.isEnabled = true
                            }
                            is Resource.Error -> {
                                binding.cardAiAdvice.isVisible = true
                                binding.pbAiLoading.isVisible = false
                                binding.tvAiAdviceBody.text = adviceState.message
                                binding.btnAiRetry.isVisible = true
                                binding.btnAskAi.isEnabled = true
                            }
                        }
                    }
                }
            }
        }
    }

    private fun bindProduct(product: ProductDto) {
        val images = product.images?.takeIf { it.isNotEmpty() }
            ?: listOfNotNull(product.thumbnail)
        imageCount = images.size
        imageAdapter.submitList(images)
        updateImageIndicator(binding.vpImages.currentItem)

        val inStock = product.stock > 0
        binding.btnAddToCart.isEnabled = inStock
        binding.btnAddToCart.setText(
            if (inStock) R.string.detail_add_to_cart else R.string.detail_out_of_stock
        )

        binding.tvTitle.text = product.title
        val brandText = product.brand ?: getString(R.string.detail_brand_unknown)
        val stockText = getString(R.string.detail_stock_format, product.stock)
        binding.tvBrandStock.text = "$brandText • $stockText"

        val finalPrice = product.price.discountedPrice(product.discountPercentage)
        binding.tvFinalPrice.text = finalPrice.toPriceText()

        val discountInt = product.discountPercentage.roundToInt()
        binding.tvDiscountBadge.isVisible = discountInt > 0
        binding.tvOriginalPrice.isVisible = discountInt > 0
        if (discountInt > 0) {
            binding.tvDiscountBadge.text = getString(R.string.discount_format, discountInt)
            binding.tvOriginalPrice.text = product.price.toPriceText()
            binding.tvOriginalPrice.paintFlags =
                binding.tvOriginalPrice.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            binding.tvOriginalPrice.paintFlags =
                binding.tvOriginalPrice.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }

        binding.tvRating.text = getString(R.string.rating_format, product.rating)
        binding.tvDescription.text = product.description.orEmpty()

        val reviews = product.reviews.orEmpty()
        binding.tvNoReviews.isVisible = reviews.isEmpty()
        binding.rvReviews.isVisible = reviews.isNotEmpty()
        reviewAdapter.submitList(reviews)
    }

    private fun shareCurrentProduct() {
        val product = (viewModel.product.value as? Resource.Success)?.data ?: return
        val finalPrice = product.price.discountedPrice(product.discountPercentage).toPriceText()
        val shareText = getString(
            R.string.detail_share_text_format,
            product.title,
            finalPrice,
            product.rating,
            product.description.orEmpty().take(140)
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, product.title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(sendIntent, getString(R.string.detail_share_chooser)))
    }

    private fun updateImageIndicator(position: Int) {
        if (_binding == null) return
        if (imageCount > 1) {
            val safeIndex = position.coerceIn(0, imageCount - 1)
            binding.tvImageIndicator.isVisible = true
            binding.tvImageIndicator.text =
                getString(R.string.detail_image_indicator_format, safeIndex + 1, imageCount)
        } else {
            binding.tvImageIndicator.isVisible = false
        }
    }

    override fun onDestroyView() {
        binding.vpImages.unregisterOnPageChangeCallback(pageChangeCallback)
        super.onDestroyView()
        _binding = null
    }
}
