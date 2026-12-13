package com.shelfscout.data.local.pref

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.first

private val ScannerFrameIntervalMsKey = longPreferencesKey("scanner_frame_interval_ms")
private val ConfidenceThresholdKey = floatPreferencesKey("confidence_threshold")
private val ShowStrongMatchesKey = booleanPreferencesKey("show_strong_matches")
private val ShowPossibleMatchesKey = booleanPreferencesKey("show_possible_matches")
private val ThemeDarkKey = booleanPreferencesKey("theme_dark")

class AppPreferences(private val dataStore: DataStore<Preferences>) {
    suspend fun getScannerFrameIntervalMs(): Long =
        dataStore.data.first().let { it[ScannerFrameIntervalMsKey] ?: 3000L }

    suspend fun setScannerFrameIntervalMs(value: Long) =
        dataStore.edit { it[ScannerFrameIntervalMsKey] = value }

    suspend fun getConfidenceThreshold(): Float =
        dataStore.data.first().let { it[ConfidenceThresholdKey] ?: 70f }

    suspend fun setConfidenceThreshold(value: Float) =
        dataStore.edit { it[ConfidenceThresholdKey] = value }

    suspend fun getShowStrongMatches(): Boolean =
        dataStore.data.first().let { it[ShowStrongMatchesKey] ?: true }

    suspend fun setShowStrongMatches(value: Boolean) =
        dataStore.edit { it[ShowStrongMatchesKey] = value }

    suspend fun getShowPossibleMatches(): Boolean =
        dataStore.data.first().let { it[ShowPossibleMatchesKey] ?: true }

    suspend fun setShowPossibleMatches(value: Boolean) =
        dataStore.edit { it[ShowPossibleMatchesKey] = value }

    suspend fun isThemeDark(): Boolean =
        dataStore.data.first().let { it[ThemeDarkKey] ?: false }

    suspend fun setThemeDark(value: Boolean) =
        dataStore.edit { it[ThemeDarkKey] = value }
}
