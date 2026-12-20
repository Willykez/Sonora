package com.example

import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.MediaKind
import com.example.data.metadata.M3uPlaylistCodec
import com.example.data.scanner.DuplicateDetector
import com.example.feature.lyrics.LrcParser
import com.example.playback.subtitles.SubtitleParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParsersAndDuplicatesUnitTest {

    // --- LRC Parser ---

    @Test
    fun `lrc parser handles multi timestamps and offset tag`() {
        val raw = """
            [offset:+500]
            [00:10.50][00:30.00]Chorus line
            [00:15.25]Verse line
        """.trimIndent()
        val parsed = LrcParser.parse(raw)
        assertTrue(parsed.isSynced)
        assertEquals(500L, parsed.offsetMs)
        assertEquals(3, parsed.lines.size)
        assertEquals("Chorus line", parsed.lines[0].text)
        assertEquals(10_500L, parsed.lines[0].startTimeMs)
        assertEquals(15_250L, parsed.lines[1].startTimeMs)
        assertEquals(30_000L, parsed.lines[2].startTimeMs)
        assertEquals(1, LrcParser.findActiveLineIndex(parsed.lines, 16_000L, 0L))
        assertEquals(2, LrcParser.findActiveLineIndex(parsed.lines, 29_600L, 500L))
    }

    @Test
    fun `lrc parser falls back cleanly on plain text and rejects oversized input`() {
        val plain = LrcParser.parse("First line\nSecond line")
        assertFalse(plain.isSynced)
        assertEquals(2, plain.lines.size)

        val oversized = "A".repeat(600_000)
        val rejected = LrcParser.parse(oversized)
        assertTrue(rejected.lines.isEmpty())
    }

    // --- Subtitle Parser ---

    @Test
    fun `subtitle parser parses srt strips html tags and skips invalid blocks`() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,500
            <i>Hello</i> SONORA

            2
            00:00:05,000 --> 00:00:04,000
            Invalid reversed timing

            3
            malformed --> line
            Ignored
        """.trimIndent()
        val cues = SubtitleParser.parse(srt, "srt")
        assertEquals(1, cues.size)
        assertEquals("Hello SONORA", cues[0].text)
        assertNotNull(SubtitleParser.findActiveCue(cues, 2_000L, 0L))
        assertNull(SubtitleParser.findActiveCue(cues, 5_000L, 0L))
        // Offset shifts lookup safely
        assertNotNull(SubtitleParser.findActiveCue(cues, 4_000L, 1_000L))
    }

    @Test
    fun `subtitle parser parses vtt and ass formats`() {
        val vtt = """
            WEBVTT

            00:02.000 --> 00:04.250 align:center
            WebVTT cue
        """.trimIndent()
        val vttCues = SubtitleParser.parse(vtt, "vtt")
        assertEquals(1, vttCues.size)
        assertEquals(2_000L, vttCues[0].startTimeMs)
        assertEquals(4_250L, vttCues[0].endTimeMs)

        val ass = """
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:05.10,0:00:08.60,Default,,0,0,0,,{\i1}Line one\NLine two
        """.trimIndent()
        val assCues = SubtitleParser.parse(ass, "ass")
        assertEquals(1, assCues.size)
        assertEquals("Line one\nLine two", assCues[0].text)
        assertEquals(5_100L, assCues[0].startTimeMs)
    }

    // --- Duplicate Detector ---

    @Test
    fun `duplicate detector groups matching tracks and computes reclaimable bytes`() = runTest {
        val items = listOf(
            fakeMedia(id = 1L, title = "Midnight City", artist = "Synth Artist", durationMs = 240_000L, sizeBytes = 40_000_000L),
            fakeMedia(id = 2L, title = "midnight city!", artist = "Synth-Artist", durationMs = 240_500L, sizeBytes = 10_000_000L),
            fakeMedia(id = 3L, title = "Unique Track", artist = "Other", durationMs = 180_000L, sizeBytes = 5_000_000L)
        )
        val groups = DuplicateDetector.detect(items)
        assertEquals(1, groups.size)
        assertEquals(2, groups[0].items.size)
        assertEquals(10_000_000L, groups[0].reclaimableBytes)
    }

    // --- M3U Export Sanitization ---

    @Test
    fun `m3u export sanitizes newlines in playlist name and metadata`() {
        val track = fakeMedia(id = 10L, title = "Track\r\nTitle", artist = "Artist\nName", durationMs = 125_000L, sizeBytes = 1000L)
        val m3u = M3uPlaylistCodec.export("My\nPlaylist", listOf(track))
        assertTrue(m3u.startsWith("#EXTM3U"))
        assertTrue(m3u.contains("#PLAYLIST:My Playlist"))
        assertTrue(m3u.contains("#EXTINF:125,Artist Name - Track Title"))
        assertTrue(m3u.contains(track.contentUri))
    }

    private fun fakeMedia(
        id: Long,
        title: String,
        artist: String,
        durationMs: Long,
        sizeBytes: Long
    ) = MediaItemModel(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = title,
        displayName = "$title.flac",
        artist = artist,
        album = "Test Album",
        albumId = 1L,
        genre = "Electronic",
        folderPath = "/Music",
        folderName = "Music",
        kind = MediaKind.AUDIO,
        mimeType = "audio/flac",
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        bitrate = 1411,
        sampleRate = 48000,
        width = 0,
        height = 0,
        dateAddedSec = id,
        artworkUri = null
    )
}
