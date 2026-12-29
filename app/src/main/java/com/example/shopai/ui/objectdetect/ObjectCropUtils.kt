package com.example.shopai.ui.objectdetect

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.util.Base64
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CropBounds(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)

/**
 * Tiện ích cắt Bitmap theo boundingBox trong hệ tọa độ upright (Hướng B - lai ML Kit + Gemini).
 * Đảm bảo nén JPEG và gọi recycle() cho mọi Bitmap tạm trong khối finally để tránh rò rỉ bộ nhớ.
 */
object ObjectCropUtils {

    private const val MAX_CROP_DIMENSION = 640
    private const val JPEG_QUALITY = 80

    fun cropObjectToBase64Jpeg(
        imageProxy: ImageProxy,
        uprightBoundingBox: Rect,
        rotationDegrees: Int
    ): String? {
        var rawBitmap: Bitmap? = null
        var uprightBitmap: Bitmap? = null
        var croppedBitmap: Bitmap? = null
        var scaledBitmap: Bitmap? = null

        return try {
            rawBitmap = imageProxy.toBitmap()
            uprightBitmap = if (rotationDegrees % 360 != 0) {
                val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                Bitmap.createBitmap(
                    rawBitmap,
                    0,
                    0,
                    rawBitmap.width,
                    rawBitmap.height,
                    matrix,
                    true
                )
            } else {
                rawBitmap
            }

            val bounds = clampCropRect(
                left = uprightBoundingBox.left,
                top = uprightBoundingBox.top,
                right = uprightBoundingBox.right,
                bottom = uprightBoundingBox.bottom,
                imageWidth = uprightBitmap.width,
                imageHeight = uprightBitmap.height
            ) ?: return null

            croppedBitmap = Bitmap.createBitmap(
                uprightBitmap,
                bounds.left,
                bounds.top,
                bounds.width,
                bounds.height
            )

            val maxSide = max(croppedBitmap.width, croppedBitmap.height)
            val targetBitmap = if (maxSide > MAX_CROP_DIMENSION) {
                val ratio = MAX_CROP_DIMENSION.toFloat() / maxSide
                val targetW = max(1, (croppedBitmap.width * ratio).roundToInt())
                val targetH = max(1, (croppedBitmap.height * ratio).roundToInt())
                scaledBitmap = Bitmap.createScaledBitmap(croppedBitmap, targetW, targetH, true)
                scaledBitmap
            } else {
                croppedBitmap
            }

            val out = ByteArrayOutputStream()
            targetBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } finally {
            if (scaledBitmap != null && scaledBitmap !== croppedBitmap && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
            if (croppedBitmap != null && croppedBitmap !== uprightBitmap && !croppedBitmap.isRecycled) {
                croppedBitmap.recycle()
            }
            if (uprightBitmap != null && uprightBitmap !== rawBitmap && !uprightBitmap.isRecycled) {
                uprightBitmap.recycle()
            }
            if (rawBitmap != null && !rawBitmap.isRecycled) {
                rawBitmap.recycle()
            }
        }
    }

    /**
     * Thuật toán thuần cắt gọn boundingBox vào giới hạn ảnh upright (dễ kiểm thử bằng Unit Test).
     */
    fun clampCropRect(
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        imageWidth: Int,
        imageHeight: Int
    ): CropBounds? {
        if (imageWidth <= 0 || imageHeight <= 0) return null
        val safeLeft = left.coerceIn(0, imageWidth - 1)
        val safeTop = top.coerceIn(0, imageHeight - 1)
        val safeRight = min(imageWidth, max(safeLeft + 1, right))
        val safeBottom = min(imageHeight, max(safeTop + 1, bottom))
        val width = safeRight - safeLeft
        val height = safeBottom - safeTop
        if (width <= 0 || height <= 0) return null
        return CropBounds(safeLeft, safeTop, width, height)
    }
}
