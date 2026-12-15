package com.shelfscout.ui.settings

import androidx.lifecycle.ViewModel
import com.shelfscout.data.local.pref.AppSettings
import com.shelfscout.data.local.pref.ScanSpeed
import com.shelfscout.data.local.pref.Sensitivity
import com.shelfscout.data.local.pref.ThemeMode
import com.shelfscout.di.ServiceLocator
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsViewModel : ViewModel() {
    private val cache = ServiceLocator.coverCache()
    private val prefs = ServiceLocator.preferences()

    val settings: StateFlow<AppSettings> = ServiceLocator.settings

    private fun save(block: suspend () -> Unit) { ServiceLocator.appScope.launch { block() } }
    fun setTheme(v: ThemeMode) = save { prefs.setTheme(v) }
    fun setScanSpeed(v: ScanSpeed) = save { prefs.setScanSpeed(v) }
    fun setSensitivity(v: Sensitivity) = save { prefs.setSensitivity(v) }
    fun setThoroughAngles(v: Boolean) = save { prefs.setThoroughAngles(v) }
    fun setShowPossible(v: Boolean) = save { prefs.setShowPossibleMatches(v) }
    fun setVibrate(v: Boolean) = save { prefs.setVibrateOnMatch(v) }
    fun setAutoMarkFound(v: Boolean) = save { prefs.setAutoMarkFound(v) }
    fun setMusicWifiOnly(v: Boolean) = save { prefs.setMusicWifiOnly(v) }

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
