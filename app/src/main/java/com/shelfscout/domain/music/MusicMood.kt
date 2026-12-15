package com.shelfscout.domain.music

/** The mood cards on the Music screen. [tag] is matched case-insensitively against each track's tags. */
enum class MusicMood(val label: String, val tag: String) {
    LofiBeats("Lofi beats", "lofi"),
    RainAndFocus("Rain and focus", "rain"),
    SoftPiano("Soft piano", "piano"),
    Ambient("Ambient", "ambient");

    companion object {
        /** Tracks carrying this mood's tag, in manifest order. [mood] null means every track. */
        fun filter(tracks: List<MusicTrack>, mood: MusicMood?): List<MusicTrack> =
            if (mood == null) tracks else tracks.filter { track ->
                track.tags.any { it.equals(mood.tag, ignoreCase = true) }
            }
    }
}
