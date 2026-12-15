@file:OptIn(UnstableApi::class) // DefaultLoadControl and setLoadControl are unstable in Media3
package com.shelfscout.music.playback

import android.app.PendingIntent
import android.annotation.SuppressLint
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Streams study music in the background. Audio focus (calls pause, notifications duck),
 * pause on headphone unplug, and the media notification / lock screen controls all come from
 * the [MediaSession]. Only the player's normal short buffer is used: nothing is written to disk.
 */
class MusicPlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    // Lint flags the unstable load-control builder even with OptIn; the call is intentional (faster start).
    @SuppressLint("UnsafeOptInUsageError")
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setLoadControl(
                androidx.media3.exoplayer.DefaultLoadControl.Builder()
                    // Start sooner: 1s of audio is enough to begin, 2s to resume after a stall.
                    .setBufferDurationsMs(15_000, 60_000, 1_000, 2_000)
                    .build()
            )
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones are unplugged
            .setWakeMode(C.WAKE_MODE_NETWORK)  // keep streaming with the screen off
            .build()

        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this, 0, launch ?: Intent(),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(contentIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        session?.let { s ->
            s.player.release()
            s.release()
        }
        session = null
        super.onDestroy()
    }
}
