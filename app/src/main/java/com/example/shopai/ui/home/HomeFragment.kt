package com.example.shopai.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.shopai.R
import com.example.shopai.ShopAiApp
import com.example.shopai.data.remote.dto.CategoryDto
import com.example.shopai.databinding.FragmentHomeBinding
import com.example.shopai.utils.Resource
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding ?: error("Binding accessed outside view lifecycle")

    private val viewModel: HomeViewModel by viewModels {
        (requireActivity().application as ShopAiApp).viewModelFactory
    }

    private lateinit var adapter: ProductAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSearch()
        setupListeners()
        observeState()
    }

    private fun setupRecyclerView() {
        adapter = ProductAdapter { productId ->
            val action = HomeFragmentDirections.actionHomeToDetail(productId)
            findNavController().navigate(action)
        }
        val gridLayoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvProducts.layoutManager = gridLayoutManager
        binding.rvProducts.adapter = adapter
        binding.rvProducts.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0) return
                val totalItemCount = gridLayoutManager.itemCount
                val lastVisible = gridLayoutManager.findLastVisibleItemPosition()
                if (totalItemCount > 0 && lastVisible >= totalItemCount - 4) {
                    viewModel.loadNextPage()
                }
            }
        })
    }

    private fun setupSearch() {
        binding.etSearch.doAfterTextChanged { text ->
            viewModel.search(text?.toString().orEmpty())
        }
    }

    private fun setupListeners() {
        binding.layoutError.btnRetry.setOnClickListener {
            viewModel.retry()
        }
        binding.layoutEmpty.tvEmptyMessage.text = getString(R.string.home_empty)
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.products.collect { state ->
                        when (state) {
                            is Resource.Loading -> {
                                binding.pbLoading.isVisible = true
                                binding.rvProducts.isVisible = false
                                binding.layoutError.root.isVisible = false
                                binding.layoutEmpty.root.isVisible = false
                            }
                            is Resource.Success -> {
                                binding.pbLoading.isVisible = false
                                binding.layoutError.root.isVisible = false
                                val items = state.data
                                binding.rvProducts.isVisible = items.isNotEmpty()
                                binding.layoutEmpty.root.isVisible = items.isEmpty()
                                adapter.submitList(items)
                            }
                            is Resource.Error -> {
                                binding.pbLoading.isVisible = false
                                binding.rvProducts.isVisible = false
                                binding.layoutEmpty.root.isVisible = false
                                binding.layoutError.root.isVisible = true
                                binding.layoutError.tvErrorMessage.text = state.message
                            }
                        }
                    }
                }

                launch {
                    viewModel.isLoadingMore.collect { loadingMore ->
                        binding.pbLoadMore.isVisible = loadingMore
                    }
                }

                launch {
                    viewModel.categories.collect { categories ->
                        renderCategoryChips(categories, viewModel.selectedCategory.value)
                    }
                }

                launch {
                    viewModel.selectedCategory.collect { selectedSlug ->
                        if (selectedSlug != null && !binding.etSearch.text.isNullOrEmpty()) {
                            binding.etSearch.setText("")
                        }
                        renderCategoryChips(viewModel.categories.value, selectedSlug)
                    }
                }
            }
        }
    }

    private fun renderCategoryChips(categories: List<CategoryDto>, selectedSlug: String?) {
        val chipGroup = binding.chipGroupCategories
        chipGroup.setOnCheckedStateChangeListener(null)
        chipGroup.removeAllViews()

        val allChip = createCategoryChip(getString(R.string.category_all), null, selectedSlug == null)
        chipGroup.addView(allChip)

        categories.forEach { category ->
            val isChecked = category.slug == selectedSlug
            chipGroup.addView(createCategoryChip(category.name, category.slug, isChecked))
        }

        chipGroup.setOnCheckedStateChangeListener { group, checkedIds ->
            val checkedId = checkedIds.firstOrNull() ?: View.NO_ID
            val chip = group.children.firstOrNull { it.id == checkedId } as? Chip
            val slug = chip?.tag as? String
            viewModel.selectCategory(slug)
        }
    }

    private fun createCategoryChip(label: String, slug: String?, checked: Boolean): Chip {
        return Chip(requireContext()).apply {
            id = View.generateViewId()
            text = label
            tag = slug
            isCheckable = true
            isChecked = checked
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
