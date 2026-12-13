package com.shelfscout.ui.bookdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.di.ServiceLocator
import com.shelfscout.data.repository.BookRepository
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.domain.model.BookDomain
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BookDetailUiState(
    val book: BookDomain? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val inWishlist: Boolean = false
)

class BookDetailViewModel : ViewModel() {
    private val bookRepository: BookRepository = ServiceLocator.bookRepository()
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()

    private val _uiState = MutableStateFlow(BookDetailUiState())
    val uiState: StateFlow<BookDetailUiState> = _uiState.asStateFlow()

    fun loadBook(bookId: Long) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val book = bookRepository.getBook(bookId)
            val inWishlist = wishlistRepository.getEntryByBookId(bookId) != null
            _uiState.value = BookDetailUiState(book = book, isLoading = false, inWishlist = inWishlist)
        }
    }

    suspend fun addToWishlist(book: BookDomain): Long {
        val bookToSave = book.copy(normalizedTitle = book.title.normalizeTitle())
        val bookId = bookRepository.saveBook(bookToSave)
        return wishlistRepository.addBookToWishlist(bookId)
    }
}

private fun String.normalizeTitle(): String =
    lowercase().replace(Regex("\\s+"), " ").trim()
