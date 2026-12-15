package com.shelfscout.ui.music

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.music.SleepTimer
import com.shelfscout.domain.music.formatTime
import com.shelfscout.music.MusicActions
import com.shelfscout.music.playback.MusicPlayer

/** Full-screen player: artwork, seek bar, transport, shuffle, sleep timer and the queue. */
@Composable
fun NowPlayingScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by MusicPlayer.state.collectAsStateWithLifecycle()
    val track = state.current
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs
    val position = state.positionMs
    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

    // Lazy list so a long queue (up to the whole playlist) is composed only as rows scroll into view.
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Back")
            }
            Spacer(Modifier.weight(1f))
            Text("Now playing", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(48.dp))
        }

        if (track == null) {
            Text(
                "Nothing is playing. Pick a track on the Music tab.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 32.dp),
                textAlign = TextAlign.Center
            )
            return@Column
        }

        Spacer(Modifier.height(16.dp))
        TrackCover(track.coverUrl, 280.dp)
        Spacer(Modifier.height(20.dp))
        Text(track.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(track.artist, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        track.album?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(8.dp))
        LicenseChip(track.license)

        Spacer(Modifier.height(16.dp))
        Slider(
            value = dragFraction ?: fraction,
            onValueChange = { dragFraction = it },
            onValueChangeFinished = {
                dragFraction?.let { MusicPlayer.seekTo((it * duration).toLong()) }
                dragFraction = null
            },
            enabled = duration > 0,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(position), style = MaterialTheme.typography.labelSmall)
            Text(formatTime(duration), style = MaterialTheme.typography.labelSmall)
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconToggleButton(checked = state.shuffle, onCheckedChange = { MusicPlayer.setShuffle(it) }) {
                Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle", tint = if (state.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { MusicPlayer.previous() }) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(36.dp))
            }
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                IconButton(
                    onClick = { MusicActions.togglePlayback(context, state.isPlaying, ServiceLocator.settings.value.musicWifiOnly) },
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            IconButton(onClick = { MusicPlayer.next() }) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Next", modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = { MusicPlayer.seekTo(0L) }) {
                Icon(Icons.Filled.Repeat, contentDescription = "Restart track", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (state.isBuffering) {
            Text("Loading...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }

        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        SleepTimerRow(endsAtMs = state.sleepEndsAtMs)

        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        Text("Queue", style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth())
        }
        }
        itemsIndexed(state.queue) { index, item ->
            TrackRow(
                track = item,
                isCurrent = index == state.index,
                onClick = { MusicPlayer.playItem(index) }
            )
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** Sleep timer: pick 15, 30 or 60 minutes, or turn it off. Pauses playback when it ends. */
@Composable
private fun SleepTimerRow(endsAtMs: Long?) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Sleep timer", style = MaterialTheme.typography.titleSmall)
        if (endsAtMs != null) {
            val remaining = SleepTimer.remainingMillis(endsAtMs, System.currentTimeMillis())
            Text(
                "Music pauses in ${SleepTimer.formatRemaining(remaining)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SleepTimer.OPTIONS_MINUTES.forEach { minutes ->
                OutlinedButton(onClick = { MusicPlayer.startSleepTimer(minutes) }) { Text("$minutes min") }
            }
            if (endsAtMs != null) {
                TextButton(onClick = { MusicPlayer.cancelSleepTimer() }) { Text("Off") }
            }
        }
    }
}
