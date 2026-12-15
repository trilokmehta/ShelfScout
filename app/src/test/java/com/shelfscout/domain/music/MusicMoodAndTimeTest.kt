package com.shelfscout.domain.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicMoodAndTimeTest {

    private fun track(title: String, vararg tags: String) = MusicTrack(
        title = title,
        artist = "Made Up Artist",
        tags = tags.toList(),
        license = "CC0",
        sourceUrl = "https://example.com/$title",
        audioUrl = "https://example.com/$title.mp3"
    )

    private val tracks = listOf(
        track("a", "lofi"),
        track("b", "RAIN", "ambient"),
        track("c"),
        track("d", "Lofi")
    )

    @Test
    fun nullMoodKeepsEveryTrackInOrder() {
        assertEquals(listOf("a", "b", "c", "d"), MusicMood.filter(tracks, null).map { it.title })
    }

    @Test
    fun moodMatchesTagCaseInsensitivelyAndKeepsOrder() {
        assertEquals(listOf("a", "d"), MusicMood.filter(tracks, MusicMood.LofiBeats).map { it.title })
        assertEquals(listOf("b"), MusicMood.filter(tracks, MusicMood.RainAndFocus).map { it.title })
        assertEquals(emptyList<String>(), MusicMood.filter(tracks, MusicMood.SoftPiano).map { it.title })
    }

    @Test
    fun sleepTimerEndsAfterChosenMinutes() {
        assertEquals(1_000_000L + 15 * 60_000L, SleepTimer.endsAtMillis(1_000_000L, 15))
        assertEquals(listOf(15, 30, 60), SleepTimer.OPTIONS_MINUTES)
    }

    @Test
    fun remainingTimeNeverNegative() {
        assertEquals(0L, SleepTimer.remainingMillis(endsAtMillis = 100L, nowMillis = 500L))
        assertEquals(400L, SleepTimer.remainingMillis(endsAtMillis = 500L, nowMillis = 100L))
    }

    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("0:00", formatTime(0L))
        assertEquals("0:00", formatTime(-5_000L))
        assertEquals("1:05", formatTime(65_000L))
        assertEquals("29:05", SleepTimer.formatRemaining(29 * 60_000L + 5_000L))
    }

    @Test
    fun formatsHoursWhenOverAnHour() {
        assertEquals("1:02:03", formatTime(3_723_000L))
    }

    @Test
    fun streamPolicyBlocksOfflineAndMobileWhenWifiOnly() {
        assertEquals(StreamDecision.Offline, StreamPolicy.decide(online = false, onWifi = true, wifiOnly = false))
        assertEquals(StreamDecision.WifiOnly, StreamPolicy.decide(online = true, onWifi = false, wifiOnly = true))
        assertEquals(StreamDecision.Allowed, StreamPolicy.decide(online = true, onWifi = false, wifiOnly = false))
        assertEquals(StreamDecision.Allowed, StreamPolicy.decide(online = true, onWifi = true, wifiOnly = true))
        assertNull(StreamPolicy.message(StreamDecision.Allowed))
    }
}
