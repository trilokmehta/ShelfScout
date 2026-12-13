package com.shelfscout.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.di.ServiceLocator
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.domain.model.WishlistItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel : ViewModel() {
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()

    private val _wishlistItems = MutableStateFlow<List<WishlistItem>>(emptyList())
    val wishlistItems: StateFlow<List<WishlistItem>> = _wishlistItems.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _loading.value = true
            try {
                _wishlistItems.value = wishlistRepository.getWishlistItems()
            } finally {
                _loading.value = false
            }
        }
    }

    fun refresh() = load()
}
