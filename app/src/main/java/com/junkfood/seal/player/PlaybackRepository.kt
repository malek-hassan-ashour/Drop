package com.junkfood.seal.player

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.util.FileUtil.getFileProvider
import com.junkfood.seal.util.FileUtil.getFileSize
import java.io.File
import java.util.Locale
import kotlinx.serialization.Serializable

enum class MediaKind {
    VIDEO,
    AUDIO,
    IMAGE,
    ARCHIVE,
    APK,
    OTHER,
}

enum class MediaErrorKind {
    FILE_MISSING,
    UNSUPPORTED_FORMAT,
    CORRUPT_OR_UNREADABLE,
    UNKNOWN,
}

data class LocalMediaMetadata(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long = 0L,
    val embeddedArtwork: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LocalMediaMetadata) return false
        return title == other.title &&
            artist == other.artist &&
            album == other.album &&
            durationMs == other.durationMs &&
            embeddedArtwork.contentEquals(other.embeddedArtwork)
    }

    override fun hashCode(): Int {
        var result = title?.hashCode() ?: 0
        result = 31 * result + (artist?.hashCode() ?: 0)
        result = 31 * result + (album?.hashCode() ?: 0)
        result = 31 * result + durationMs.hashCode()
        result = 31 * result + (embeddedArtwork?.contentHashCode() ?: 0)
        return result
    }
}

data class PlaylistBuildResult(
    val tracks: List<PlayableTrack>,
    val currentIndex: Int,
)

@Serializable
data class PlayableTrack(
    val path: String,
    val title: String,
    val artist: String = "",
    val artworkUrl: String? = null,
    val isAudio: Boolean = false,
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
)

@Serializable
data class PersistedAudioQueue(
    val tracks: List<PlayableTrack> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
)

object PlaybackRepository {
    private val videoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "ts", "flv")
    private val audioExts = setOf("mp3", "m4a", "opus", "aac", "ogg", "flac", "wav", "wma")
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
    private val apkExts = setOf("apk", "apks", "xapk")

    fun extractExtension(path: String): String {
        if (path.startsWith("content://")) {
            val uri = Uri.parse(path)
            val docExt =
                runCatching { DocumentFile.fromSingleUri(context, uri)?.name }
                    .getOrNull()
                    ?.substringAfterLast('.', "")
                    ?.lowercase(Locale.ROOT)
                    .orEmpty()
            if (docExt.isNotBlank()) return docExt
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            return mimeType
                ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                ?.lowercase(Locale.ROOT)
                .orEmpty()
        }
        val clean = path.substringBefore('?').substringBefore('#')
        return clean.substringAfterLast('.', "").lowercase(Locale.ROOT)
    }

    fun classifyExtensionString(ext: String): MediaKind {
        return when (ext.lowercase(Locale.ROOT)) {
            in videoExts -> MediaKind.VIDEO
            in audioExts -> MediaKind.AUDIO
            in imageExts -> MediaKind.IMAGE
            in archiveExts -> MediaKind.ARCHIVE
            in apkExts -> MediaKind.APK
            else -> MediaKind.OTHER
        }
    }

    fun classifyFileExtension(path: String): MediaKind {
        if (path.startsWith("content://")) {
            return classifyExtensionString(extractExtension(path))
        }
        val clean = path.substringBefore('?').substringBefore('#')
        val ext = clean.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return classifyExtensionString(ext)
    }

    fun isAudioFile(path: String): Boolean = classifyFileExtension(path) == MediaKind.AUDIO

    fun isVideoFile(path: String): Boolean = classifyFileExtension(path) == MediaKind.VIDEO

    fun isFileAvailable(path: String): Boolean {
        if (path.isBlank()) return false
        return runCatching {
            if (path.startsWith("content://")) {
                DocumentFile.fromSingleUri(context, Uri.parse(path))?.exists() == true
            } else {
                File(path).exists()
            }
        }.getOrDefault(false)
    }

    fun resolvePlayableUri(path: String): Uri? {
        if (path.isBlank()) return null
        return runCatching {
            when {
                path.startsWith("content://") -> {
                    val uri = Uri.parse(path)
                    if (DocumentFile.fromSingleUri(context, uri)?.exists() == true) uri else null
                }
                path.startsWith("http://") || path.startsWith("https://") -> Uri.parse(path)
                else -> {
                    val file = File(path)
                    if (file.exists()) {
                        Uri.fromFile(file)
                    } else null
                }
            }
        }.getOrNull()
    }

    fun resolveContentUri(path: String): Uri? {
        if (path.isBlank()) return null
        return runCatching {
            if (path.startsWith("content://")) {
                Uri.parse(path)
            } else {
                val file = File(path)
                if (file.exists()) {
                    FileProvider.getUriForFile(context, context.getFileProvider(), file)
                } else null
            }
        }.getOrNull()
    }

    fun DownloadedVideoInfo.toPlayableTrack(): PlayableTrack {
        val fallbackName =
            if (videoPath.startsWith("content://")) {
                runCatching { DocumentFile.fromSingleUri(context, Uri.parse(videoPath))?.name }
                    .getOrNull()
                    ?.substringBeforeLast('.')
                    .orEmpty()
            } else {
                File(videoPath).nameWithoutExtension
            }
        return PlayableTrack(
            path = videoPath,
            title = videoTitle.ifBlank { fallbackName.ifBlank { "Media" } },
            artist = videoAuthor.ifBlank { extractor },
            artworkUrl = thumbnailUrl.ifBlank { null },
            isAudio = isAudioFile(videoPath),
            sizeBytes = videoPath.getFileSize(),
        )
    }

    fun extractLocalMediaMetadata(path: String): LocalMediaMetadata {
        if (path.isBlank()) return LocalMediaMetadata()
        val retriever = MediaMetadataRetriever()
        return try {
            if (path.startsWith("content://")) {
                retriever.setDataSource(context, Uri.parse(path))
            } else if (File(path).exists()) {
                retriever.setDataSource(path)
            } else {
                return LocalMediaMetadata()
            }
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()
            val artist =
                (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST))
                    ?.trim()
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()
            val dur =
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(0L) ?: 0L
            val art = runCatching { retriever.embeddedPicture }.getOrNull()
            LocalMediaMetadata(
                title = title?.takeIf { it.isNotBlank() },
                artist = artist?.takeIf { it.isNotBlank() },
                album = album?.takeIf { it.isNotBlank() },
                durationMs = dur,
                embeddedArtwork = art,
            )
        } catch (_: Throwable) {
            LocalMediaMetadata()
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Pure ordering builder for deterministic Previous / Next navigation around a current media item.
     */
    fun buildOrderedPlaylist(
        currentTrack: PlayableTrack,
        candidates: List<PlayableTrack>,
        maxSize: Int = 200,
    ): PlaylistBuildResult {
        val merged = (candidates + currentTrack).distinctBy { it.path }.take(maxSize)
        val idx = merged.indexOfFirst { it.path == currentTrack.path }.coerceAtLeast(0)
        return PlaylistBuildResult(tracks = merged, currentIndex = idx)
    }

    fun nextIndex(currentIndex: Int, size: Int, wrapAround: Boolean = false): Int? {
        if (size <= 0 || currentIndex !in 0 until size) return null
        return when {
            currentIndex + 1 < size -> currentIndex + 1
            wrapAround && size > 1 -> 0
            else -> null
        }
    }

    fun previousIndex(currentIndex: Int, size: Int, wrapAround: Boolean = false): Int? {
        if (size <= 0 || currentIndex !in 0 until size) return null
        return when {
            currentIndex - 1 >= 0 -> currentIndex - 1
            wrapAround && size > 1 -> size - 1
            else -> null
        }
    }

    fun shouldResumeFromPosition(savedPositionMs: Long, durationMs: Long): Boolean {
        if (savedPositionMs < 2000L) return false
        if (durationMs > 0L && savedPositionMs >= durationMs - 3000L) return false
        return true
    }

    fun classifyPlaybackError(fileExists: Boolean, errorMessage: String?): MediaErrorKind {
        if (!fileExists) return MediaErrorKind.FILE_MISSING
        val msg = errorMessage.orEmpty().lowercase(Locale.ROOT)
        return when {
            msg.contains("enoent") || msg.contains("file not found") || msg.contains("no such file") ->
                MediaErrorKind.FILE_MISSING
            msg.contains("decoder") ||
                msg.contains("codec") ||
                msg.contains("format") ||
                msg.contains("mime") ||
                msg.contains("unsupported") ||
                msg.contains("unrecognized") -> MediaErrorKind.UNSUPPORTED_FORMAT
            msg.contains("corrupt") || msg.contains("malformed") || msg.contains("io_") ->
                MediaErrorKind.CORRUPT_OR_UNREADABLE
            else -> MediaErrorKind.UNKNOWN
        }
    }

    fun scanUpNextInFolder(
        currentPath: String,
        history: List<DownloadedVideoInfo>,
        audioOnly: Boolean? = null,
    ): List<PlayableTrack> {
        val currentParent =
            if (currentPath.startsWith("content://")) null else File(currentPath).parentFile?.absolutePath
        val fromHistory =
            history
                .filter { info ->
                    val kind = classifyFileExtension(info.videoPath)
                    val matchesType =
                        when (audioOnly) {
                            true -> kind == MediaKind.AUDIO
                            false -> kind == MediaKind.VIDEO
                            null -> kind == MediaKind.VIDEO || kind == MediaKind.AUDIO
                        }
                    matchesType && info.videoPath != currentPath && isFileAvailable(info.videoPath)
                }
                .map { it.toPlayableTrack() }

        val fromFolder =
            if (currentParent != null) {
                File(currentParent)
                    .listFiles()
                    ?.filter { file ->
                        file.isFile &&
                            file.absolutePath != currentPath &&
                            when (audioOnly) {
                                true -> isAudioFile(file.absolutePath)
                                false -> isVideoFile(file.absolutePath)
                                null -> isVideoFile(file.absolutePath) || isAudioFile(file.absolutePath)
                            }
                    }
                    ?.sortedByDescending { it.lastModified() }
                    ?.map { file ->
                        PlayableTrack(
                            path = file.absolutePath,
                            title = file.nameWithoutExtension,
                            artist = file.parentFile?.name.orEmpty(),
                            artworkUrl = null,
                            isAudio = isAudioFile(file.absolutePath),
                            sizeBytes = file.length(),
                        )
                    } ?: emptyList()
            } else emptyList()

        return (fromHistory + fromFolder).distinctBy { it.path }.take(150)
    }

    fun buildPlaylistAround(
        currentPath: String,
        currentTitle: String,
        history: List<DownloadedVideoInfo>,
        audioOnly: Boolean?,
    ): PlaylistBuildResult {
        val historyTrack = history.firstOrNull { it.videoPath == currentPath }?.toPlayableTrack()
        val currentTrack =
            historyTrack
                ?: PlayableTrack(
                    path = currentPath,
                    title =
                        currentTitle.ifBlank {
                            if (currentPath.startsWith("content://")) {
                                runCatching {
                                    DocumentFile.fromSingleUri(context, Uri.parse(currentPath))?.name
                                        ?.substringBeforeLast('.')
                                }.getOrNull().orEmpty().ifBlank { "Media" }
                            } else {
                                File(currentPath).nameWithoutExtension.ifBlank { "Media" }
                            }
                        },
                    artist =
                        if (currentPath.startsWith("content://")) ""
                        else File(currentPath).parentFile?.name.orEmpty(),
                    artworkUrl = null,
                    isAudio = isAudioFile(currentPath),
                    sizeBytes = currentPath.getFileSize(),
                )
        val candidates = scanUpNextInFolder(currentPath, history, audioOnly = audioOnly)
        return buildOrderedPlaylist(currentTrack = currentTrack, candidates = candidates)
    }

    fun formatDurationMs(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}
