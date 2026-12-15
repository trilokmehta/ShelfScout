package com.shelfscout.music

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.shelfscout.domain.music.MusicTrack
import com.shelfscout.domain.music.StreamPolicy
import com.shelfscout.music.playback.MusicPlayer

/** Reads the current connection. Only used to decide whether music may stream. */
object NetworkStatus {
    private fun capabilities(context: Context): NetworkCapabilities? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
        return cm.getNetworkCapabilities(cm.activeNetwork)
    }

    fun isOnline(context: Context): Boolean =
        capabilities(context)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    /** Wi-Fi or Ethernet: a connection that does not use mobile data. */
    fun isOnWifi(context: Context): Boolean = capabilities(context)?.let {
        it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    } == true
}

/**
 * Every "play" action goes through here: it applies the streaming rules (online, Wi-Fi only)
 * and shows a short message instead of streaming when they are not met.
 */
object MusicActions {
    fun playTracks(context: Context, tracks: List<MusicTrack>, startIndex: Int, wifiOnly: Boolean, shuffle: Boolean = false) {
        if (allowStreaming(context, wifiOnly)) MusicPlayer.playQueue(context, tracks, startIndex, shuffle)
    }

    /** Pauses, or resumes after the network checks. */
    fun togglePlayback(context: Context, isPlaying: Boolean, wifiOnly: Boolean) {
        if (isPlaying || allowStreaming(context, wifiOnly)) MusicPlayer.toggle()
    }

    private fun allowStreaming(context: Context, wifiOnly: Boolean): Boolean {
        val decision = StreamPolicy.decide(
            online = NetworkStatus.isOnline(context),
            onWifi = NetworkStatus.isOnWifi(context),
            wifiOnly = wifiOnly
        )
        val message = StreamPolicy.message(decision) ?: return true
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        return false
    }
}

/**
 * Returns a function that asks for the notification permission (Android 13+) and then runs
 * playback. Playback never waits for the answer: music still plays if the user says no, only the
 * media notification is hidden.
 */
@Composable
fun rememberRequestNotificationPermission(): (onPlay: () -> Unit) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return { onPlay ->
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onPlay()
    }
}
