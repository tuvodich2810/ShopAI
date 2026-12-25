package com.example.shopai.ui.cart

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
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.shopai.R
import com.example.shopai.ShopAiApp
import com.example.shopai.databinding.FragmentCartBinding
import com.example.shopai.utils.toPriceText
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

class CartFragment : Fragment() {

    private var _binding: FragmentCartBinding? = null
    private val binding get() = _binding ?: error("Binding accessed outside view lifecycle")

    private val viewModel: CartViewModel by viewModels {
        (requireActivity().application as ShopAiApp).viewModelFactory
    }

    private lateinit var cartAdapter: CartAdapter
    private lateinit var favoriteAdapter: FavoriteAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCartBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupAdapters()
        setupTabsAndListeners()
        observeState()
    }

    private fun setupAdapters() {
        cartAdapter = CartAdapter(
            onIncrease = viewModel::increase,
            onDecrease = viewModel::decrease,
            onRemove = viewModel::remove,
            onItemClick = ::navigateToDetail
        )
        favoriteAdapter = FavoriteAdapter(
            onMoveToCart = { favorite ->
                viewModel.moveFavoriteToCart(favorite)
                Snackbar.make(binding.root, R.string.detail_added_to_cart, Snackbar.LENGTH_SHORT).show()
            },
            onRemoveFavorite = viewModel::removeFavorite,
            onItemClick = ::navigateToDetail
        )
        binding.rvItems.layoutManager = LinearLayoutManager(requireContext())
        binding.rvItems.adapter = cartAdapter
    }

    private fun setupTabsAndListeners() {
        binding.tabLayout.getTabAt(viewModel.selectedTabIndex)?.select()
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                viewModel.selectedTabIndex = tab?.position ?: TAB_CART
                renderCurrentTab()
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        binding.btnClearCart.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.cart_clear_confirm_title)
                .setMessage(R.string.cart_clear_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm) { _, _ ->
                    viewModel.clearCart()
                }
                .show()
        }

        binding.btnCheckout.setOnClickListener {
            val totalText = viewModel.totalPrice.value.toPriceText()
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.cart_checkout_confirm_title)
                .setMessage(getString(R.string.cart_checkout_confirm_message, totalText))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm) { _, _ ->
                    viewModel.clearCart()
                    val successMsg = getString(R.string.cart_checkout_success_message, totalText)
                    Snackbar.make(binding.root, successMsg, Snackbar.LENGTH_LONG).show()
                }
                .show()
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.cartItems.collect { items ->
                        cartAdapter.submitList(items)
                        if (viewModel.selectedTabIndex == TAB_CART) {
                            renderCurrentTab()
                        }
                    }
                }

                launch {
                    viewModel.favorites.collect { items ->
                        favoriteAdapter.submitList(items)
                        if (viewModel.selectedTabIndex == TAB_FAVORITES) {
                            renderCurrentTab()
                        }
                    }
                }

                launch {
                    viewModel.totalPrice.collect { total ->
                        binding.tvTotalValue.text = total.toPriceText()
                    }
                }
            }
        }
    }

    private fun renderCurrentTab() {
        if (viewModel.selectedTabIndex == TAB_CART) {
            val items = viewModel.cartItems.value
            binding.rvItems.adapter = cartAdapter
            binding.rvItems.isVisible = items.isNotEmpty()
            binding.layoutEmpty.root.isVisible = items.isEmpty()
            binding.layoutEmpty.tvEmptyMessage.text = getString(R.string.cart_empty)
            binding.bottomSummaryBar.isVisible = items.isNotEmpty()
            binding.btnClearCart.isVisible = items.isNotEmpty()
        } else {
            val items = viewModel.favorites.value
            binding.rvItems.adapter = favoriteAdapter
            binding.rvItems.isVisible = items.isNotEmpty()
            binding.layoutEmpty.root.isVisible = items.isEmpty()
            binding.layoutEmpty.tvEmptyMessage.text = getString(R.string.favorites_empty)
            binding.bottomSummaryBar.isVisible = false
            binding.btnClearCart.isVisible = false
        }
    }

    private fun navigateToDetail(productId: Int) {
        val action = CartFragmentDirections.actionCartToDetail(productId)
        findNavController().navigate(action)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val TAB_CART = 0
        const val TAB_FAVORITES = 1
    }
}
