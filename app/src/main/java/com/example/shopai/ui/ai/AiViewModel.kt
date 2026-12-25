package com.example.shopai.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.shopai.data.local.entity.ChatHistoryEntity
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.data.repository.AiRepository
import com.example.shopai.data.repository.ProductRepository
import com.example.shopai.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AiViewModel(
    private val aiRepository: AiRepository,
    private val productRepository: ProductRepository
) : ViewModel() {

    val messages: StateFlow<List<ChatHistoryEntity>> = aiRepository.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var lastQuestion: String? = null

    fun send(question: String) {
        sendInternal(question, saveUserMessage = true)
    }

    fun retryLast() {
        val question = lastQuestion ?: return
        sendInternal(question, saveUserMessage = false)
    }

    private fun sendInternal(question: String, saveUserMessage: Boolean) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _sending.value) return

        lastQuestion = trimmed
        _error.value = null
        _sending.value = true

        viewModelScope.launch {
            val candidateProducts = findCandidateProducts(trimmed)
            when (val result = aiRepository.chat(trimmed, candidateProducts, saveUserMessage)) {
                is Resource.Error -> _error.value = result.message
                is Resource.Success, is Resource.Loading -> Unit
            }
            _sending.value = false
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun clearHistory() {
        viewModelScope.launch {
            aiRepository.clearHistory()
        }
    }

    private suspend fun findCandidateProducts(question: String): List<ProductDto> {
        val searchKeyword = extractSearchKeyword(question)
        if (searchKeyword.isNotEmpty()) {
            val searchResult = productRepository.search(searchKeyword, page = 0)
            if (searchResult is Resource.Success && searchResult.data.products.isNotEmpty()) {
                return searchResult.data.products.take(10)
            }
        }
        val fallbackResult = productRepository.getProducts(page = 0)
        return if (fallbackResult is Resource.Success) {
            fallbackResult.data.products.take(10)
        } else {
            emptyList()
        }
    }

    private fun extractSearchKeyword(question: String): String {
        val lower = question.lowercase()
        val mapping = mapOf(
            "điện thoại" to "phone",
            "phone" to "phone",
            "iphone" to "iphone",
            "samsung" to "samsung",
            "laptop" to "laptop",
            "máy tính" to "laptop",
            "nước hoa" to "perfume",
            "mỹ phẩm" to "beauty",
            "son" to "lipstick",
            "đồng hồ" to "watch",
            "giày" to "shoes",
            "túi" to "bag",
            "kính" to "sunglasses",
            "quà" to "gift"
        )
        mapping.entries.firstOrNull { lower.contains(it.key) }?.let { return it.value }

        return lower
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .firstOrNull { it.length >= 3 }
            .orEmpty()
    }
}
