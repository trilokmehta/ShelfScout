package com.shelfscout.ui.wishlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.data.repository.FoundBookRepository
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.model.WishlistItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WishlistViewModel : ViewModel() {
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()
    private val foundRepository: FoundBookRepository = ServiceLocator.foundBookRepository()

    private val _items = MutableStateFlow<List<WishlistItem>>(emptyList())
    val items: StateFlow<List<WishlistItem>> = _items.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _loading.value = true
            try {
                _items.value = wishlistRepository.getWishlistItems()
            } finally {
                _loading.value = false
            }
        }
    }

    fun updateStatus(item: WishlistItem, status: String) {
        viewModelScope.launch {
            wishlistRepository.updateStatus(item.entryId, status)
            if (status == "found") foundRepository.addFoundRecord(item.bookId, 100f, "manual")
            load()
        }
    }

    fun updateNotes(entryId: Long, notes: String?) {
        viewModelScope.launch {
            wishlistRepository.updateNotes(entryId, notes?.ifBlank { null })
            load()
        }
    }

    fun remove(entryId: Long) {
        viewModelScope.launch {
            wishlistRepository.removeFromWishlist(entryId)
            load()
        }
    }
}
