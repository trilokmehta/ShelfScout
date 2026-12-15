package com.shelfscout.ui.scan

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.di.ServiceLocator
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.domain.model.WishlistItem
import com.shelfscout.recognition.engine.BookRecognitionEngine
import com.shelfscout.recognition.model.BookReference
import com.shelfscout.recognition.match.WishlistMatcher
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.recognition.pipeline.RecognitionPipeline
import com.shelfscout.recognition.score.ConfidenceScorer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScanUiState(
    val mode: ScanMode = ScanMode.Live,
    val isScanning: Boolean = false,
    val matches: List<MatchResult> = emptyList()
)

enum class ScanMode { Live, Photo }

class ScanViewModel : ViewModel() {
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()
    private val shelfRepository = ServiceLocator.shelfRepository()

    private val _ownedBookIds = MutableStateFlow<Set<Long>>(emptySet())
    /** Books already on the user's shelf: shown with an "On your shelf" badge and never auto-marked found. */
    val ownedBookIds: StateFlow<Set<Long>> = _ownedBookIds.asStateFlow()

    private var engine: BookRecognitionEngine? = null
    private var currentRefs: List<BookReference> = emptyList()

    fun coverFor(bookId: Long): String? = currentRefs.firstOrNull { it.id == bookId }?.coverPath

    private val _wishlistCount = MutableStateFlow(0)
    val wishlistCount: StateFlow<Int> = _wishlistCount.asStateFlow()

    /** Builds matcher references from wishlist books plus shelf books that are not already on the wishlist list. */
    fun setWishlistItems(allItems: List<WishlistItem>, shelfItems: List<com.shelfscout.domain.model.ShelfItem> = emptyList()) {
        val items = allItems.filter { it.status != "purchased" }
        _wishlistCount.value = items.size
        val wishlistRefs = items.map { item ->
            reference(item.bookId, item.title, item.authors, item.isbn13, item.coverLocalPath)
        }
        val seen = wishlistRefs.map { it.id }.toSet()
        val shelfRefs = shelfItems.filter { it.bookId !in seen }.map { item ->
            reference(item.bookId, item.title, item.authors, item.isbn13, item.coverLocalPath)
        }
        currentRefs = wishlistRefs + shelfRefs
        engine = ServiceLocator.recognitionEngine(currentRefs)
    }

    private fun reference(bookId: Long, title: String, authors: List<String>, isbn13: String?, coverPath: String?) = BookReference(
        id = bookId,
        title = title,
        normalizedTitle = com.shelfscout.recognition.text.TextNormalizer.normalize(title),
        authors = authors,
        isbn10 = null,
        isbn13 = isbn13?.substringBefore(','),
        isbns = isbn13?.split(',')?.filter { it.isNotBlank() }.orEmpty(),
        coverPath = coverPath
    )

    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    fun setMode(mode: ScanMode) {
        _uiState.update { it.copy(mode = mode, matches = emptyList()) }
    }

    suspend fun refreshWishlist() {
        val items = wishlistRepository.getWishlistItems()
        // older entries may lack ISBNs or a high-res cover: fetch them in the background for next time
        items.filter { it.isbn13 == null }.forEach { ServiceLocator.appScope.launch { ServiceLocator.bookRepository().enrichBook(it.bookId) } }
        val shelf = shelfRepository.getShelf()
        _ownedBookIds.value = shelf.map { it.bookId }.toSet()
        setWishlistItems(items, shelf)
    }

    fun setScanning(scanning: Boolean) {
        _uiState.update { it.copy(isScanning = scanning) }
    }

    /** Pushes the user's current settings into the recognisers; returns them for result filtering. */
    private fun applySettings(): com.shelfscout.data.local.pref.AppSettings {
        val s = ServiceLocator.settings.value
        ServiceLocator.confidenceScorer().apply { strongThreshold = s.sensitivity.strong; possibleThreshold = s.sensitivity.possible }
        ServiceLocator.textRecognizer().thoroughAngles = s.thoroughAngles
        return s
    }

    private fun List<MatchResult>.visible(s: com.shelfscout.data.local.pref.AppSettings) =
        if (s.showPossibleMatches) this else filter { it.level == com.shelfscout.recognition.model.MatchLevel.Strong }

    suspend fun scanPhoto(bitmap: Bitmap): List<MatchResult> {
        val settings = applySettings()
        val eng = engine ?: buildEngine()
        val start = System.currentTimeMillis()
        val result = eng.scan(bitmap, currentRefs).visible(settings)
        ServiceLocator.scanHistoryRepository().addScanHistory("photo", result.size, System.currentTimeMillis() - start)
        recordFound(result)
        return result
    }

    suspend fun scanFrame(imageProxy: ImageProxy, rotationDegrees: Int): List<MatchResult> {
        val settings = applySettings()
        val eng = engine ?: buildEngine()
        return eng.scanImageProxy(imageProxy, rotationDegrees, currentRefs).visible(settings).also { recordFound(it) }
    }

    private val _session = MutableStateFlow<List<MatchResult>>(emptyList())

    /** Every wishlist book recognised since the list was last cleared (best result per book). */
    val session: StateFlow<List<MatchResult>> = _session.asStateFlow()

    fun clearSession() {
        _session.value = emptyList()
        recorded.clear()
    }

    private fun mergeSession(matches: List<MatchResult>) {
        if (matches.isEmpty()) return
        val byBook = _session.value.associateBy { it.bookId }.toMutableMap()
        matches.forEach { m -> if ((byBook[m.bookId]?.confidence ?: 0f) < m.confidence) byBook[m.bookId] = m }
        _session.value = byBook.values.sortedByDescending { it.confidence }
    }

    private val recorded = mutableSetOf<Long>()

    private suspend fun recordFound(matches: List<MatchResult>) {
        mergeSession(matches)
        if (!ServiceLocator.settings.value.autoMarkFound) return
        // a book already on the shelf is owned, so a scan should not record it as a new find
        matches.filter { it.level == com.shelfscout.recognition.model.MatchLevel.Strong && it.bookId !in _ownedBookIds.value && recorded.add(it.bookId) }.forEach { m ->
            ServiceLocator.foundBookRepository().addFoundRecord(m.bookId, m.confidence, m.method)
            wishlistRepository.getEntryByBookId(m.bookId)?.let { wishlistRepository.updateStatus(it.id, "found") }
        }
    }

    private fun buildEngine(): BookRecognitionEngine {
        val eng = ServiceLocator.recognitionEngine(currentRefs)
        engine = eng
        return eng
    }

    private fun String.normalizeTitle(): String = lowercase().replace(Regex("\\s+"), " ").trim()
}
