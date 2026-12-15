package com.shelfscout.ui.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.music.MusicMood
import com.shelfscout.domain.music.PlaylistLoadState
import com.shelfscout.music.playback.MusicPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Holds the playlist (fetched from the manifest) and the selected mood for the Music screen. */
class MusicViewModel : ViewModel() {
    private val repository = ServiceLocator.playlistRepository()

    private val _playlist = MutableStateFlow<PlaylistLoadState>(PlaylistLoadState.Loading)
    val playlist: StateFlow<PlaylistLoadState> = _playlist.asStateFlow()

    private val _mood = MutableStateFlow<MusicMood?>(null)
    val mood: StateFlow<MusicMood?> = _mood.asStateFlow()

    /** Shared playback state, read by the Music screen, mini-player and Now Playing. */
    val player = MusicPlayer.state

    /** Current Wi-Fi-only setting, read at the moment the user presses play. */
    val wifiOnly: Boolean get() = ServiceLocator.settings.value.musicWifiOnly

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _playlist.value = PlaylistLoadState.Loading
            _playlist.value = repository.load()
        }
    }

    fun selectMood(mood: MusicMood?) {
        _mood.value = mood
    }
}
