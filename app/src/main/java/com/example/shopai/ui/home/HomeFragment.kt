package com.example.shopai.ui.home

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.shopai.R
import com.example.shopai.ShopAiApp
import com.example.shopai.data.remote.dto.CategoryDto
import com.example.shopai.databinding.FragmentHomeBinding
import com.example.shopai.ui.camera.CameraSearchActivity
import com.example.shopai.ui.objectdetect.ObjectDetectionActivity
import com.example.shopai.utils.Resource
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding ?: error("Binding accessed outside view lifecycle")

    private val viewModel: HomeViewModel by viewModels {
        (requireActivity().application as ShopAiApp).viewModelFactory
    }

    private lateinit var adapter: ProductAdapter
    private var renderedCategories: List<CategoryDto> = emptyList()
    private var pendingCameraAction: (() -> Unit)? = null

    private val objectDetectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scannedQuery = result.data
                ?.getStringExtra(ObjectDetectionActivity.EXTRA_OBJECT_QUERY)
                ?.trim()
                .orEmpty()
            if (scannedQuery.isNotEmpty() && _binding != null) {
                binding.etSearch.setText(scannedQuery)
                binding.etSearch.setSelection(scannedQuery.length)
                viewModel.search(scannedQuery)
                Snackbar.make(
                    binding.root,
                    getString(R.string.camera_search_result_format, scannedQuery),
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        }
    }

    private val cameraSearchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data ?: return@registerForActivityResult
            val action = data.getStringExtra(CameraSearchActivity.EXTRA_ACTION)
            if (action == CameraSearchActivity.ACTION_ASK_AI) {
                val scannedText = data
                    .getStringExtra(CameraSearchActivity.EXTRA_SCANNED_TEXT)
                    ?.trim()
                    .orEmpty()
                if (scannedText.isNotEmpty() && isAdded) {
                    val prompt = getString(R.string.camera_hybrid_ai_prompt, scannedText)
                    findNavController().navigate(
                        R.id.aiChatFragment,
                        bundleOf("initialPrompt" to prompt)
                    )
                }
            } else {
                val scannedQuery = data
                    .getStringExtra(CameraSearchActivity.EXTRA_SCANNED_QUERY)
                    ?.trim()
                    .orEmpty()
                if (scannedQuery.isNotEmpty() && _binding != null) {
                    binding.etSearch.setText(scannedQuery)
                    binding.etSearch.setSelection(scannedQuery.length)
                    viewModel.search(scannedQuery)
                    Snackbar.make(
                        binding.root,
                        getString(R.string.camera_search_result_format, scannedQuery),
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingCameraAction
        pendingCameraAction = null
        if (granted) {
            action?.invoke()
        } else if (_binding != null) {
            Snackbar.make(
                binding.root,
                R.string.camera_permission_denied,
                Snackbar.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSearch()
        setupListeners()
        observeState()
    }

    private fun setupRecyclerView() {
        adapter = ProductAdapter { productId ->
            val action = HomeFragmentDirections.actionHomeToDetail(productId)
            findNavController().navigate(action)
        }
        val gridLayoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvProducts.layoutManager = gridLayoutManager
        binding.rvProducts.adapter = adapter
        binding.rvProducts.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0) return
                val totalItemCount = gridLayoutManager.itemCount
                val lastVisible = gridLayoutManager.findLastVisibleItemPosition()
                if (totalItemCount > 0 && lastVisible >= totalItemCount - 4) {
                    viewModel.loadNextPage()
                }
            }
        })
    }

    private fun setupSearch() {
        binding.etSearch.doAfterTextChanged { text ->
            viewModel.search(text?.toString().orEmpty())
        }
    }

    private fun setupListeners() {
        binding.layoutError.btnRetry.setOnClickListener {
            viewModel.retry()
        }
        binding.layoutEmpty.tvEmptyMessage.text = getString(R.string.home_empty)
        binding.swipeRefresh.setColorSchemeResources(R.color.primary, R.color.secondary)
        binding.swipeRefresh.setOnRefreshListener {
            viewModel.retry()
        }
        binding.btnCameraSearch.setOnClickListener {
            showCameraModePicker()
        }
    }

    private fun showCameraModePicker() {
        val options = arrayOf(
            getString(R.string.camera_mode_ocr),
            getString(R.string.camera_mode_object_detection)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.camera_mode_picker_title)
            .setItems(options) { _, which ->
                if (which == 0) {
                    runWithCameraPermission { launchCameraSearch() }
                } else {
                    runWithCameraPermission { launchObjectDetection() }
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun runWithCameraPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pendingCameraAction = action
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchCameraSearch() {
        val intent = Intent(requireContext(), CameraSearchActivity::class.java)
        cameraSearchLauncher.launch(intent)
    }

    private fun launchObjectDetection() {
        val intent = Intent(requireContext(), ObjectDetectionActivity::class.java)
        objectDetectionLauncher.launch(intent)
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.products.collect { state ->
                        when (state) {
                            is Resource.Loading -> {
                                if (!binding.swipeRefresh.isRefreshing) {
                                    binding.pbLoading.isVisible = true
                                    binding.rvProducts.isVisible = false
                                }
                                binding.layoutError.root.isVisible = false
                                binding.layoutEmpty.root.isVisible = false
                            }
                            is Resource.Success -> {
                                binding.swipeRefresh.isRefreshing = false
                                binding.pbLoading.isVisible = false
                                binding.layoutError.root.isVisible = false
                                val items = state.data
                                binding.rvProducts.isVisible = items.isNotEmpty()
                                binding.layoutEmpty.root.isVisible = items.isEmpty()
                                adapter.submitList(items)
                            }
                            is Resource.Error -> {
                                binding.swipeRefresh.isRefreshing = false
                                binding.pbLoading.isVisible = false
                                binding.rvProducts.isVisible = false
                                binding.layoutEmpty.root.isVisible = false
                                binding.layoutError.root.isVisible = true
                                binding.layoutError.tvErrorMessage.text = state.message
                            }
                        }
                    }
                }

                launch {
                    viewModel.isLoadingMore.collect { loadingMore ->
                        binding.pbLoadMore.isVisible = loadingMore
                    }
                }

                launch {
                    viewModel.loadMoreError.collect { errorMessage ->
                        if (!errorMessage.isNullOrBlank()) {
                            Snackbar.make(binding.root, errorMessage, Snackbar.LENGTH_LONG)
                                .setAction(R.string.action_retry) {
                                    viewModel.loadNextPage()
                                }
                                .show()
                            viewModel.clearLoadMoreError()
                        }
                    }
                }

                launch {
                    viewModel.categories.collect { categories ->
                        renderCategoryChips(categories, viewModel.selectedCategory.value)
                    }
                }

                launch {
                    viewModel.selectedCategory.collect { selectedSlug ->
                        if (selectedSlug != null && !binding.etSearch.text.isNullOrEmpty()) {
                            binding.etSearch.setText("")
                        }
                        updateSelectedCategoryChip(selectedSlug)
                    }
                }
            }
        }
    }

    private fun renderCategoryChips(categories: List<CategoryDto>, selectedSlug: String?) {
        val chipGroup = binding.chipGroupCategories
        if (categories == renderedCategories && chipGroup.childCount > 0) {
            updateSelectedCategoryChip(selectedSlug)
            return
        }
        renderedCategories = categories
        chipGroup.setOnCheckedStateChangeListener(null)
        chipGroup.removeAllViews()

        val allChip = createCategoryChip(getString(R.string.category_all), null, selectedSlug == null)
        chipGroup.addView(allChip)

        categories.forEach { category ->
            val isChecked = category.slug == selectedSlug
            chipGroup.addView(createCategoryChip(category.name, category.slug, isChecked))
        }

        attachChipListener()
    }

    private fun updateSelectedCategoryChip(selectedSlug: String?) {
        val chipGroup = binding.chipGroupCategories
        if (chipGroup.childCount == 0) return
        chipGroup.setOnCheckedStateChangeListener(null)
        chipGroup.children.filterIsInstance<Chip>().forEach { chip ->
            val shouldCheck = (chip.tag as? String) == selectedSlug
            if (chip.isChecked != shouldCheck) {
                chip.isChecked = shouldCheck
            }
        }
        attachChipListener()
    }

    private fun attachChipListener() {
        binding.chipGroupCategories.setOnCheckedStateChangeListener { group, checkedIds ->
            val checkedId = checkedIds.firstOrNull() ?: View.NO_ID
            val chip = group.children.firstOrNull { it.id == checkedId } as? Chip
            val slug = chip?.tag as? String
            viewModel.selectCategory(slug)
        }
    }

    private fun createCategoryChip(label: String, slug: String?, checked: Boolean): Chip {
        return Chip(requireContext()).apply {
            id = View.generateViewId()
            text = label
            tag = slug
            isCheckable = true
            isChecked = checked
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        renderedCategories = emptyList()
        _binding = null
    }
}
