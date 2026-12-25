package com.example.shopai.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.shopai.data.remote.dto.CategoryDto
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.data.repository.ProductRepository
import com.example.shopai.utils.Constants
import com.example.shopai.utils.Resource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(
    private val productRepository: ProductRepository
) : ViewModel() {

    private val _products = MutableStateFlow<Resource<List<ProductDto>>>(Resource.Loading)
    val products: StateFlow<Resource<List<ProductDto>>> = _products.asStateFlow()

    private val _categories = MutableStateFlow<List<CategoryDto>>(emptyList())
    val categories: StateFlow<List<CategoryDto>> = _categories.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _loadMoreError = MutableStateFlow<String?>(null)
    val loadMoreError: StateFlow<String?> = _loadMoreError.asStateFlow()

    private var currentPage = 0
    private var canLoadMore = true
    private var loadedItems = mutableListOf<ProductDto>()
    private var searchJob: Job? = null
    private var loadJob: Job? = null

    init {
        loadCategories()
        loadFirstPage()
    }

    fun loadCategories() {
        viewModelScope.launch {
            val result = productRepository.getCategories()
            if (result is Resource.Success) {
                _categories.value = result.data
            }
        }
    }

    fun loadFirstPage() {
        currentPage = 0
        canLoadMore = true
        loadedItems.clear()
        fetchPage(page = 0, isRefresh = true)
    }

    fun loadNextPage() {
        if (!canLoadMore || _isLoadingMore.value || _products.value is Resource.Loading) return
        fetchPage(page = currentPage + 1, isRefresh = false)
    }

    fun search(newQuery: String) {
        val trimmed = newQuery.trim()
        if (trimmed == _query.value) return
        _query.value = trimmed
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            if (trimmed.isNotEmpty()) {
                _selectedCategory.value = null
            }
            loadFirstPage()
        }
    }

    fun selectCategory(slug: String?) {
        if (_selectedCategory.value == slug) return
        _selectedCategory.value = slug
        if (slug != null) {
            _query.value = ""
            searchJob?.cancel()
        }
        loadFirstPage()
    }

    fun retry() {
        if (_categories.value.isEmpty()) {
            loadCategories()
        }
        loadFirstPage()
    }

    fun clearLoadMoreError() {
        _loadMoreError.value = null
    }

    private fun fetchPage(page: Int, isRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _loadMoreError.value = null
            if (isRefresh) {
                _products.value = Resource.Loading
            } else {
                _isLoadingMore.value = true
            }

            val currentQuery = _query.value
            val currentSlug = _selectedCategory.value

            val result = when {
                currentQuery.isNotEmpty() -> productRepository.search(currentQuery, page)
                !currentSlug.isNullOrBlank() -> productRepository.getByCategory(currentSlug, page)
                else -> productRepository.getProducts(page)
            }

            when (result) {
                is Resource.Success -> {
                    val response = result.data
                    currentPage = page
                    if (isRefresh) {
                        loadedItems = response.products.toMutableList()
                    } else {
                        val existingIds = loadedItems.mapTo(HashSet()) { it.id }
                        loadedItems.addAll(response.products.filter { it.id !in existingIds })
                    }
                    canLoadMore = loadedItems.size < response.total &&
                        response.products.size >= Constants.PAGE_SIZE
                    _products.value = Resource.Success(loadedItems.toList())
                }
                is Resource.Error -> {
                    if (isRefresh) {
                        _products.value = result
                    } else {
                        _loadMoreError.value = result.message
                    }
                }
                is Resource.Loading -> Unit
            }
            _isLoadingMore.value = false
        }
    }
}
