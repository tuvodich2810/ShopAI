package com.example.shopai.ui.objectdetect

import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean

/**
 * CameraX ImageAnalysis.Analyzer tích hợp ML Kit Object Detection & Tracking (STREAM_MODE).
 *
 * Quy tắc tài nguyên (Buổi 13 & 14):
 * - Luôn gọi imageProxy.close() trong addOnCompleteListener (cả thành công lẫn thất bại).
 * - Hoán đổi width/height khi rotationDegrees = 90/270 để tạo tọa độ upright chính xác.
 * - Khi người dùng yêu cầu phân tích lai với Gemini (Hướng B), cắt Bitmap theo boundingBox upright,
 *   nén JPEG và recycle() Bitmap tạm ngay lập tức.
 * - Gọi close() từ Activity.onDestroy() để giải phóng detector.
 */
class ObjectAnalyzer(
    private val isPausedProvider: () -> Boolean,
    private val onResult: (objects: List<DetectedObject>, imageWidth: Int, imageHeight: Int) -> Unit,
    private val onHybridCropReady: (base64Jpeg: String, coarseLabel: String) -> Unit,
    private val onHybridCropEmpty: () -> Unit
) : ImageAnalysis.Analyzer {

    private val options = ObjectDetectorOptions.Builder()
        .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
        .enableMultipleObjects()
        .enableClassification()
        .build()

    private val detector = ObjectDetection.getClient(options)
    private val pendingHybridCapture = AtomicBoolean(false)

    fun requestHybridCapture() {
        pendingHybridCapture.set(true)
    }

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val wantCapture = pendingHybridCapture.get()
        if (isPausedProvider() && !wantCapture) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val rotation = imageProxy.imageInfo.rotationDegrees
        val isRotated = rotation == 90 || rotation == 270
        val uprightWidth = if (isRotated) imageProxy.height else imageProxy.width
        val uprightHeight = if (isRotated) imageProxy.width else imageProxy.height

        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

        detector.process(inputImage)
            .addOnSuccessListener { objects ->
                onResult(objects, uprightWidth, uprightHeight)

                if (pendingHybridCapture.compareAndSet(true, false)) {
                    val primary = pickPrimaryObject(objects)
                    if (primary == null) {
                        onHybridCropEmpty()
                    } else {
                        val coarseLabel = primary.labels.maxByOrNull { it.confidence }?.text
                            ?: "Unknown object"
                        val base64 = try {
                            ObjectCropUtils.cropObjectToBase64Jpeg(
                                imageProxy = imageProxy,
                                uprightBoundingBox = primary.boundingBox,
                                rotationDegrees = rotation
                            )
                        } catch (e: Exception) {
                            Log.e(TAG, "Cắt Bitmap vật thể thất bại", e)
                            null
                        }

                        if (!base64.isNullOrBlank()) {
                            onHybridCropReady(base64, coarseLabel)
                        } else {
                            onHybridCropEmpty()
                        }
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Nhận diện vật thể thất bại", e)
                if (pendingHybridCapture.compareAndSet(true, false)) {
                    onHybridCropEmpty()
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun pickPrimaryObject(objects: List<DetectedObject>): DetectedObject? {
        if (objects.isEmpty()) return null
        return objects.maxByOrNull { obj ->
            val confidence = obj.labels.maxByOrNull { it.confidence }?.confidence ?: 0f
            val area = obj.boundingBox.width().toLong() * obj.boundingBox.height().toLong()
            confidence * 1_000_000L + area
        }
    }

    fun close() {
        detector.close()
    }

    companion object {
        private const val TAG = "ObjectAnalyzer"
    }
}
