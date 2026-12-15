package com.shelfscout.domain.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistParserTest {

    private val sample = """
        {
          "version": 1,
          "tracks": [
            {
              "title": "Sample One",
              "artist": "Made Up Artist",
              "album": "Sample Album",
              "durationSec": 120,
              "coverUrl": "https://example.com/cover.jpg",
              "tags": ["lofi", "rain"],
              "license": "CC0",
              "sourceUrl": "https://example.com/one",
              "audioUrl": "https://example.com/one.mp3"
            },
            {
              "title": "Sample Two",
              "artist": "Another Artist",
              "license": "CC BY 4.0",
              "sourceUrl": "https://example.com/two",
              "audioUrl": "https://example.com/two.mp3",
              "unknownFutureField": true
            }
          ]
        }
    """.trimIndent()

    @Test
    fun parsesAllFieldsAndIgnoresUnknownKeys() {
        val tracks = PlaylistParser.parse(sample).tracks
        assertEquals(2, tracks.size)
        assertEquals("Sample One", tracks[0].title)
        assertEquals(120, tracks[0].durationSec)
        assertEquals(listOf("lofi", "rain"), tracks[0].tags)
        assertEquals(null, tracks[1].album)
        assertTrue(tracks[1].tags.isEmpty())
    }

    @Test
    fun emptyTrackListIsEmptyState() {
        val tracks = PlaylistParser.parseValid("""{"version":1,"tracks":[]}""")
        assertTrue(tracks.isEmpty())
        assertEquals(PlaylistLoadState.Empty, playlistStateFor(tracks))
    }

    @Test
    fun nonEmptyTrackListIsLoaded() {
        val state = playlistStateFor(PlaylistParser.parseValid(sample))
        assertEquals(2, (state as PlaylistLoadState.Loaded).tracks.size)
    }

    @Test
    fun dropsEntriesWithoutLicenceOrHttpsLinks() {
        val text = """
            {"tracks":[
              {"title":"Good","artist":"A","license":"CC0","sourceUrl":"https://example.com/a","audioUrl":"https://example.com/a.mp3"},
              {"title":"No licence","artist":"A","license":"","sourceUrl":"https://example.com/b","audioUrl":"https://example.com/b.mp3"},
              {"title":"Plain http","artist":"A","license":"CC0","sourceUrl":"http://example.com/c","audioUrl":"https://example.com/c.mp3"},
              {"title":"Missing audio","artist":"A","license":"CC0","sourceUrl":"https://example.com/d"}
            ]}
        """.trimIndent()
        val tracks = PlaylistParser.parseValid(text)
        assertEquals(listOf("Good"), tracks.map { it.title })
    }

    @Test
    fun malformedJsonThrows() {
        var threw = false
        try {
            PlaylistParser.parse("{ not json")
        } catch (e: Exception) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun isUsableRejectsBlankTitle() {
        val track = MusicTrack(title = " ", artist = "A", license = "CC0", sourceUrl = "https://example.com", audioUrl = "https://example.com/x.mp3")
        assertFalse(PlaylistParser.isUsable(track))
    }
}
