package com.example.shopai

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.shopai.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.navHostFragment) as? NavHostFragment ?: return
        val navController = navHostFragment.navController

        binding.bottomNavigation.setupWithNavController(navController)

        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.bottomNavigation.isVisible = destination.id != R.id.detailFragment
        }

        observeCartBadge()
    }

    private fun observeCartBadge() {
        val cartRepository = (application as ShopAiApp).cartRepository
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                cartRepository.observeCart().collect { items ->
                    val totalCount = items.sumOf { it.quantity }
                    if (totalCount > 0) {
                        val badge = binding.bottomNavigation.getOrCreateBadge(R.id.cartFragment)
                        badge.isVisible = true
                        badge.number = totalCount
                    } else {
                        binding.bottomNavigation.removeBadge(R.id.cartFragment)
                    }
                }
            }
        }
    }
}
