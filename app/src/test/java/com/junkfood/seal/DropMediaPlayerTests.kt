package com.junkfood.seal

import com.junkfood.seal.player.MediaErrorKind
import com.junkfood.seal.player.MediaKind
import com.junkfood.seal.player.PlayableTrack
import com.junkfood.seal.player.PlaybackActivityTracker
import com.junkfood.seal.player.PlaybackRepository
import com.junkfood.seal.ui.common.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DropMediaPlayerTests {

    @Test
    fun `buildOrderedPlaylist places candidates first and tracks active index accurately`() {
        val t1 = PlayableTrack(path = "/storage/v1.mp4", title = "V1", isAudio = false)
        val t2 = PlayableTrack(path = "/storage/v2.mp4", title = "V2", isAudio = false)
        val t3 = PlayableTrack(path = "/storage/v3.mp4", title = "V3", isAudio = false)

        val result = PlaybackRepository.buildOrderedPlaylist(t2, listOf(t1, t2, t3))
        assertEquals(3, result.tracks.size)
        assertEquals(1, result.currentIndex)
        assertEquals("/storage/v2.mp4", result.tracks[result.currentIndex].path)
    }

    @Test
    fun `buildOrderedPlaylist deduplicates identical paths and handles single item`() {
        val current = PlayableTrack(path = "/music/song.mp3", title = "Song", isAudio = true)
        val result = PlaybackRepository.buildOrderedPlaylist(current, listOf(current))
        assertEquals(1, result.tracks.size)
        assertEquals(0, result.currentIndex)
    }

    @Test
    fun `nextIndex and previousIndex handle boundaries and repeat wrapAround`() {
        assertEquals(1, PlaybackRepository.nextIndex(0, 3, wrapAround = false))
        assertNull(PlaybackRepository.nextIndex(2, 3, wrapAround = false))
        assertEquals(0, PlaybackRepository.nextIndex(2, 3, wrapAround = true))

        assertEquals(1, PlaybackRepository.previousIndex(2, 3, wrapAround = false))
        assertNull(PlaybackRepository.previousIndex(0, 3, wrapAround = false))
        assertEquals(2, PlaybackRepository.previousIndex(0, 3, wrapAround = true))

        assertNull(PlaybackRepository.nextIndex(0, 0, wrapAround = true))
    }

    @Test
    fun `shouldResumeFromPosition ignores short starts and completed tails`() {
        assertFalse(PlaybackRepository.shouldResumeFromPosition(savedPositionMs = 1200L, durationMs = 60_000L))
        assertTrue(PlaybackRepository.shouldResumeFromPosition(savedPositionMs = 25_000L, durationMs = 60_000L))
        assertFalse(PlaybackRepository.shouldResumeFromPosition(savedPositionMs = 58_500L, durationMs = 60_000L))
        assertTrue(PlaybackRepository.shouldResumeFromPosition(savedPositionMs = 12_000L, durationMs = 0L))
    }

    @Test
    fun `large files over 4GB and multi-hour durations format accurately`() {
        val fiveGb = 5L * 1024L * 1024L * 1024L + (512L * 1024L * 1024L)
        assertEquals("5.50 GB", PlaybackRepository.formatFileSize(fiveGb))
        assertEquals("1:05:09", PlaybackRepository.formatDurationMs(3909_000L))
        assertEquals("0:42", PlaybackRepository.formatDurationMs(42_000L))
        assertEquals("0:00", PlaybackRepository.formatDurationMs(-10L))
    }

    @Test
    fun `classifyFileExtension handles media types and URL fragments`() {
        assertEquals(MediaKind.VIDEO, PlaybackRepository.classifyFileExtension("/dl/movie.MKV"))
        assertEquals(MediaKind.AUDIO, PlaybackRepository.classifyFileExtension("/dl/podcast.opus?t=1"))
        assertEquals(MediaKind.AUDIO, PlaybackRepository.classifyExtensionString("flac"))
        assertEquals(MediaKind.IMAGE, PlaybackRepository.classifyExtensionString("webp"))
        assertEquals(MediaKind.OTHER, PlaybackRepository.classifyFileExtension("/dl/readme.txt"))
    }

    @Test
    fun `classifyPlaybackError maps missing unsupported and corrupt states accurately`() {
        assertEquals(
            MediaErrorKind.FILE_MISSING,
            PlaybackRepository.classifyPlaybackError(fileExists = false, errorMessage = "anything"),
        )
        assertEquals(
            MediaErrorKind.UNSUPPORTED_FORMAT,
            PlaybackRepository.classifyPlaybackError(
                fileExists = true,
                errorMessage = "MediaCodecVideoRenderer error: decoder failed",
            ),
        )
        assertEquals(
            MediaErrorKind.CORRUPT_OR_UNREADABLE,
            PlaybackRepository.classifyPlaybackError(
                fileExists = true,
                errorMessage = "Malformed atom header",
            ),
        )
    }

    @Test
    fun `PlaybackActivityTracker prevents overlapping audio and video sessions`() {
        var audioPaused = false
        var videoPaused = false
        PlaybackActivityTracker.registerActiveVideoPauseHandler { videoPaused = true }

        PlaybackActivityTracker.notifyVideoStarted { audioPaused = true }
        assertTrue(audioPaused)
        assertTrue(PlaybackActivityTracker.isVideoPlaying.value)

        PlaybackActivityTracker.notifyAudioStarted()
        assertTrue(videoPaused)
        assertFalse(PlaybackActivityTracker.isVideoPlaying.value)

        PlaybackActivityTracker.setInPipMode(true)
        assertTrue(PlaybackActivityTracker.isInPipMode.value)
        PlaybackActivityTracker.setInPipMode(false)
        assertFalse(PlaybackActivityTracker.isInPipMode.value)
        PlaybackActivityTracker.registerActiveVideoPauseHandler(null)
    }

    @Test
    fun `audio notification intent action routes directly to audio player`() {
        val route = MainActivity.resolveShortcutRoute(MainActivity.ACTION_OPEN_AUDIO_PLAYER)
        assertEquals(Route.audioPlayerRoute(), route)
    }
}
