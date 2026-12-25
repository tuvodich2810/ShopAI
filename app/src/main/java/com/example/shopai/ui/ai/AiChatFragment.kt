package com.example.shopai.ui.ai

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.shopai.R
import com.example.shopai.ShopAiApp
import com.example.shopai.databinding.FragmentAiChatBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class AiChatFragment : Fragment() {

    private var _binding: FragmentAiChatBinding? = null
    private val binding get() = _binding ?: error("Binding accessed outside view lifecycle")

    private val viewModel: AiViewModel by viewModels {
        (requireActivity().application as ShopAiApp).viewModelFactory
    }

    private val adapter = ChatAdapter()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAiChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupViews()
        setupListeners()
        observeState()
        consumeInitialPromptIfPresent()
    }

    private fun consumeInitialPromptIfPresent() {
        val prompt = arguments?.getString("initialPrompt")?.trim().orEmpty()
        if (prompt.isNotEmpty()) {
            arguments?.remove("initialPrompt")
            viewModel.send(prompt)
        }
    }

    private fun setupViews() {
        val layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        binding.rvMessages.layoutManager = layoutManager
        binding.rvMessages.adapter = adapter
        binding.layoutEmpty.tvEmptyMessage.text = getString(R.string.ai_empty)
    }

    private fun setupListeners() {
        binding.btnSend.setOnClickListener {
            val text = binding.etQuestion.text?.toString().orEmpty()
            if (text.isNotBlank()) {
                viewModel.send(text)
                binding.etQuestion.setText("")
            }
        }

        binding.chipSuggestion1.setOnClickListener {
            viewModel.send(binding.chipSuggestion1.text.toString())
        }
        binding.chipSuggestion2.setOnClickListener {
            viewModel.send(binding.chipSuggestion2.text.toString())
        }
        binding.chipSuggestion3.setOnClickListener {
            viewModel.send(binding.chipSuggestion3.text.toString())
        }

        binding.btnClearHistory.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.ai_clear_confirm_title)
                .setMessage(R.string.ai_clear_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm) { _, _ ->
                    viewModel.clearHistory()
                }
                .show()
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.messages.collect { list ->
                        binding.layoutEmpty.root.isVisible = list.isEmpty()
                        binding.rvMessages.isVisible = list.isNotEmpty()
                        binding.btnClearHistory.isVisible = list.isNotEmpty()
                        adapter.submitList(list) {
                            if (list.isNotEmpty()) {
                                binding.rvMessages.scrollToPosition(list.size - 1)
                            }
                        }
                    }
                }

                launch {
                    viewModel.sending.collect { isSending ->
                        binding.tvTyping.isVisible = isSending
                        binding.btnSend.isEnabled = !isSending
                    }
                }

                launch {
                    viewModel.error.collect { errorMessage ->
                        if (!errorMessage.isNullOrBlank()) {
                            Snackbar.make(binding.root, errorMessage, Snackbar.LENGTH_LONG)
                                .setAction(R.string.ai_retry_send) {
                                    viewModel.retryLast()
                                }
                                .show()
                            viewModel.clearError()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
