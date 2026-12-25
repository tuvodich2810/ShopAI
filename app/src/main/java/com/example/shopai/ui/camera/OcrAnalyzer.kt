package com.example.shopai.ui.camera

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.shopai.data.repository.OcrRepository
import com.google.mlkit.vision.common.InputImage

/**
 * CameraX ImageAnalysis.Analyzer for real-time on-device OCR.
 * - Immediately closes [ImageProxy] on pause, throttle skip, null image, and completion.
 * - Passes exact [imageProxy.imageInfo.rotationDegrees] to ML Kit.
 */
class OcrAnalyzer(
    private val ocrRepository: OcrRepository,
    private val isPausedProvider: () -> Boolean,
    private val throttleIntervalMs: Long = OcrViewModel.THROTTLE_INTERVAL_MS,
    private val onTextResult: (String) -> Unit,
    private val onError: (Exception) -> Unit
) : ImageAnalysis.Analyzer {

    @Volatile
    private var lastAnalyzedTimestamp: Long = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isPausedProvider()) {
            imageProxy.close()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastAnalyzedTimestamp < throttleIntervalMs) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        lastAnalyzedTimestamp = now
        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees
        )

        ocrRepository.processImage(
            inputImage = inputImage,
            onSuccess = onTextResult,
            onFailure = onError,
            onComplete = { imageProxy.close() }
        )
    }
}
