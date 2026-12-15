package com.shelfscout.ui.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.domain.music.MusicMood
import com.shelfscout.domain.music.PlaylistLoadState
import com.shelfscout.music.MusicActions
import com.shelfscout.music.rememberRequestNotificationPermission
import com.shelfscout.ui.common.EmptyState
import com.shelfscout.ui.common.ScreenHeader

/** Study music: mood filters, the streamed playlist and the info dialog. */
@Composable
fun MusicScreen(modifier: Modifier = Modifier, vm: MusicViewModel = viewModel()) {
    val context = LocalContext.current
    val playlist by vm.playlist.collectAsStateWithLifecycle()
    val mood by vm.mood.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val requestPlay = rememberRequestNotificationPermission()
    var showInfo by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader("Music", "Study music")
        when (val state = playlist) {
            PlaylistLoadState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            PlaylistLoadState.Unreachable -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyState(
                    Icons.Filled.MusicNote,
                    "Music needs an internet connection",
                    "Study music streams from the internet. Check your connection and try again."
                )
                Button(onClick = vm::load, modifier = Modifier.padding(top = 8.dp)) { Text("Retry") }
            }

            PlaylistLoadState.Empty -> EmptyState(
                Icons.Filled.MusicNote,
                "No tracks yet",
                "Free study music will appear here once tracks are added to the playlist."
            )

            is PlaylistLoadState.Loaded -> {
                val tracks = state.tracks
                val visible = MusicMood.filter(tracks, mood)
                LazyColumn {
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            items(MusicMood.entries) { option ->
                                FilterChip(
                                    selected = mood == option,
                                    onClick = { vm.selectMood(if (mood == option) null else option) },
                                    label = { Text(option.label) }
                                )
                            }
                        }
                    }
                    item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                            Button(
                                onClick = { requestPlay { MusicActions.playTracks(context, visible, 0, vm.wifiOnly, shuffle = true) } },
                                enabled = visible.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Shuffle, contentDescription = null)
                                Text("  Shuffle play", modifier = Modifier.padding(start = 4.dp))
                            }
                            TextButton(onClick = { showInfo = true }) { Text("Licences and sources") }
                        }
                    }
                    if (visible.isEmpty()) {
                        item {
                            Text(
                                "No tracks in this mood yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    itemsIndexed(visible) { index, track ->
                        TrackRow(
                            track = track,
                            isCurrent = player.hasTrack && player.current?.audioUrl == track.audioUrl,
                            onClick = {
                                requestPlay { MusicActions.playTracks(context, visible, index, vm.wifiOnly) }
                            },
                            trailing = {
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = "Play ${track.title}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )
                    }
                }
                if (showInfo) TrackInfoDialog(tracks) { showInfo = false }
            }
        }
    }
}
