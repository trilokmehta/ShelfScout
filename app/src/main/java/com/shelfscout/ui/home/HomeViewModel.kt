package com.shelfscout.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.di.ServiceLocator
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.domain.freebooks.ReadingProgressItem
import com.shelfscout.domain.model.ShelfItem
import com.shelfscout.domain.model.WishlistItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel : ViewModel() {
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()

    /** Live: updates by itself when books are added or their covers finish downloading. */
    val wishlistItems: StateFlow<List<WishlistItem>> =
        wishlistRepository.observeWishlistItems().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Live list of owned books for the My Shelf card. */
    val shelfItems: StateFlow<List<ShelfItem>> =
        ServiceLocator.shelfRepository().observeShelf().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The free book read most recently, for the Continue reading card. */
    val continueReading: StateFlow<ReadingProgressItem?> =
        ServiceLocator.readingProgressRepository().observeLatest().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun load() {}
    fun refresh() {}
}
