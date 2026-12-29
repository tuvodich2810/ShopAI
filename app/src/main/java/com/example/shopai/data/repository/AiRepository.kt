package com.example.shopai.data.repository

import android.util.Log
import com.example.shopai.BuildConfig
import com.example.shopai.data.local.dao.ChatDao
import com.example.shopai.data.local.entity.ChatHistoryEntity
import com.example.shopai.data.remote.api.GeminiApiService
import com.example.shopai.data.remote.dto.Content
import com.example.shopai.data.remote.dto.GeminiRequest
import com.example.shopai.data.remote.dto.GenerationConfig
import com.example.shopai.data.remote.dto.InlineData
import com.example.shopai.data.remote.dto.Part
import com.example.shopai.data.remote.dto.ProductDto
import com.example.shopai.data.remote.dto.firstText
import com.example.shopai.utils.Constants
import com.example.shopai.utils.Resource
import com.example.shopai.utils.discountedPrice
import com.example.shopai.utils.safeApiCall
import com.example.shopai.utils.toPriceText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class AiRepository(
    private val geminiApi: GeminiApiService,
    private val chatDao: ChatDao
) {

    fun observeHistory(): Flow<List<ChatHistoryEntity>> = chatDao.observeAll()

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        chatDao.clearAll()
        Log.d(Constants.LOG_TAG, "AiRepository.clearHistory")
    }

    suspend fun askAboutProduct(product: ProductDto): Resource<String> =
        withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isBlank()) {
                return@withContext Resource.Error(
                    "Chưa cấu hình GEMINI_API_KEY trong local.properties."
                )
            }

            val finalPrice = product.price.discountedPrice(product.discountPercentage).toPriceText()
            val prompt = buildString {
                appendLine("Hãy phân tích ngắn gọn sản phẩm sau bằng tiếng Việt (tối đa 120 từ):")
                appendLine("- Tên: ${product.title}")
                appendLine("- Thương hiệu: ${product.brand ?: "Chưa rõ"}")
                appendLine("- Giá sau giảm: $finalPrice (giảm ${product.discountPercentage.toInt()}%)")
                appendLine("- Đánh giá: ${product.rating}/5")
                appendLine("- Mô tả: ${product.description.orEmpty()}")
                appendLine("Trả lời gồm 3 ý ngắn: Ưu điểm, Nhược điểm/Lưu ý, và Có nên mua không.")
            }

            val request = GeminiRequest(
                contents = listOf(Content(role = "user", parts = listOf(Part(prompt)))),
                systemInstruction = Content(
                    parts = listOf(
                        Part("Bạn là trợ lý mua sắm ShopAI. Trả lời tiếng Việt tự nhiên, ngắn gọn, khách quan.")
                    )
                ),
                generationConfig = GenerationConfig(temperature = 0.6, maxOutputTokens = 1024)
            )

            Log.d(Constants.LOG_TAG, "AiRepository.askAboutProduct start id=${product.id}")
            when (val result = safeApiCall {
                geminiApi.generate(Constants.GEMINI_MODEL, apiKey, request)
            }) {
                is Resource.Error -> result
                is Resource.Loading -> Resource.Loading
                is Resource.Success -> {
                    val blockReason = result.data.promptFeedback?.blockReason
                    val text = result.data.firstText()
                    if (!blockReason.isNullOrBlank() || text == null) {
                        Log.d(Constants.LOG_TAG, "AiRepository.askAboutProduct blocked=$blockReason")
                        Resource.Error("AI không thể phản hồi nội dung này. Vui lòng thử lại.")
                    } else {
                        Log.d(Constants.LOG_TAG, "AiRepository.askAboutProduct success")
                        Resource.Success(text)
                    }
                }
            }
        }

    suspend fun chat(
        question: String,
        products: List<ProductDto>,
        saveUserMessage: Boolean = true
    ): Resource<String> =
        withContext(Dispatchers.IO) {
            val trimmedQuestion = question.trim()
            if (trimmedQuestion.isEmpty()) {
                return@withContext Resource.Error("Vui lòng nhập câu hỏi.")
            }

            val rawRecent = chatDao.getRecent(limit = 10).reversed()
            val recentTurns = if (!saveUserMessage && rawRecent.lastOrNull()?.role == "user") {
                rawRecent.dropLast(1)
            } else {
                rawRecent
            }

            if (saveUserMessage) {
                chatDao.insert(
                    ChatHistoryEntity(
                        role = "user",
                        message = trimmedQuestion,
                        timestamp = System.currentTimeMillis()
                    )
                )
            }

            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isBlank()) {
                return@withContext Resource.Error(
                    "Chưa cấu hình GEMINI_API_KEY trong local.properties."
                )
            }

            val contents = recentTurns.map { turn ->
                Content(
                    role = if (turn.role == "model") "model" else "user",
                    parts = listOf(Part(turn.message))
                )
            }.toMutableList()

            val catalogContext = if (products.isEmpty()) {
                "Hiện chưa tìm thấy sản phẩm khớp trực tiếp trong danh mục; hãy tư vấn chung và gợi ý người dùng thử từ khóa khác."
            } else {
                products.take(10).joinToString(separator = "\n") { p ->
                    val priceText = p.price.discountedPrice(p.discountPercentage).toPriceText()
                    "- [ID:${p.id}] ${p.title} | Giá: $priceText | Đánh giá: ${p.rating}/5"
                }
            }

            val userTurnPrompt = buildString {
                appendLine("Câu hỏi của khách hàng: $trimmedQuestion")
                appendLine()
                appendLine("Danh sách sản phẩm hiện có trong cửa hàng:")
                appendLine(catalogContext)
            }
            contents.add(Content(role = "user", parts = listOf(Part(userTurnPrompt))))

            val request = GeminiRequest(
                contents = contents,
                systemInstruction = Content(
                    parts = listOf(
                        Part(
                            "Bạn là trợ lý mua sắm ShopAI. Luôn trả lời bằng tiếng Việt, ngắn gọn, rõ ràng. " +
                                "Chỉ gợi ý sản phẩm có trong danh sách sản phẩm được cung cấp kèm tên và giá, " +
                                "không tự bịa thêm sản phẩm ngoài danh sách."
                        )
                    )
                ),
                generationConfig = GenerationConfig(temperature = 0.6, maxOutputTokens = 1024)
            )

            Log.d(Constants.LOG_TAG, "AiRepository.chat start turns=${contents.size}")
            when (val result = safeApiCall {
                geminiApi.generate(Constants.GEMINI_MODEL, apiKey, request)
            }) {
                is Resource.Error -> result
                is Resource.Loading -> Resource.Loading
                is Resource.Success -> {
                    val blockReason = result.data.promptFeedback?.blockReason
                    val replyText = result.data.firstText()
                    if (!blockReason.isNullOrBlank() || replyText == null) {
                        Log.d(Constants.LOG_TAG, "AiRepository.chat empty/blocked=$blockReason")
                        Resource.Error("AI chưa trả lời được câu hỏi này. Hãy thử diễn đạt khác.")
                    } else {
                        chatDao.insert(
                            ChatHistoryEntity(
                                role = "model",
                                message = replyText,
                                timestamp = System.currentTimeMillis()
                            )
                        )
                        Log.d(Constants.LOG_TAG, "AiRepository.chat saved model reply to Room")
                        Resource.Success(replyText)
                    }
                }
            }
        }

    suspend fun analyzeCroppedObject(
        base64Jpeg: String,
        coarseLabel: String
    ): Resource<ObjectVisionAdvice> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank()) {
            return@withContext Resource.Error(
                "Chưa cấu hình GEMINI_API_KEY trong local.properties."
            )
        }

        val prompt = buildString {
            appendLine("Đây là ảnh vùng vật thể đã được cắt từ camera (nhóm sơ bộ ML Kit: $coarseLabel).")
            appendLine("Hãy nhận diện chi tiết vật thể và trả lời đúng theo 2 dòng sau:")
            appendLine("KEYWORD: <1-2 từ khóa tiếng Anh ngắn gọn để tìm sản phẩm tương tự, ví dụ: watch, laptop, phone, sunglasses, shoes, bag, perfume>")
            appendLine("SUMMARY: <1-2 câu tiếng Việt mô tả ngắn vật thể và gợi ý sản phẩm tương tự>")
        }

        val request = GeminiRequest(
            contents = listOf(
                Content(
                    role = "user",
                    parts = listOf(
                        Part(text = prompt),
                        Part(inlineData = InlineData(mimeType = "image/jpeg", data = base64Jpeg))
                    )
                )
            ),
            systemInstruction = Content(
                parts = listOf(
                    Part("Bạn là trợ lý nhận diện sản phẩm ShopAI. Trả lời ngắn gọn, chính xác, đúng định dạng yêu cầu.")
                )
            ),
            generationConfig = GenerationConfig(temperature = 0.4, maxOutputTokens = 512)
        )

        Log.d(Constants.LOG_TAG, "AiRepository.analyzeCroppedObject start bytes=${base64Jpeg.length}")
        when (val result = safeApiCall {
            geminiApi.generate(Constants.GEMINI_MODEL, apiKey, request)
        }) {
            is Resource.Error -> result
            is Resource.Loading -> Resource.Loading
            is Resource.Success -> {
                val blockReason = result.data.promptFeedback?.blockReason
                val text = result.data.firstText()
                if (!blockReason.isNullOrBlank() || text == null) {
                    Log.d(Constants.LOG_TAG, "AiRepository.analyzeCroppedObject blocked=$blockReason")
                    Resource.Error("ShopAI không thể phân tích ảnh này. Hãy thử góc chụp rõ hơn.")
                } else {
                    Log.d(Constants.LOG_TAG, "AiRepository.analyzeCroppedObject success")
                    Resource.Success(parseObjectVisionAdvice(text, coarseLabel))
                }
            }
        }
    }

    companion object {
        fun parseObjectVisionAdvice(rawText: String, fallbackLabel: String): ObjectVisionAdvice {
            var keyword = ""
            val summaryLines = mutableListOf<String>()

            rawText.lines().forEach { line ->
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("KEYWORD:", ignoreCase = true) -> {
                        keyword = trimmed.substringAfter(":").trim()
                    }
                    trimmed.startsWith("SUMMARY:", ignoreCase = true) -> {
                        val content = trimmed.substringAfter(":").trim()
                        if (content.isNotEmpty()) summaryLines.add(content)
                    }
                    trimmed.isNotEmpty() -> {
                        summaryLines.add(trimmed)
                    }
                }
            }

            val finalKeyword = keyword.ifBlank { fallbackLabel.trim() }
            val finalSummary = summaryLines.joinToString("\n").ifBlank { rawText.trim() }
            return ObjectVisionAdvice(
                searchKeyword = finalKeyword,
                summary = finalSummary
            )
        }
    }
}

data class ObjectVisionAdvice(
    val searchKeyword: String,
    val summary: String
)
