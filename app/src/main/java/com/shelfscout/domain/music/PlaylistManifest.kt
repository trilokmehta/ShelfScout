package com.shelfscout.domain.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One track from `docs/music/playlist.json`. Only [title], [artist], [license], [sourceUrl] and
 * [audioUrl] are required; everything else is optional and hidden in the UI when missing.
 */
@Serializable
data class MusicTrack(
    // Defaults let one incomplete entry be dropped by parseValid instead of failing the whole file.
    val title: String = "",
    val artist: String = "",
    val album: String? = null,
    val durationSec: Int? = null,
    val coverUrl: String? = null,
    val tags: List<String> = emptyList(),
    val license: String = "",
    val sourceUrl: String = "",
    val audioUrl: String = ""
)

@Serializable
data class PlaylistManifest(
    val version: Int = 1,
    val tracks: List<MusicTrack> = emptyList()
)

/** What the Music screen shows after reading the manifest. */
sealed interface PlaylistLoadState {
    data object Loading : PlaylistLoadState
    data class Loaded(val tracks: List<MusicTrack>) : PlaylistLoadState
    /** The manifest was read but lists no usable tracks yet. */
    data object Empty : PlaylistLoadState
    /** The manifest could not be downloaded or read. */
    data object Unreachable : PlaylistLoadState
}

object PlaylistParser {
    private val json = Json { ignoreUnknownKeys = true }

    /** Parses the manifest text. Throws on malformed JSON; use [parseValid] for the app path. */
    fun parse(text: String): PlaylistManifest = json.decodeFromString(PlaylistManifest.serializer(), text)

    /**
     * Parses the manifest and keeps only tracks that can actually play and be attributed:
     * a title, artist, license and source are present and the audio and source links are https.
     * Broken entries are dropped instead of failing the whole list.
     */
    fun parseValid(text: String): List<MusicTrack> = parse(text).tracks.filter(::isUsable)

    fun isUsable(track: MusicTrack): Boolean =
        track.title.isNotBlank() &&
            track.artist.isNotBlank() &&
            track.license.isNotBlank() &&
            track.audioUrl.startsWith("https://") &&
            track.sourceUrl.startsWith("https://")
}

/** Turns a parsed track list into the state the screen should show. */
fun playlistStateFor(tracks: List<MusicTrack>): PlaylistLoadState =
    if (tracks.isEmpty()) PlaylistLoadState.Empty else PlaylistLoadState.Loaded(tracks)
