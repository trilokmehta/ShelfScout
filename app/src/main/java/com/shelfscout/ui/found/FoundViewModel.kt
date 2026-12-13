package com.shelfscout.ui.found

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.data.repository.FoundBookRepository
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.model.FoundRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FoundViewModel : ViewModel() {
    private val foundRepository: FoundBookRepository = ServiceLocator.foundBookRepository()
    private val wishlistRepository: WishlistRepository = ServiceLocator.wishlistRepository()

    private val _records = MutableStateFlow<List<FoundRecord>>(emptyList())
    val records: StateFlow<List<FoundRecord>> = _records.asStateFlow()

    fun load() {
        viewModelScope.launch { _records.value = foundRepository.getFoundRecords() }
    }

    fun markPurchased(record: FoundRecord) {
        viewModelScope.launch {
            foundRepository.updatePurchaseStatus(record.id, "purchased")
            wishlistRepository.getEntryByBookId(record.bookId)?.let { wishlistRepository.updateStatus(it.id, "purchased") }
            load()
        }
    }

    fun remove(record: FoundRecord) {
        viewModelScope.launch {
            foundRepository.deleteFoundRecord(record.id)
            wishlistRepository.getEntryByBookId(record.bookId)?.let { wishlistRepository.updateStatus(it.id, "looking") }
            load()
        }
    }
}
