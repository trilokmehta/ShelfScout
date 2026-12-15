package com.shelfscout.ui.freebooks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.data.repository.FreeBookRepository
import com.shelfscout.data.repository.ReadingProgressRepository
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.freebooks.FreeBook
import com.shelfscout.domain.freebooks.FreeCategory
import com.shelfscout.domain.freebooks.FreeMood
import com.shelfscout.domain.freebooks.FreeSort
import com.shelfscout.domain.freebooks.GutenbergText
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.shelf.ShelfStatus
import com.shelfscout.recognition.text.TextNormalizer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A row or list result: loading, loaded, or failed (with retry). */
sealed interface LoadState {
    data object Loading : LoadState
    data class Loaded(val books: List<FreeBook>) : LoadState
    data class Failed(val message: String) : LoadState
}

class FreeLibraryViewModel : ViewModel() {
    private val repo: FreeBookRepository = ServiceLocator.freeBookRepository()

    private val _language = MutableStateFlow("en")
    val language: StateFlow<String> = _language.asStateFlow()

    private val _sort = MutableStateFlow(FreeSort.Popular)
    val sort: StateFlow<FreeSort> = _sort.asStateFlow()

    private val _rows = MutableStateFlow(FreeCategory.values().associateWith { LoadState.Loading as LoadState })
    /** One row per category, loaded independently so one slow category never blocks the others. */
    val rows: StateFlow<Map<FreeCategory, LoadState>> = _rows.asStateFlow()

    private val _search = MutableStateFlow<LoadState?>(null)
    val search: StateFlow<LoadState?> = _search.asStateFlow()

    /** The mood chip whose results are showing in [search], if any. */
    private val _mood = MutableStateFlow<FreeMood?>(null)
    val mood: StateFlow<FreeMood?> = _mood.asStateFlow()

    private var searchJob: Job? = null

    init {
        loadAll()
    }

    fun setLanguage(code: String) {
        if (code == _language.value) return
        _language.value = code
        loadAll()
    }

    fun setSort(value: FreeSort) {
        _sort.value = value
    }

    fun loadAll() {
        FreeCategory.values().forEach { loadRow(it) }
    }

    fun loadRow(category: FreeCategory) {
        _rows.update { it + (category to LoadState.Loading) }
        viewModelScope.launch {
            val result = repo.browse(category, _language.value)
            if (result.isSuccess) {
                _rows.update { it + (category to LoadState.Loaded(result.getOrThrow())) }
            } else {
                _rows.update { it + (category to LoadState.Failed("Couldn't load")) }
            }
        }
    }

    fun search(query: String) {
        searchJob?.cancel()
        _mood.value = null
        if (query.isBlank()) {
            _search.value = null
            return
        }
        searchJob = viewModelScope.launch {
            delay(400)
            _search.value = LoadState.Loading
            val result = repo.search(query, _language.value)
            _search.value = if (result.isSuccess) LoadState.Loaded(result.getOrThrow()) else LoadState.Failed("Couldn't search")
        }
    }

    /** Picking a mood shows its books in the results list; picking the selected mood again clears it. */
    fun setMood(mood: FreeMood?) {
        searchJob?.cancel()
        if (mood == null || mood == _mood.value) {
            _mood.value = null
            _search.value = null
            return
        }
        _mood.value = mood
        _search.value = LoadState.Loading
        searchJob = viewModelScope.launch {
            val result = repo.browseMood(mood, _language.value)
            if (_mood.value != mood) return@launch // another chip or a search took over meanwhile
            _search.value = if (result.isSuccess) LoadState.Loaded(result.getOrThrow()) else LoadState.Failed("Couldn't load")
        }
    }

    fun surprise(excludeKey: String?, onBook: (FreeBook) -> Unit, onError: () -> Unit) {
        viewModelScope.launch {
            repo.surprise(excludeKey).fold(onSuccess = onBook, onFailure = { onError() })
        }
    }
}

class FreeCategoryViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {
    private val repo: FreeBookRepository = ServiceLocator.freeBookRepository()
    val category: FreeCategory = FreeCategory.fromKey(savedStateHandle.get<String>("category")) ?: FreeCategory.Classics

    private val _language = MutableStateFlow("en")
    val language: StateFlow<String> = _language.asStateFlow()

    private val _sort = MutableStateFlow(FreeSort.Popular)
    val sort: StateFlow<FreeSort> = _sort.asStateFlow()

    private val _state = MutableStateFlow<LoadState>(LoadState.Loading)
    val state: StateFlow<LoadState> = _state.asStateFlow()

    private var queryJob: Job? = null
    private var query: String? = null

    init {
        load()
    }

    fun setLanguage(code: String) {
        _language.value = code
        load()
    }

    fun setSort(value: FreeSort) {
        _sort.value = value
    }

    fun setQuery(text: String) {
        val trimmed = text.trim().takeIf { it.isNotEmpty() }
        if (trimmed == query) return
        query = trimmed
        queryJob?.cancel()
        queryJob = viewModelScope.launch {
            delay(400)
            load()
        }
    }

    fun load() {
        _state.value = LoadState.Loading
        viewModelScope.launch {
            val result = repo.browse(category, _language.value, query)
            _state.value = if (result.isSuccess) LoadState.Loaded(result.getOrThrow()) else LoadState.Failed("Couldn't load")
        }
    }
}

class ReaderViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {
    private val repo: FreeBookRepository = ServiceLocator.freeBookRepository()
    private val progress: ReadingProgressRepository = ServiceLocator.readingProgressRepository()
    private val key: String = savedStateHandle.get<String>("key").orEmpty()

    private val _state = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    private val _keptOffline = MutableStateFlow(false)
    val keptOffline: StateFlow<Boolean> = _keptOffline.asStateFlow()

    private val _offlineBusy = MutableStateFlow(false)
    val offlineBusy: StateFlow<Boolean> = _offlineBusy.asStateFlow()

    private var saveJob: Job? = null
    private var book: FreeBook? = null

    init {
        load()
    }

    fun load() {
        _state.value = ReaderState.Loading
        viewModelScope.launch {
            val found = repo.getBook(key)
            if (found == null) {
                _state.value = ReaderState.Failed("This book could not be found.")
                return@launch
            }
            book = found
            _keptOffline.value = repo.isKeptOffline(found)
            if (!found.hasText) {
                _state.value = ReaderState.External(found)
                return@launch
            }
            try {
                val raw = repo.loadText(found)
                if (GutenbergText.looksLikeHtml(raw)) {
                    // Never render markup: the source returned a web page instead of plain text.
                    _state.value = ReaderState.Failed("This copy could not be read as text. Try again later.")
                    return@launch
                }
                val body = GutenbergText.trimBoilerplate(raw)
                val paragraphs = GutenbergText.splitParagraphs(body).let { GutenbergText.dropStrayMarks(it) }.let { if (found.source == com.shelfscout.domain.freebooks.FreeSource.ArchiveOrg) GutenbergText.dropOcrNoise(it) else it }
                val chapters = GutenbergText.detectChapters(paragraphs)
                val saved = progress.get(found.key)?.position ?: 0
                val start = saved.coerceIn(0, (paragraphs.size - 1).coerceAtLeast(0))
                _state.value = ReaderState.Ready(found, paragraphs, chapters, start)
                ServiceLocator.appScope.launch { addToShelfAsReading(found) }
            } catch (e: Exception) {
                _state.value = ReaderState.Failed("This book could not be downloaded. Check your connection and try again.")
            }
        }
    }

    /** Called as the reader scrolls. Writes at most once per second. */
    fun onPositionChanged(paragraph: Int) {
        val current = book ?: return
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(1_000)
            progress.save(current, paragraph)
        }
    }

    fun setKeptOffline(keep: Boolean) {
        val current = book ?: return
        if (_offlineBusy.value) return
        _offlineBusy.value = true
        viewModelScope.launch {
            try {
                repo.setKeptOffline(current, keep)
                _keptOffline.value = repo.isKeptOffline(current)
            } catch (e: Exception) {
                _keptOffline.value = repo.isKeptOffline(current)
            } finally {
                _offlineBusy.value = false
            }
        }
    }

    /** Starting a book adds it to My Shelf as "reading", if it is not there already. */
    private suspend fun addToShelfAsReading(book: FreeBook) {
        val bookRepo = ServiceLocator.bookRepository()
        val shelf = ServiceLocator.shelfRepository()
        val id = bookRepo.saveBook(
            BookDomain(
                providerId = book.key,
                title = book.title,
                normalizedTitle = TextNormalizer.normalize(book.title),
                authors = book.authors,
                isbn10 = null,
                isbn13 = null,
                publisher = null,
                publicationYear = null,
                edition = "Free public domain edition",
                coverUrl = book.coverUrl,
                coverLocalPath = null
            )
        )
        shelf.addToShelf(id, ShelfStatus.READING)
    }
}

sealed interface ReaderState {
    data object Loading : ReaderState
    data class Failed(val message: String) : ReaderState
    /** PDF or EPUB only: opened in another app. */
    data class External(val book: FreeBook) : ReaderState
    data class Ready(
        val book: FreeBook,
        val paragraphs: List<String>,
        val chapters: List<GutenbergText.Chapter>,
        val startParagraph: Int
    ) : ReaderState
}
