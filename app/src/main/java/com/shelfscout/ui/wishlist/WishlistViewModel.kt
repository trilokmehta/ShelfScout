package com.shelfscout.ui.wishlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.data.repository.FoundBookRepository
import com.shelfscout.data.repository.ShelfRepository
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.model.WishlistItem
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WishlistViewModel : ViewModel() {
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()
    private val foundRepository: FoundBookRepository = ServiceLocator.foundBookRepository()
    private val shelfRepository: ShelfRepository = ServiceLocator.shelfRepository()

    /** Live: updates by itself when books are added, edited, or their covers finish downloading. */
    val items: StateFlow<List<WishlistItem>> =
        wishlistRepository.observeWishlistItems().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun load() {}

    init {
        // Books marked purchased before the shelf sync existed were never added to the shelf; add them now.
        // addToShelf is a no-op for books already on the shelf, so this is safe to repeat.
        viewModelScope.launch {
            wishlistRepository.observeWishlistItems().first()
                .filter { it.status == "purchased" }
                .forEach { shelfRepository.addToShelf(it.bookId) }
        }
    }

    fun updateStatus(item: WishlistItem, status: String) {
        if (status == "purchased") {
            markBought(item)
            return
        }
        viewModelScope.launch {
            wishlistRepository.updateStatus(item.entryId, status)
            if (status == "found") foundRepository.addFoundRecord(item.bookId, 100f, "manual")
        }
    }

    /** "I bought it": marks the wishlist entry purchased, updates any found record, and puts the book on the shelf. */
    fun markBought(item: WishlistItem) {
        viewModelScope.launch {
            wishlistRepository.updateStatus(item.entryId, "purchased")
            foundRepository.getFoundRecords()
                .filter { it.bookId == item.bookId && it.purchaseStatus != "purchased" }
                .forEach { foundRepository.updatePurchaseStatus(it.id, "purchased") }
            shelfRepository.addToShelf(item.bookId)
        }
    }

    fun updateNotes(entryId: Long, notes: String?) {
        viewModelScope.launch {
            wishlistRepository.updateNotes(entryId, notes?.ifBlank { null })
        }
    }

    fun remove(entryId: Long) {
        viewModelScope.launch {
            wishlistRepository.removeFromWishlist(entryId)
        }
    }
}
