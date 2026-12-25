package com.example.shopai.ui.camera

import androidx.lifecycle.ViewModel
import com.example.shopai.data.repository.OcrRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class OcrUiState(
    val recognizedText: String = "",
    val extractedKeyword: String = "",
    val isPaused: Boolean = false,
    val isOneShotMode: Boolean = false,
    val stableProgress: Int = 0
)

class OcrViewModel(
    val ocrRepository: OcrRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OcrUiState())
    val uiState: StateFlow<OcrUiState> = _uiState.asStateFlow()

    private var lastCandidate: String = ""
    private var stableFrameCount: Int = 0

    fun onTextRecognized(rawText: String) {
        val current = _uiState.value
        if (current.isPaused) return

        val normalized = rawText
            .replace(Regex("\\s+"), " ")
            .trim()

        if (normalized.isEmpty()) {
            lastCandidate = ""
            stableFrameCount = 0
            if (current.stableProgress != 0) {
                _uiState.update { it.copy(stableProgress = 0) }
            }
            return
        }

        val keyword = extractKeywordFromOcr(normalized).orEmpty()
        if (keyword.isEmpty()) return

        if (keyword.equals(lastCandidate, ignoreCase = true)) {
            stableFrameCount++
        } else {
            lastCandidate = keyword
            stableFrameCount = 1
        }

        if (stableFrameCount >= STABLE_FRAMES_REQUIRED) {
            val shouldAutoPause = current.isOneShotMode
            _uiState.update {
                it.copy(
                    recognizedText = normalized,
                    extractedKeyword = keyword,
                    isPaused = shouldAutoPause,
                    isOneShotMode = if (shouldAutoPause) false else it.isOneShotMode,
                    stableProgress = STABLE_FRAMES_REQUIRED
                )
            }
        } else {
            _uiState.update { it.copy(stableProgress = stableFrameCount) }
        }
    }

    fun togglePause() {
        val nextPaused = !_uiState.value.isPaused
        if (!nextPaused) {
            lastCandidate = ""
            stableFrameCount = 0
        }
        _uiState.update {
            it.copy(
                isPaused = nextPaused,
                isOneShotMode = false,
                stableProgress = if (nextPaused) it.stableProgress else 0
            )
        }
    }

    fun startOneShotScan() {
        lastCandidate = ""
        stableFrameCount = 0
        _uiState.update {
            it.copy(
                isPaused = false,
                isOneShotMode = true,
                stableProgress = 0
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        ocrRepository.close()
    }

    companion object {
        const val STABLE_FRAMES_REQUIRED = 3
        const val THROTTLE_INTERVAL_MS = 1000L

        fun extractKeywordFromOcr(rawText: String): String? {
            val cleanedWords = rawText
                .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), " ")
                .trim()
                .split(Regex("\\s+"))
                .filter { it.length >= 2 }

            if (cleanedWords.isEmpty()) return null
            return cleanedWords.take(2).joinToString(" ")
        }
    }
}
