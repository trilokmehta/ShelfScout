package com.shelfscout.ui.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.data.repository.BookRepository
import com.shelfscout.data.repository.FoundBookRepository
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.data.remote.OpenLibraryApi
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.search.Suggestion
import com.shelfscout.domain.search.SuggestionMerger
import com.shelfscout.domain.search.SuggestionSource
import com.shelfscout.recognition.text.TextNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Pause after the last keystroke before asking Open Library for suggestions. */
private const val SUGGESTION_DEBOUNCE_MS = 300L

/** Give up on the Open Library suggestion request after this long; on-device suggestions are already shown. */
private const val SUGGESTION_TIMEOUT_MS = 4_000L

/** How many Open Library documents to ask for when suggesting. */
private const val SUGGESTION_FETCH_LIMIT = 5

data class DiscoverUiState(
    val query: String = "",
    val results: List<BookDomain> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    /** A corrected spelling, offered when a search finds nothing. */
    val didYouMean: String? = null
)

/** Dropdown rows under the search box. Kept apart from [DiscoverUiState] so typing never waits on them. */
data class SuggestionsUiState(
    val query: String = "",
    val items: List<Suggestion> = emptyList()
)

class DiscoverViewModel : ViewModel() {
    private val bookRepository: BookRepository = ServiceLocator.bookRepository()
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()
    private val foundBookRepository: FoundBookRepository = ServiceLocator.foundBookRepository()
    private val openLibrary: OpenLibraryApi = ServiceLocator.openLibraryApi()

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null


    private val prefs = ServiceLocator.preferences()
    val history: StateFlow<List<String>> = prefs.searchHistory.stateIn(
        viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList()
    )
    val wishlist: StateFlow<List<com.shelfscout.domain.model.WishlistItem>> =
        wishlistRepository.observeWishlistItems().stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())

    /** Books marked as found, kept up to date from the database. */
    private val foundBooks: StateFlow<List<BookDomain>> = foundBookRepository.getFoundBooks()
        .map { found ->
            val ids = found.map { it.bookId }.toSet()
            if (ids.isEmpty()) emptyList() else bookRepository.getAllBooks().filter { it.id in ids }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _suggestions = MutableStateFlow(SuggestionsUiState())
    val suggestions: StateFlow<SuggestionsUiState> = _suggestions.asStateFlow()
    private var suggestJob: Job? = null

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
                    _uiState.value = DiscoverUiState(
                        query = q,
                        results = it,
                        didYouMean = if (it.isEmpty()) SuggestionMerger.didYouMean(q, localSuggestions().map { s -> s.text }) else null
                    )
                    if (it.isNotEmpty()) prefs.addSearch(q) // remember searches that actually found something
                },
                onFailure = { _uiState.value = DiscoverUiState(query = q, error = it.message ?: "Search failed") }
            )
        }
    }

    /**
     * Dropdown suggestions for the text being typed. On-device matches appear at once; Open Library matches
     * follow after a short pause. A newer call cancels the pending request, so a slow answer never replaces a newer one.
     */
    fun suggest(query: String) {
        suggestJob?.cancel()
        val q = query.trim()
        if (q.length < SuggestionMerger.MinQueryLength) {
            _suggestions.value = SuggestionsUiState()
            return
        }
        val local = localSuggestions()
        _suggestions.value = SuggestionsUiState(query = q, items = SuggestionMerger.merge(q, local, emptyList()))
        suggestJob = viewModelScope.launch {
            delay(SUGGESTION_DEBOUNCE_MS)
            val online = fetchOnlineSuggestions(q)
            _suggestions.value = SuggestionsUiState(query = q, items = SuggestionMerger.merge(q, local, online))
        }
    }

    /** Drops the dropdown and any pending Open Library request (after a suggestion is picked or the field is cleared). */
    fun clearSuggestions() {
        suggestJob?.cancel()
        _suggestions.value = SuggestionsUiState()
    }

    /** Removes a row from the dropdown; history entries are also forgotten, as on the history list. */
    fun removeSuggestion(suggestion: Suggestion) {
        if (suggestion.source == SuggestionSource.History) removeFromHistory(suggestion.text)
        _suggestions.value = _suggestions.value.copy(items = _suggestions.value.items.filterNot { it == suggestion })
    }

    /** Past searches, wishlist and found titles and authors. Reads state that is already in memory. */
    private fun localSuggestions(): List<Suggestion> =
        history.value.map { Suggestion(it, SuggestionSource.History) } +
            wishlist.value.flatMap { w ->
                listOf(Suggestion(w.title, SuggestionSource.Wishlist)) + w.authors.map { Suggestion(it, SuggestionSource.Wishlist) }
            } +
            foundBooks.value.flatMap { b ->
                listOf(Suggestion(b.title, SuggestionSource.Found)) + b.authors.map { Suggestion(it, SuggestionSource.Found) }
            }

    /** Titles, and author names that match the query, from a small Open Library search. Empty on any failure. */
    private suspend fun fetchOnlineSuggestions(q: String): List<Suggestion> {
        val docs = try {
            withTimeoutOrNull(SUGGESTION_TIMEOUT_MS) {
                openLibrary.search(q, limit = SUGGESTION_FETCH_LIMIT, fields = "title,author_name").docs
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (docs == null) return emptyList()

        val needle = TextNormalizer.normalize(q)
        val titles = docs.mapNotNull { it.title?.takeIf { t -> t.isNotBlank() } }
        val authors = docs.flatMap { it.authorName }.distinct()
            .filter { TextNormalizer.normalize(it).contains(needle) }
        return (titles + authors).map { Suggestion(it, SuggestionSource.Online) }
    }

    private val shelfRepository = ServiceLocator.shelfRepository()

    /** Books the user owns, live. Used to show "On your shelf" in the details sheet. */
    val shelf: StateFlow<List<com.shelfscout.domain.model.ShelfItem>> =
        shelfRepository.observeShelf().stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())

    /** Saves the book, adds it to the shelf, and caches its cover in the background. */
    suspend fun addToShelf(book: BookDomain): Long = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
        val bookId = bookRepository.saveBook(book)
        val entryId = shelfRepository.addToShelf(bookId)
        ServiceLocator.appScope.launch {
            bookRepository.cacheCover(book)?.let { bookRepository.updateCoverPath(bookId, it) }
            bookRepository.enrichBook(bookId)
        }
        entryId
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
