package com.shelfscout.ui.settings

import androidx.lifecycle.ViewModel
import com.shelfscout.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsViewModel : ViewModel() {
    private val cache = ServiceLocator.coverCache()

    private val _cacheInfo = MutableStateFlow(read())
    val cacheInfo: StateFlow<String> = _cacheInfo.asStateFlow()

    private fun read(): String {
        val kb = cache.coverCount().let { count -> count to (cacheBytes() / 1024) }
        return "${kb.first} images · ${kb.second} KB"
    }

    private fun cacheBytes(): Long = cache.totalCoverSizeBytes()

    fun clearCache() {
        cache.clearAllCovers()
        _cacheInfo.value = read()
    }
}
