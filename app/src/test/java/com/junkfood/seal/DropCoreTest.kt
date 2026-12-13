package com.junkfood.seal

import com.junkfood.seal.download.classifyDownloadError
import com.junkfood.seal.player.MediaKind
import com.junkfood.seal.player.PlaybackRepository
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DropCoreTest {
    @Test
    fun classifyFileExtension_handlesCommonMediaTypes() {
        assertEquals(MediaKind.VIDEO, PlaybackRepository.classifyFileExtension("/storage/Drop/clip.mp4"))
        assertEquals(MediaKind.VIDEO, PlaybackRepository.classifyFileExtension("/storage/Drop/movie.MKV?t=1"))
        assertEquals(MediaKind.AUDIO, PlaybackRepository.classifyFileExtension("/storage/Drop/song.opus"))
        assertEquals(MediaKind.AUDIO, PlaybackRepository.classifyFileExtension("/storage/Drop/track.m4a"))
        assertEquals(MediaKind.IMAGE, PlaybackRepository.classifyFileExtension("/storage/Drop/thumb.webp"))
        assertEquals(MediaKind.ARCHIVE, PlaybackRepository.classifyFileExtension("/storage/Drop/bundle.zip"))
        assertEquals(MediaKind.APK, PlaybackRepository.classifyFileExtension("/storage/Drop/app.apk"))
        assertEquals(MediaKind.OTHER, PlaybackRepository.classifyFileExtension("/storage/Drop/notes.txt"))
    }

    @Test
    fun formatDurationMs_formatsMinutesAndHours() {
        assertEquals("0:00", PlaybackRepository.formatDurationMs(0L))
        assertEquals("0:45", PlaybackRepository.formatDurationMs(45_000L))
        assertEquals("3:05", PlaybackRepository.formatDurationMs(185_000L))
        assertEquals("1:02:09", PlaybackRepository.formatDurationMs(3_729_000L))
    }

    @Test
    fun classifyDownloadError_mapsFriendlyTitles() {
        val timeoutErr = classifyDownloadError(SocketTimeoutException("Read timed out"))
        assertEquals(R.string.drop_error_network_title, timeoutErr.titleRes)
        assertTrue(timeoutErr.technicalDetails.contains("SocketTimeoutException"))

        val authErr = classifyDownloadError(IllegalStateException("HTTP Error 403: Sign in required"))
        assertEquals(R.string.drop_error_auth_title, authErr.titleRes)

        val storageErr = classifyDownloadError(IllegalStateException("No space left on device (ENOSPC)"))
        assertEquals(R.string.drop_error_storage_title, storageErr.titleRes)
    }
}
