package com.shelfscout.data.local.pref

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

private val Context.appDataStore by preferencesDataStore(name = "app_preferences")

object DataStoreProvider {
    fun create(context: Context): AppPreferences = AppPreferences(context.appDataStore)
}
