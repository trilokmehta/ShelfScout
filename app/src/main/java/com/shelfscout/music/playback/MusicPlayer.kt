package com.shelfscout.music.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.shelfscout.domain.music.MusicTrack
import com.shelfscout.domain.music.SleepTimer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Everything the mini-player, Now Playing and the Music screen need to draw. */
data class PlayerState(
    val queue: List<MusicTrack> = emptyList(),
    val index: Int = 0,
    val hasTrack: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val ended: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val sleepEndsAtMs: Long? = null,
    val error: String? = null
) {
    val current: MusicTrack? get() = queue.getOrNull(index)
}

/**
 * App-wide handle on the playback service. The UI never touches ExoPlayer directly: it sends
 * commands through a [MediaController] and reads [state]. The sleep timer lives here too, so it
 * keeps working while the app is in the background (the playback service keeps the process alive).
 */
object MusicPlayer {
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var connection: CompletableDeferred<MediaController>? = null
    private var controller: MediaController? = null
    private var queue: List<MusicTrack> = emptyList()
    private var ticker: Job? = null
    private var sleepJob: Job? = null

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish()

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(error = "This track could not be played. Check your connection and try again.") }
        }
    }

    private fun connect(context: Context): CompletableDeferred<MediaController> {
        connection?.let { return it }
        val app = context.applicationContext
        val deferred = CompletableDeferred<MediaController>()
        connection = deferred
        val token = SessionToken(app, ComponentName(app, MusicPlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            runCatching { future.get() }.fold(
                onSuccess = { c ->
                    controller = c
                    c.addListener(listener)
                    deferred.complete(c)
                    publish()
                    startTicker()
                },
                onFailure = { e ->
                    connection = null
                    deferred.completeExceptionally(e)
                    _state.update { it.copy(error = "Music could not start. Try again.") }
                }
            )
        }, ContextCompat.getMainExecutor(app))
        return deferred
    }

    /** Replaces the queue and starts playing from [startIndex]. Callers check the network first. */
    fun playQueue(context: Context, tracks: List<MusicTrack>, startIndex: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        main.launch {
            val c = runCatching { connect(context).await() }.getOrElse { return@launch }
            queue = tracks
            c.setMediaItems(tracks.map { it.toMediaItem() }, startIndex.coerceIn(0, tracks.lastIndex), 0L)
            c.shuffleModeEnabled = shuffle
            c.prepare()
            c.play()
            _state.update { it.copy(error = null) }
            publish()
        }
    }

    /** Jumps to a track already in the queue and plays it from the start. */
    fun playItem(index: Int) {
        val c = controller ?: return
        if (index !in queue.indices) return
        c.seekToDefaultPosition(index)
        c.play()
        publish()
    }

    /** Play/pause for the loaded track. Callers check the network before resuming. */
    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() { controller?.seekToNext() }

    fun previous() { controller?.seekToPrevious() }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        publish()
    }

    fun setShuffle(enabled: Boolean) {
        controller?.shuffleModeEnabled = enabled
        publish()
    }

    fun startSleepTimer(minutes: Int, nowMillis: Long = System.currentTimeMillis()) {
        val endsAt = SleepTimer.endsAtMillis(nowMillis, minutes)
        sleepJob?.cancel()
        _state.update { it.copy(sleepEndsAtMs = endsAt) }
        sleepJob = main.launch {
            delay(SleepTimer.remainingMillis(endsAt, System.currentTimeMillis()))
            controller?.pause()
            _state.update { it.copy(sleepEndsAtMs = null) }
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _state.update { it.copy(sleepEndsAtMs = null) }
    }

    private fun publish() {
        val c = controller ?: return
        _state.update { old ->
            val index = c.currentMediaItemIndex.coerceAtLeast(0)
            val track = queue.getOrNull(index)
            val duration = if (c.duration != C.TIME_UNSET && c.duration > 0) c.duration else (track?.durationSec ?: 0) * 1000L
            old.copy(
                queue = queue,
                index = index,
                hasTrack = track != null && c.mediaItemCount > 0,
                isPlaying = c.isPlaying,
                isBuffering = c.playbackState == Player.STATE_BUFFERING,
                ended = c.playbackState == Player.STATE_ENDED,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffle = c.shuffleModeEnabled,
                error = if (c.playbackState == Player.STATE_READY) null else old.error
            )
        }
    }

    /** Keeps the seek bar moving: twice a second while playing, once a second otherwise. */
    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = main.launch {
            while (isActive) {
                publish()
                delay(if (controller?.isPlaying == true) 500L else 1000L)
            }
        }
    }

    private fun MusicTrack.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(audioUrl)
        .setUri(audioUrl)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(coverUrl?.let(Uri::parse))
                .build()
        )
        .build()
}
