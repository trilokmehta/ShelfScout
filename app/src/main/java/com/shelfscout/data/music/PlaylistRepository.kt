package com.shelfscout.data.music

import com.shelfscout.domain.music.PlaylistLoadState
import com.shelfscout.domain.music.PlaylistParser
import com.shelfscout.domain.music.playlistStateFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object MusicConfig {
    /**
     * Where the track list lives. Editing `docs/music/playlist.json` on the dev branch adds or
     * removes tracks for every installed app without an app update.
     */
    const val PLAYLIST_URL = "https://raw.githubusercontent.com/trilokmehta/ShelfScout/dev/docs/music/playlist.json"
}

/** Downloads the playlist manifest. The list is kept in memory only; nothing is saved to disk. */
class PlaylistRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val url: String = MusicConfig.PLAYLIST_URL,
    /** Reads the playlist copy bundled in the app; used when the online list is missing or empty. */
    private val bundled: (() -> String)? = null
) {
    suspend fun load(): PlaylistLoadState = withContext(Dispatchers.IO) {
        val online = loadOnline()
        if (online is PlaylistLoadState.Loaded) return@withContext online
        val offline = runCatching { bundled?.invoke()?.let { playlistStateFor(PlaylistParser.parseValid(it)) } }.getOrNull()
        if (offline is PlaylistLoadState.Loaded) offline else online
    }

    private fun loadOnline(): PlaylistLoadState =
        runCatching {
            val request = Request.Builder().url(url).header("Accept", "application/json").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                response.body?.string() ?: error("Empty response")
            }
        }.fold(
            onSuccess = { text ->
                runCatching { PlaylistParser.parseValid(text) }
                    .fold(onSuccess = { playlistStateFor(it) }, onFailure = { PlaylistLoadState.Unreachable })
            },
            onFailure = { PlaylistLoadState.Unreachable }
        )
}
