package com.shelfscout.ui.trending

import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.data.repository.BookRepository
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.ui.discover.DiscoverViewModel.DetailsState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class TrendingPeriod(val label: String, val api: String) {
    Today("Today", "daily"), Week("This week", "weekly"), Month("This month", "monthly")
}

/** A genre or mood shown as a chip; [subjects] are Open Library subject names searched together. */
enum class Taste(val label: String, val group: String, val subjects: List<String>) {
    Fantasy("Fantasy", "Genre", listOf("fantasy")),
    SciFi("Sci-fi", "Genre", listOf("science fiction")),
    Romance("Romance", "Genre", listOf("romance")),
    Mystery("Mystery", "Genre", listOf("mystery", "detective")),
    Thriller("Thriller", "Genre", listOf("thriller", "suspense")),
    Horror("Horror", "Genre", listOf("horror")),
    Historical("Historical", "Genre", listOf("historical fiction")),
    Biography("Biography", "Genre", listOf("biography", "memoir")),
    SelfHelp("Self-help", "Genre", listOf("self-help", "personal development")),
    Classics("Classics", "Genre", listOf("classic literature")),
    Manga("Manga & comics", "Genre", listOf("graphic novels", "manga")),
    FeelGood("Feel-good", "Mood", listOf("humorous", "friendship", "cozy")),
    Heartbreak("Tearjerker", "Mood", listOf("grief", "loss", "tragedy")),
    Dark("Dark & gripping", "Mood", listOf("psychological fiction", "dark fantasy", "noir")),
    Inspiring("Inspiring", "Mood", listOf("courage", "perseverance", "motivation")),
    Adventurous("Adventurous", "Mood", listOf("adventure", "survival", "quest")),
    Mindful("Calm & reflective", "Mood", listOf("philosophy", "mindfulness", "nature")),
    Epic("Epic journeys", "Mood", listOf("epic", "war", "dystopia"))
}

data class TrendingState(
    val taste: Taste? = null,
    val period: TrendingPeriod = TrendingPeriod.Today,
    val books: List<BookDomain> = emptyList(),
    val loading: Boolean = true,
    val error: Boolean = false
)

class TrendingViewModel : ViewModel() {
    private val bookRepository: BookRepository = ServiceLocator.bookRepository()
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()

    private val _state = MutableStateFlow(TrendingState())
    val state: StateFlow<TrendingState> = _state.asStateFlow()
    private var loadJob: Job? = null

    val wishlist: StateFlow<List<com.shelfscout.domain.model.WishlistItem>> =
        wishlistRepository.observeWishlistItems().stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())

    /** Book opened from the list (or picked by "Surprise me"), with its full details once loaded. */
    private val _selected = MutableStateFlow<DetailsState?>(null)
    val selected: StateFlow<DetailsState?> = _selected.asStateFlow()
    private val _surprise = MutableStateFlow(false)
    /** True while the opened book is a random suggestion (the sheet shows a label and a "Another one" action). */
    val isSurprise: StateFlow<Boolean> = _surprise.asStateFlow()
    private val _picking = MutableStateFlow(false)
    val picking: StateFlow<Boolean> = _picking.asStateFlow()
    private var detailsJob: Job? = null
    private var lastPickId: String? = null

    /** Per-taste shelves, loaded lazily as each row scrolls into view. null = loading, empty = nothing / failed. */
    private val _shelves = MutableStateFlow<Map<Taste, List<BookDomain>?>>(emptyMap())
    val shelves: StateFlow<Map<Taste, List<BookDomain>?>> = _shelves.asStateFlow()

    fun loadShelf(taste: Taste) {
        if (_shelves.value.containsKey(taste)) return
        _shelves.value = _shelves.value + (taste to null)
        viewModelScope.launch {
            val books = bookRepository.getByTaste(taste.subjects, 20).getOrNull().orEmpty()
            _shelves.value = _shelves.value + (taste to books)
        }
    }

    fun retryShelf(taste: Taste) { _shelves.value = _shelves.value - taste; loadShelf(taste) }

    init { load() }

    fun load(period: TrendingPeriod = _state.value.period, taste: Taste? = _state.value.taste) {
        loadJob?.cancel()
        val keep = if (period == _state.value.period && taste == _state.value.taste) _state.value.books else emptyList()
        _state.value = TrendingState(taste, period, keep)
        loadJob = viewModelScope.launch {
            val result = if (taste == null) bookRepository.getTrending(period.api, 30) else bookRepository.getByTaste(taste.subjects, 30)
            result.fold(
                onSuccess = { _state.value = TrendingState(taste, period, it, loading = false) },
                onFailure = { _state.value = TrendingState(taste, period, emptyList(), loading = false, error = true) }
            )
        }
    }

    fun selectTaste(taste: Taste?) = load(taste = if (taste == _state.value.taste) null else taste)

    fun open(book: BookDomain, surprise: Boolean = false) {
        detailsJob?.cancel()
        _surprise.value = surprise
        _selected.value = DetailsState(book)
        val id = book.providerId ?: run { _selected.value = DetailsState(book, loading = false, error = "No details available"); return }
        detailsJob = viewModelScope.launch {
            bookRepository.getBookDetails(id).fold(
                onSuccess = { _selected.value = DetailsState(book, loading = false, details = it) },
                onFailure = { _selected.value = DetailsState(book, loading = false, error = "Couldn't load details. Check your connection.") }
            )
        }
    }

    fun close() { detailsJob?.cancel(); _selected.value = null; _surprise.value = false }

    /** Picks a random well-rated book (never the same one twice in a row) and opens it. */
    fun surpriseMe() {
        if (_picking.value) return
        _picking.value = true
        viewModelScope.launch {
            try {
                bookRepository.getRandomBook(lastPickId).onSuccess { lastPickId = it.providerId; open(it, surprise = true) }
            } finally {
                _picking.value = false
            }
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
