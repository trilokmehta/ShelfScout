package com.shelfscout.ui.music

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shelfscout.ui.common.EmptyState
import com.shelfscout.ui.common.ScreenHeader

/** Placeholder until study music (#8) is built: no audio, no permissions. */
@Composable
fun MusicScreen(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader("Music", "Study music")
        EmptyState(Icons.Filled.MusicNote, "Study music is coming soon", "Free lofi and focus music for reading will live here.")
    }
}
