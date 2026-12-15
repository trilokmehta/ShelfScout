package com.shelfscout.ui.shelf

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.model.ShelfItem
import com.shelfscout.domain.search.IsbnTerm
import com.shelfscout.domain.shelf.ShelfSort
import com.shelfscout.domain.shelf.arrange
import com.shelfscout.domain.shelf.shelfNames
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ShelfViewModel : ViewModel() {
    private val shelfRepository = ServiceLocator.shelfRepository()
    private val bookRepository = ServiceLocator.bookRepository()

    /** Null = no status filter. */
    val statusFilter = MutableStateFlow<String?>(null)
    /** Null = all shelves; "" = unsorted books only; otherwise that shelf name. */
    val shelfFilter = MutableStateFlow<String?>(null)
    val query = MutableStateFlow("")
    val sort = MutableStateFlow(ShelfSort.Recent)

    private val all: StateFlow<List<ShelfItem>> =
        shelfRepository.observeShelf().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Shelf names in use, for the filter chips and the move-shelf suggestions. */
    val shelfNames: StateFlow<List<String>> =
        all.map { it.shelfNames() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val visible: StateFlow<List<ShelfItem>> = combine(all, query, statusFilter, shelfFilter, sort) { items, q, status, shelf, s ->
        items.arrange(q, status, shelf, s)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun updateStatus(entryId: Long, status: String) {
        viewModelScope.launch { shelfRepository.updateStatus(entryId, status) }
    }

    fun moveToShelf(entryId: Long, shelfName: String?) {
        viewModelScope.launch { shelfRepository.moveToShelf(entryId, shelfName) }
    }

    fun remove(entryId: Long) {
        viewModelScope.launch { shelfRepository.remove(entryId) }
    }

    /** Title search used by the manual "add to shelf" dialog. */
    suspend fun searchBooks(query: String): Result<List<BookDomain>> =
        bookRepository.searchOpenLibrary(IsbnTerm.normalize(query)?.let { IsbnTerm.searchQuery(it) } ?: query)

    /** Saves the book if needed and adds it to the shelf. Returns the shelf entry id. */
    suspend fun addBook(book: BookDomain): Long {
        val bookId = bookRepository.saveBook(book)
        return shelfRepository.addToShelf(bookId)
    }
}
