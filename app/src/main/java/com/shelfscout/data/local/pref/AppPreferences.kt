package com.shelfscout.data.local.pref

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.shelfscout.domain.trending.TasteSuggester

enum class ThemeMode(val label: String) { System("System"), Light("Light"), Dark("Dark") }

/** How hard the live scanner works: more often = quicker results, less often = saves battery. */
enum class ScanSpeed(val label: String, val intervalMs: Long) {
    Fast("Fast", 300L), Balanced("Balanced", 600L), BatterySaver("Battery saver", 1400L)
}

/** How sure the app must be before it shows a match. */
enum class Sensitivity(val label: String, val strong: Float, val possible: Float) {
    Strict("Strict", 90f, 70f), Balanced("Balanced", 80f, 55f), Relaxed("Relaxed", 75f, 50f)
}

data class AppSettings(
    val theme: ThemeMode = ThemeMode.System,
    val scanSpeed: ScanSpeed = ScanSpeed.Balanced,
    val sensitivity: Sensitivity = Sensitivity.Balanced,
    /** Read text at every angle (tilted and upside-down books). Off = upright/sideways only, faster. */
    val thoroughAngles: Boolean = true,
    val showPossibleMatches: Boolean = true,
    val vibrateOnMatch: Boolean = true,
    val autoMarkFound: Boolean = true,
    /** Study music streams only on Wi-Fi (or Ethernet). Off = mobile data may be used too. */
    val musicWifiOnly: Boolean = false
)

private val ThemeKey = stringPreferencesKey("theme_mode")
private val MusicWifiOnlyKey = booleanPreferencesKey("music_wifi_only")
private val ScanSpeedKey = stringPreferencesKey("scan_speed")
private val SensitivityKey = stringPreferencesKey("sensitivity")
private val ThoroughKey = booleanPreferencesKey("thorough_angles")
private val ShowPossibleKey = booleanPreferencesKey("show_possible_matches")
private val VibrateKey = booleanPreferencesKey("vibrate_on_match")
private val AutoFoundKey = booleanPreferencesKey("auto_mark_found")
private val SearchHistoryKey = stringPreferencesKey("search_history")
private val TasteViewsKey = stringPreferencesKey("taste_views")
private const val MaxHistory = 12

private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default

class AppPreferences(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<AppSettings> = dataStore.data.map { p ->
        AppSettings(
            theme = p[ThemeKey].toEnum(ThemeMode.System),
            scanSpeed = p[ScanSpeedKey].toEnum(ScanSpeed.Balanced),
            sensitivity = p[SensitivityKey].toEnum(Sensitivity.Balanced),
            thoroughAngles = p[ThoroughKey] ?: true,
            showPossibleMatches = p[ShowPossibleKey] ?: true,
            vibrateOnMatch = p[VibrateKey] ?: true,
            autoMarkFound = p[AutoFoundKey] ?: true,
            musicWifiOnly = p[MusicWifiOnlyKey] ?: false
        )
    }

    /** Most recent Discover searches, newest first. */
    val searchHistory: Flow<List<String>> = dataStore.data.map { p ->
        p[SearchHistoryKey]?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
    }

    suspend fun addSearch(query: String) {
        val q = query.trim()
        if (q.length < 2) return
        dataStore.edit { p ->
            val current = p[SearchHistoryKey]?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
            p[SearchHistoryKey] = (listOf(q) + current.filterNot { it.equals(q, ignoreCase = true) }).take(MaxHistory).joinToString("\n")
        }
    }

    suspend fun removeSearch(query: String) {
        dataStore.edit { p ->
            val current = p[SearchHistoryKey]?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
            p[SearchHistoryKey] = current.filterNot { it == query }.joinToString("\n")
        }
    }

    suspend fun clearSearchHistory() { dataStore.edit { it.remove(SearchHistoryKey) } }

    /** How many times each genre or mood was opened on the Trending tab (name to count). */
    val tasteViews: Flow<Map<String, Int>> = dataStore.data.map { p -> TasteSuggester.parse(p[TasteViewsKey]) }

    suspend fun recordTasteView(name: String) {
        dataStore.edit { p -> p[TasteViewsKey] = TasteSuggester.bump(p[TasteViewsKey], name) }
    }

    suspend fun setTheme(v: ThemeMode) { dataStore.edit { it[ThemeKey] = v.name } }
    suspend fun setScanSpeed(v: ScanSpeed) { dataStore.edit { it[ScanSpeedKey] = v.name } }
    suspend fun setSensitivity(v: Sensitivity) { dataStore.edit { it[SensitivityKey] = v.name } }
    suspend fun setThoroughAngles(v: Boolean) { dataStore.edit { it[ThoroughKey] = v } }
    suspend fun setShowPossibleMatches(v: Boolean) { dataStore.edit { it[ShowPossibleKey] = v } }
    suspend fun setVibrateOnMatch(v: Boolean) { dataStore.edit { it[VibrateKey] = v } }
    suspend fun setAutoMarkFound(v: Boolean) { dataStore.edit { it[AutoFoundKey] = v } }
    suspend fun setMusicWifiOnly(v: Boolean) { dataStore.edit { it[MusicWifiOnlyKey] = v } }
}
