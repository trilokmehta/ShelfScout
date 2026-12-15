package com.shelfscout.ui.trending

import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.data.repository.AuthorProfile
import com.shelfscout.data.repository.AuthorRepository
import com.shelfscout.data.repository.BookRepository
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.trending.AuthorRank
import com.shelfscout.domain.trending.AuthorRanker
import com.shelfscout.domain.trending.TasteSuggester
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

/** The two views of the Trending tab. */
enum class TrendingTab { Books, Authors }

/** Authors view: [Trending] ranks the period's trending books by author, [Best] ranks rated books by author score. */
enum class AuthorView(val label: String) { Trending("Trending now"), Best("Best rated") }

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
    private val authorRepository: AuthorRepository = ServiceLocator.authorRepository()
    private val preferences = ServiceLocator.preferences()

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

    // ---- Authors view (Books | Authors toggle). Books state above is unchanged by these. ----

    /** Which tab of the Trending screen is showing. */
    private val _tab = MutableStateFlow(TrendingTab.Books)
    val tab: StateFlow<TrendingTab> = _tab.asStateFlow()

    data class AuthorsState(
        val view: AuthorView = AuthorView.Trending,
        val period: TrendingPeriod = TrendingPeriod.Today,
        val taste: Taste? = null,
        val authors: List<AuthorRank> = emptyList(),
        val loading: Boolean = true,
        val error: Boolean = false
    )

    private val _authors = MutableStateFlow(AuthorsState())
    val authors: StateFlow<AuthorsState> = _authors.asStateFlow()
    private var authorsJob: Job? = null
    /** Ranked lists per view, period and taste, kept for the life of this ViewModel (the app session). */
    private val authorCache = HashMap<String, List<AuthorRank>>()

    /** Author page shown over the Authors view; null when no author is open. */
    data class AuthorPageState(
        val key: String,
        val name: String,
        val bio: String? = null,
        val books: List<BookDomain> = emptyList(),
        val loading: Boolean = true,
        val error: Boolean = false
    )

    private val _authorPage = MutableStateFlow<AuthorPageState?>(null)
    val authorPage: StateFlow<AuthorPageState?> = _authorPage.asStateFlow()
    private var authorPageJob: Job? = null

    fun selectTab(tab: TrendingTab) {
        _tab.value = tab
        if (tab == TrendingTab.Authors) loadAuthors()
    }

    fun setAuthorView(view: AuthorView) {
        if (view == _authors.value.view) return
        _authors.value = _authors.value.copy(view = view)
        loadAuthors()
    }

    fun setAuthorPeriod(period: TrendingPeriod) {
        if (period == _authors.value.period) return
        _authors.value = _authors.value.copy(period = period)
        loadAuthors()
    }

    /** Genre or mood filter for the author lists; tapping the selected chip clears it. */
    fun selectAuthorTaste(taste: Taste?) {
        val next = if (taste == _authors.value.taste) null else taste
        _authors.value = _authors.value.copy(taste = next)
        loadAuthors()
    }

    fun retryAuthors() {
        authorCache.remove(authorsCacheKey(_authors.value))
        loadAuthors()
    }

    private fun authorsCacheKey(s: AuthorsState) = "${s.view}:${s.period}:${s.taste?.name}"

    private fun loadAuthors() {
        val current = _authors.value
        val key = authorsCacheKey(current)
        authorsJob?.cancel()
        authorCache[key]?.let { cached ->
            _authors.value = current.copy(authors = cached, loading = false, error = false)
            return
        }
        _authors.value = current.copy(authors = emptyList(), loading = true, error = false)
        authorsJob = viewModelScope.launch {
            val result: Result<List<AuthorRank>> = when (current.view) {
                // Without a genre this is the same trending list the Books view shows.
                // With a genre it is the genre's rated pool, like the Books view's genre results.
                AuthorView.Trending -> if (current.taste == null) {
                    authorRepository.trendingWorks(current.period.api, 30).map { AuthorRanker.trending(it) }
                } else {
                    authorRepository.ratedWorks(current.taste.subjects, minRatingCount = 10).map { AuthorRanker.trending(it) }
                }
                AuthorView.Best -> authorRepository.ratedWorks(
                    subjects = current.taste?.subjects.orEmpty(),
                    minRatingCount = AuthorRanker.MIN_RATING_COUNT
                ).map { AuthorRanker.bestRated(it) }
            }
            result.fold(
                onSuccess = { list ->
                    authorCache[key] = list
                    _authors.value = _authors.value.copy(authors = list, loading = false, error = false)
                },
                onFailure = { _authors.value = _authors.value.copy(authors = emptyList(), loading = false, error = true) }
            )
        }
    }

    /** Opens an author's page: bio and popular books, loaded from Open Library. */
    fun openAuthor(author: AuthorRank) = openAuthorPage(author.key, author.name)

    private fun openAuthorPage(key: String, name: String) {
        authorPageJob?.cancel()
        _authorPage.value = AuthorPageState(key = key, name = name)
        authorPageJob = viewModelScope.launch {
            authorRepository.authorProfile(key).fold(
                onSuccess = { profile: AuthorProfile ->
                    _authorPage.value = _authorPage.value?.copy(
                        bio = profile.bio,
                        books = profile.books.map { it.copy(authors = listOf(name)) },
                        loading = false,
                        error = false
                    )
                },
                onFailure = { _authorPage.value = _authorPage.value?.copy(books = emptyList(), loading = false, error = true) }
            )
        }
    }

    fun retryAuthorPage() {
        val page = _authorPage.value ?: return
        openAuthorPage(page.key, page.name)
    }

    fun closeAuthor() {
        authorPageJob?.cancel()
        _authorPage.value = null
    }

    // ---- "Suggested for you": the genre or mood the reader opens most, from the Trending rows. ----

    /** Opens a book from a genre or mood row; counts as a view of that taste for suggestions. */
    fun openFromTaste(taste: Taste, book: BookDomain) {
        ServiceLocator.appScope.launch { preferences.recordTasteView(taste.name) }
        open(book)
    }

    data class SuggestionState(val taste: Taste? = null, val books: List<BookDomain> = emptyList(), val loading: Boolean = false)

    private val _suggestions = MutableStateFlow(SuggestionState())
    val suggestions: StateFlow<SuggestionState> = _suggestions.asStateFlow()
    private var suggestJob: Job? = null

    init {
        // Follows the most-opened taste; reloads only when that taste changes, not on every view.
        viewModelScope.launch {
            preferences.tasteViews
                .map { counts -> TasteSuggester.topTaste(counts, Taste.values().map { it.name }) }
                .distinctUntilChanged()
                .collect { name -> loadSuggestions(name?.let { Taste.valueOf(it) }) }
        }
    }

    private fun loadSuggestions(taste: Taste?) {
        suggestJob?.cancel()
        if (taste == null) { _suggestions.value = SuggestionState(); return }
        _suggestions.value = SuggestionState(taste, emptyList(), loading = true)
        suggestJob = viewModelScope.launch {
            // Leave out books the reader already has on the shelf or wishlist (matched by title).
            val owned = (shelf.value.map { it.title } + wishlist.value.map { it.title })
                .map { it.trim().lowercase() }.toSet()
            val books = bookRepository.getByTaste(taste.subjects, 30).getOrNull().orEmpty()
                .filter { it.title.trim().lowercase() !in owned }
                .take(10)
            _suggestions.value = SuggestionState(taste, books, loading = false)
        }
    }
}
