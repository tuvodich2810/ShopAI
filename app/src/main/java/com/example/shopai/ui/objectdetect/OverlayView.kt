package com.example.shopai.ui.objectdetect

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.example.shopai.R
import com.google.mlkit.vision.objects.DetectedObject

/**
 * Custom View vẽ khung bao (boundingBox) và nhãn phân loại lên trên PreviewView.
 *
 * Invariant:
 * - boundingBox của ML Kit nằm trong hệ tọa độ ảnh đã xoay đúng chiều (upright).
 * - imageWidth/imageHeight phải là kích thước upright (đã hoán đổi khi rotation = 90/270).
 *
 * Chi phí:
 * - update(): O(k), k <= 5; chỉ gọi invalidate() khi dữ liệu thay đổi.
 * - onDraw(): O(k), không cấp phát đối tượng mới trong vòng lặp nhờ tái sử dụng mappedRect.
 *
 * Thread: chỉ gọi từ Main Thread.
 */
class OverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private data class Box(
        val source: Rect,
        val label: String,
        val color: Int
    )

    private val boxes = ArrayList<Box>()
    private var imageWidth = 0
    private var imageHeight = 0
    private val mappedRect = RectF()
    private val labelRect = RectF()

    private val boxPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        isAntiAlias = true
    }

    private val labelBgPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 36f
        isAntiAlias = true
        isFakeBoldText = true
    }

    private val palette = intArrayOf(
        Color.parseColor("#2563EB"),
        Color.parseColor("#0D9488"),
        Color.parseColor("#F59E0B"),
        Color.parseColor("#8B5CF6"),
        Color.parseColor("#EF4444")
    )

    fun update(objects: List<DetectedObject>, imageWidth: Int, imageHeight: Int) {
        val nextBoxes = ArrayList<Box>(objects.size)
        objects.forEachIndexed { index, obj ->
            val best = obj.labels.maxByOrNull { it.confidence }
            val name = best?.text ?: context.getString(R.string.object_label_unknown)
            val percent = best?.let { (it.confidence * 100f).toInt() } ?: 0
            val trackPrefix = obj.trackingId?.let {
                context.getString(R.string.object_label_tracking, it)
            } ?: ""
            val text = context.getString(R.string.object_label_format, trackPrefix, name, percent)
                .trim()

            nextBoxes += Box(
                source = Rect(obj.boundingBox),
                label = text,
                color = palette[index % palette.size]
            )
        }

        if (this.imageWidth == imageWidth && this.imageHeight == imageHeight && boxes == nextBoxes) {
            return
        }

        this.imageWidth = imageWidth
        this.imageHeight = imageHeight
        boxes.clear()
        boxes.addAll(nextBoxes)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (imageWidth == 0 || imageHeight == 0 || boxes.isEmpty()) return

        // Công thức FILL_CENTER khớp với PreviewView.ScaleType.FILL_CENTER
        val scale = maxOf(width / imageWidth.toFloat(), height / imageHeight.toFloat())
        val dx = (width - imageWidth * scale) / 2f
        val dy = (height - imageHeight * scale) / 2f

        for (box in boxes) {
            mappedRect.set(
                box.source.left * scale + dx,
                box.source.top * scale + dy,
                box.source.right * scale + dx,
                box.source.bottom * scale + dy
            )

            boxPaint.color = box.color
            canvas.drawRoundRect(mappedRect, 14f, 14f, boxPaint)

            val textWidth = textPaint.measureText(box.label)
            val bgHeight = textPaint.textSize + 18f
            val bgTop = (mappedRect.top - bgHeight).coerceAtLeast(0f)

            labelBgPaint.color = box.color
            labelRect.set(
                mappedRect.left,
                bgTop,
                mappedRect.left + textWidth + 20f,
                bgTop + bgHeight
            )
            canvas.drawRoundRect(labelRect, 10f, 10f, labelBgPaint)
            canvas.drawText(box.label, mappedRect.left + 10f, bgTop + textPaint.textSize, textPaint)
        }
    }
}
