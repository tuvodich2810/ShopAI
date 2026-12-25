package com.example.shopai.data.repository

import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * On-device OCR repository using bundled ML Kit Text Recognition v2.
 * Runs 100% offline with low latency; call [close] when the owning ViewModel is cleared.
 */
class OcrRepository {

    private var recognizer: TextRecognizer? = null

    private fun getOrCreateRecognizer(): TextRecognizer {
        return recognizer ?: TextRecognition
            .getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .also { recognizer = it }
    }

    fun processImage(
        inputImage: InputImage,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit,
        onComplete: () -> Unit
    ) {
        getOrCreateRecognizer().process(inputImage)
            .addOnSuccessListener { visionText ->
                onSuccess(visionText.text)
            }
            .addOnFailureListener { exception ->
                onFailure(exception)
            }
            .addOnCompleteListener {
                onComplete()
            }
    }

    fun close() {
        recognizer?.close()
        recognizer = null
    }
}
