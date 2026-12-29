package com.example.shopai.ui.camera

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Size
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.shopai.R
import com.example.shopai.ShopAiApp
import com.example.shopai.databinding.ActivityCameraSearchBinding
import com.example.shopai.utils.Constants
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Real-time On-device ML Kit OCR Scanner (Lab 9 MVVM + Hybrid AI).
 * Pipeline: CameraX (Preview + ImageAnalysis) -> OcrAnalyzer -> OcrRepository -> OcrViewModel -> UI.
 */
class CameraSearchActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCameraSearchBinding
    private lateinit var cameraExecutor: ExecutorService

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageAnalysis: ImageAnalysis? = null

    private val viewModel: OcrViewModel by viewModels {
        (application as ShopAiApp).viewModelFactory
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityCameraSearchBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootCameraSearch) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        cameraExecutor = Executors.newSingleThreadExecutor()

        setupListeners()
        observeUiState()
        startCamera()
    }

    private fun setupListeners() {
        binding.btnClose.setOnClickListener { finish() }

        binding.btnPauseResume.setOnClickListener {
            viewModel.togglePause()
        }

        binding.btnOneShot.setOnClickListener {
            viewModel.startOneShotScan()
            Snackbar.make(binding.root, R.string.camera_oneshot_started, Snackbar.LENGTH_SHORT)
                .show()
        }

        binding.btnSearchProduct.setOnClickListener {
            val keyword = viewModel.uiState.value.extractedKeyword
            if (keyword.isBlank()) return@setOnClickListener
            val resultIntent = Intent().apply {
                putExtra(EXTRA_ACTION, ACTION_SEARCH)
                putExtra(EXTRA_SCANNED_QUERY, keyword)
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        }

        binding.btnAskAi.setOnClickListener {
            val text = viewModel.uiState.value.recognizedText
            if (text.isBlank()) return@setOnClickListener
            val resultIntent = Intent().apply {
                putExtra(EXTRA_ACTION, ACTION_ASK_AI)
                putExtra(EXTRA_SCANNED_TEXT, text)
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        }
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    val statusText = when {
                        state.isPaused -> getString(R.string.camera_status_paused)
                        state.isOneShotMode -> getString(
                            R.string.camera_status_oneshot,
                            state.stableProgress,
                            OcrViewModel.STABLE_FRAMES_REQUIRED
                        )
                        else -> getString(
                            R.string.camera_status_scanning,
                            state.stableProgress,
                            OcrViewModel.STABLE_FRAMES_REQUIRED
                        )
                    }
                    binding.tvStatusBadge.text = statusText

                    binding.btnPauseResume.setText(
                        if (state.isPaused) R.string.camera_action_resume
                        else R.string.camera_action_pause
                    )

                    val hasResult = state.extractedKeyword.isNotBlank()
                    binding.tvRecognizedText.text = if (hasResult) {
                        getString(
                            R.string.camera_result_preview_format,
                            state.extractedKeyword,
                            state.recognizedText.take(120)
                        )
                    } else {
                        getString(R.string.camera_search_hint)
                    }
                    binding.btnSearchProduct.isEnabled = hasResult
                    binding.btnAskAi.isEnabled = hasResult
                }
            }
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                val provider = cameraProviderFuture.get()
                cameraProvider = provider

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = binding.previewView.surfaceProvider
                }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1920, 1080),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(
                            cameraExecutor,
                            OcrAnalyzer(
                                ocrRepository = viewModel.ocrRepository,
                                isPausedProvider = { viewModel.uiState.value.isPaused },
                                onTextResult = { text -> viewModel.onTextRecognized(text) },
                                onError = { e ->
                                    Log.e(Constants.LOG_TAG, "ML Kit OCR failed: ${e.message}")
                                }
                            )
                        )
                    }
                imageAnalysis = analysis

                provider.unbindAll()
                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            } catch (e: Exception) {
                Log.e(Constants.LOG_TAG, "CameraSearchActivity.startCamera failed: ${e.message}")
                Snackbar.make(binding.root, R.string.camera_search_init_error, Snackbar.LENGTH_LONG)
                    .show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        // Strict Lab 9 teardown order to avoid RejectedExecutionException & memory leaks
        imageAnalysis?.clearAnalyzer()
        cameraProvider?.unbindAll()
        cameraExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ACTION = "extra_action"
        const val EXTRA_SCANNED_QUERY = "extra_scanned_query"
        const val EXTRA_SCANNED_TEXT = "extra_scanned_text"
        const val ACTION_SEARCH = "action_search"
        const val ACTION_ASK_AI = "action_ask_ai"
    }
}
