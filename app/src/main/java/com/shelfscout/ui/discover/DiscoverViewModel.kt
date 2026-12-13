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
import kotlinx.coroutines.flow.stateIn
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


    private val prefs = ServiceLocator.preferences()
    val history: StateFlow<List<String>> = prefs.searchHistory.stateIn(
        viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList()
    )
    val wishlist: StateFlow<List<com.shelfscout.domain.model.WishlistItem>> =
        wishlistRepository.observeWishlistItems().stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())
    fun removeFromHistory(q: String) { viewModelScope.launch { prefs.removeSearch(q) } }
    fun clearHistory() { viewModelScope.launch { prefs.clearSearchHistory() } }

    /** The book opened from the results list, and its full metadata once loaded. */
    data class DetailsState(
        val book: BookDomain,
        val loading: Boolean = true,
        val details: com.shelfscout.domain.model.BookDetails? = null,
        val error: String? = null
    )

    private val _selected = MutableStateFlow<DetailsState?>(null)
    val selected: StateFlow<DetailsState?> = _selected.asStateFlow()
    private var detailsJob: Job? = null

    fun openDetails(book: BookDomain) {
        detailsJob?.cancel()
        _selected.value = DetailsState(book)
        val id = book.providerId ?: run { _selected.value = DetailsState(book, loading = false, error = "No details available"); return }
        detailsJob = viewModelScope.launch {
            bookRepository.getBookDetails(id).fold(
                onSuccess = { _selected.value = DetailsState(book, loading = false, details = it) },
                onFailure = { _selected.value = DetailsState(book, loading = false, error = "Couldn't load details. Check your connection.") }
            )
        }
    }

    fun closeDetails() { detailsJob?.cancel(); _selected.value = null }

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
                onSuccess = {
                    _uiState.value = DiscoverUiState(query = q, results = it)
                    if (it.isNotEmpty()) prefs.addSearch(q) // remember searches that actually found something
                },
                onFailure = { _uiState.value = DiscoverUiState(query = q, error = it.message ?: "Search failed") }
            )
        }
    }

    /** Saves immediately and can't be cancelled by leaving the screen; the cover downloads afterwards in the background. */
    suspend fun addToWishlist(book: BookDomain): Long = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
        val bookId = bookRepository.saveBook(book)
        val entryId = wishlistRepository.addBookToWishlist(bookId)
        ServiceLocator.appScope.launch {
            bookRepository.cacheCover(book)?.let { bookRepository.updateCoverPath(bookId, it) }
            bookRepository.enrichBook(bookId)
        }
        entryId
    }
}
