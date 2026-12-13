package com.shelfscout.ui.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.data.repository.BookRepository
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.model.BookDomain
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DiscoverUiState(
    val query: String = "",
    val results: List<BookDomain> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

class DiscoverViewModel : ViewModel() {
    private val bookRepository: BookRepository = ServiceLocator.bookRepository()
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    /** Searches after a short pause so typing feels live; [immediate] skips the pause (keyboard search key). */
    fun search(query: String, immediate: Boolean = false) {
        searchJob?.cancel()
        val q = query.trim()
        if (q.length < 2) {
            _uiState.value = DiscoverUiState()
            return
        }
        searchJob = viewModelScope.launch {
            if (!immediate) delay(400)
            _uiState.value = _uiState.value.copy(query = q, isLoading = true, error = null)
            bookRepository.searchOpenLibrary(q).fold(
                onSuccess = { _uiState.value = DiscoverUiState(query = q, results = it) },
                onFailure = { _uiState.value = DiscoverUiState(query = q, error = it.message ?: "Search failed") }
            )
        }
    }

    /** Saves the book and wishlist entry right away; the cover downloads in the background. */
    suspend fun addToWishlist(book: BookDomain): Long {
        val bookId = bookRepository.saveBook(book)
        val entryId = wishlistRepository.addBookToWishlist(bookId)
        ServiceLocator.appScope.launch { bookRepository.enrichBook(bookId) }
        return entryId
    }
}
