package com.example.shopai.ui.objectdetect

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.shopai.R
import com.example.shopai.ShopAiApp
import com.example.shopai.databinding.ActivityObjectDetectionBinding
import com.example.shopai.utils.Resource
import com.google.android.material.snackbar.Snackbar
import com.google.mlkit.vision.objects.DetectedObject
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Màn hình Nhận diện & Khoanh vùng vật thể (Buổi 13 - Phần 5):
 * - Hướng A (On-device): CameraX Preview + ImageAnalysis + ML Kit Object Detection (STREAM_MODE)
 *   vẽ boundingBox + #trackingId + nhãn trực tiếp trên OverlayView.
 * - Hướng B (Lai ML Kit + Gemini): Cắt Bitmap theo boundingBox upright -> nén JPEG -> recycle() ->
 *   gửi Gemini phân loại chi tiết và gợi ý từ khóa tìm sản phẩm tương tự trong ShopAI.
 */
class ObjectDetectionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityObjectDetectionBinding
    private var cameraProvider: ProcessCameraProvider? = null
    private var imageAnalysis: ImageAnalysis? = null

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    @Volatile
    private var isPaused: Boolean = false
    private var isAnalyzingGemini: Boolean = false
    private var currentObjectCount: Int = 0
    private var activeSearchKeyword: String = ""

    private val objectAnalyzer = ObjectAnalyzer(
        isPausedProvider = { isPaused },
        onResult = { objects, imageWidth, imageHeight ->
            renderDetections(objects, imageWidth, imageHeight)
        },
        onHybridCropReady = { base64Jpeg, coarseLabel ->
            analyzeCroppedWithGemini(base64Jpeg, coarseLabel)
        },
        onHybridCropEmpty = {
            setGeminiLoading(false)
            Snackbar.make(binding.root, R.string.object_status_no_objects, Snackbar.LENGTH_SHORT)
                .show()
        }
    )

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCamera()
        } else {
            binding.tvStatusBadge.setText(R.string.object_status_permission_denied)
            Snackbar.make(binding.root, R.string.camera_permission_denied, Snackbar.LENGTH_LONG)
                .show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityObjectDetectionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootObjectDetection) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // Khớp với công thức scale/offset FILL_CENTER trong OverlayView.onDraw()
        binding.previewView.scaleType = PreviewView.ScaleType.FILL_CENTER

        setupListeners()
        checkPermissionAndStartCamera()
    }

    private fun setupListeners() {
        binding.btnClose.setOnClickListener { finish() }

        binding.btnPauseResume.setOnClickListener {
            isPaused = !isPaused
            binding.btnPauseResume.setText(
                if (isPaused) R.string.camera_action_resume else R.string.camera_action_pause
            )
            if (isPaused) {
                binding.tvStatusBadge.setText(R.string.camera_status_paused)
            }
        }

        binding.btnAnalyzeGemini.setOnClickListener {
            if (isAnalyzingGemini || currentObjectCount == 0) return@setOnClickListener
            setGeminiLoading(true)
            objectAnalyzer.requestHybridCapture()
        }

        binding.btnSearchDetected.setOnClickListener {
            val query = activeSearchKeyword.trim()
            if (query.isEmpty()) return@setOnClickListener
            val resultIntent = Intent().putExtra(EXTRA_OBJECT_QUERY, query)
            setResult(RESULT_OK, resultIntent)
            finish()
        }
    }

    private fun checkPermissionAndStartCamera() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                cameraProvider = future.get()
                bindUseCases()
            } catch (e: Exception) {
                Log.e(TAG, "Không lấy được ProcessCameraProvider", e)
                binding.tvStatusBadge.setText(R.string.object_status_camera_error)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindUseCases() {
        val provider = cameraProvider ?: return

        val preview = Preview.Builder().build().also {
            it.surfaceProvider = binding.previewView.surfaceProvider
        }

        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also { it.setAnalyzer(analysisExecutor, objectAnalyzer) }
        imageAnalysis = analysis

        try {
            provider.unbindAll()
            provider.bindToLifecycle(
                this,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                analysis
            )
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Thiết bị không có camera sau", e)
            binding.tvStatusBadge.setText(R.string.object_status_camera_error)
        }
    }

    private fun renderDetections(
        objects: List<DetectedObject>,
        imageWidth: Int,
        imageHeight: Int
    ) {
        currentObjectCount = objects.size
        binding.overlayView.update(objects, imageWidth, imageHeight)

        if (!isPaused) {
            binding.tvStatusBadge.text = if (objects.isEmpty()) {
                getString(R.string.object_status_no_objects)
            } else {
                getString(R.string.object_status_detected_count, objects.size)
            }
        }

        binding.btnAnalyzeGemini.isEnabled = objects.isNotEmpty() && !isAnalyzingGemini

        // Nếu chưa có từ khóa chi tiết từ Gemini, tạm lấy nhãn thô từ ML Kit On-device
        if (!isAnalyzingGemini && activeSearchKeyword.isBlank()) {
            val bestLabel = objects.firstNotNullOfOrNull { obj ->
                obj.labels.maxByOrNull { it.confidence }?.text
            }.orEmpty()
            if (bestLabel.isNotBlank()) {
                activeSearchKeyword = bestLabel
                binding.btnSearchDetected.isEnabled = true
            }
        }
    }

    private fun analyzeCroppedWithGemini(base64Jpeg: String, coarseLabel: String) {
        val aiRepository = (application as ShopAiApp).aiRepository
        lifecycleScope.launch {
            when (val result = aiRepository.analyzeCroppedObject(base64Jpeg, coarseLabel)) {
                is Resource.Success -> {
                    val advice = result.data
                    activeSearchKeyword = advice.searchKeyword
                    binding.tvAnalysisResult.text = getString(
                        R.string.object_gemini_result_format,
                        advice.searchKeyword,
                        advice.summary
                    )
                    binding.btnSearchDetected.isEnabled = activeSearchKeyword.isNotBlank()
                }
                is Resource.Error -> {
                    binding.tvAnalysisResult.text = result.message
                    Snackbar.make(binding.root, result.message, Snackbar.LENGTH_LONG).show()
                }
                is Resource.Loading -> Unit
            }
            setGeminiLoading(false)
        }
    }

    private fun setGeminiLoading(loading: Boolean) {
        isAnalyzingGemini = loading
        binding.pbAnalyzing.isVisible = loading
        binding.btnAnalyzeGemini.isEnabled = !loading && currentObjectCount > 0
        if (loading) {
            binding.tvAnalysisResult.setText(R.string.object_analyzing_gemini)
        }
    }

    override fun onDestroy() {
        imageAnalysis?.clearAnalyzer()
        cameraProvider?.unbindAll()
        objectAnalyzer.close()
        analysisExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ObjectDetectionActivity"
        const val EXTRA_OBJECT_QUERY = "extra_object_query"
    }
}
