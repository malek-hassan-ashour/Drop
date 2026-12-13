package com.junkfood.seal.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class AudioPlayerState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val queue: List<PlayableTrack> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val embeddedArtworkBytes: ByteArray? = null,
    val currentMetadata: LocalMediaMetadata? = null,
    val errorMessage: String? = null,
    val errorKind: MediaErrorKind? = null,
) {
    val currentTrack: PlayableTrack?
        get() = queue.getOrNull(currentIndex)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioPlayerState) return false
        return isConnected == other.isConnected &&
            isPlaying == other.isPlaying &&
            queue == other.queue &&
            currentIndex == other.currentIndex &&
            positionMs == other.positionMs &&
            durationMs == other.durationMs &&
            playbackSpeed == other.playbackSpeed &&
            repeatMode == other.repeatMode &&
            shuffleEnabled == other.shuffleEnabled &&
            embeddedArtworkBytes.contentEquals(other.embeddedArtworkBytes) &&
            currentMetadata == other.currentMetadata &&
            errorMessage == other.errorMessage &&
            errorKind == other.errorKind
    }

    override fun hashCode(): Int {
        var result = isConnected.hashCode()
        result = 31 * result + isPlaying.hashCode()
        result = 31 * result + queue.hashCode()
        result = 31 * result + currentIndex
        result = 31 * result + positionMs.hashCode()
        result = 31 * result + durationMs.hashCode()
        result = 31 * result + playbackSpeed.hashCode()
        result = 31 * result + repeatMode
        result = 31 * result + shuffleEnabled.hashCode()
        result = 31 * result + (embeddedArtworkBytes?.contentHashCode() ?: 0)
        result = 31 * result + (currentMetadata?.hashCode() ?: 0)
        result = 31 * result + (errorMessage?.hashCode() ?: 0)
        result = 31 * result + (errorKind?.hashCode() ?: 0)
        return result
    }
}

class AudioPlayerController(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val json = Json { ignoreUnknownKeys = true }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private val pendingActions = mutableListOf<() -> Unit>()
    private var lastMetadataPath: String? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    init {
        restorePersistedQueue()
        scope.launch {
            while (true) {
                delay(450L)
                mediaController?.let { controller ->
                    if (controller.isConnected) {
                        val pos = controller.currentPosition.coerceAtLeast(0L)
                        val dur = controller.duration.coerceAtLeast(0L)
                        val currentId = controller.currentMediaItem?.mediaId
                        if (controller.isPlaying && !currentId.isNullOrBlank()) {
                            PreferenceUtil.savePlaybackPosition(currentId, pos)
                        }
                        val idx = controller.currentMediaItemIndex
                        _state.update {
                            it.copy(
                                isPlaying = controller.isPlaying,
                                positionMs = pos,
                                durationMs = if (dur > 0L) dur else it.currentMetadata?.durationMs ?: 0L,
                                currentIndex = if (idx in it.queue.indices) idx else it.currentIndex,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun restorePersistedQueue() {
        runCatching {
            val saved = PreferenceUtil.getAudioQueueJson() ?: return
            val restored = json.decodeFromString<PersistedAudioQueue>(saved)
            val validTracks = restored.tracks.filter { PlaybackRepository.isFileAvailable(it.path) }
            if (validTracks.isNotEmpty()) {
                val idx = restored.currentIndex.coerceIn(0, validTracks.lastIndex)
                val track = validTracks[idx]
                _state.update {
                    it.copy(
                        queue = validTracks,
                        currentIndex = idx,
                        positionMs = restored.positionMs,
                    )
                }
                loadLocalMetadataForTrack(track.path)
            }
        }
    }

    private fun persistQueueState(queue: List<PlayableTrack>, index: Int, posMs: Long) {
        runCatching {
            val serialized =
                json.encodeToString(
                    PersistedAudioQueue(
                        tracks = queue.take(100),
                        currentIndex = index.coerceAtLeast(0),
                        positionMs = posMs.coerceAtLeast(0L),
                    )
                )
            PreferenceUtil.saveAudioQueueJson(serialized)
        }
    }

    private fun loadLocalMetadataForTrack(path: String) {
        if (path.isBlank() || lastMetadataPath == path) return
        lastMetadataPath = path
        scope.launch {
            val meta = withContext(Dispatchers.IO) { PlaybackRepository.extractLocalMediaMetadata(path) }
            if (_state.value.currentTrack?.path == path || lastMetadataPath == path) {
                _state.update { current ->
                    val updatedQueue =
                        current.queue.map { item ->
                            if (item.path == path) {
                                item.copy(
                                    artist = item.artist.ifBlank { meta.artist.orEmpty() },
                                    durationMs = if (item.durationMs > 0L) item.durationMs else meta.durationMs,
                                )
                            } else item
                        }
                    current.copy(
                        queue = updatedQueue,
                        embeddedArtworkBytes = meta.embeddedArtwork,
                        currentMetadata = meta,
                        durationMs = if (current.durationMs > 0L) current.durationMs else meta.durationMs,
                    )
                }
            }
        }
    }

    fun ensureConnected(onReady: (() -> Unit)? = null) {
        val existing = mediaController
        if (existing != null && existing.isConnected) {
            onReady?.invoke()
            return
        }
        if (onReady != null) {
            pendingActions.add(onReady)
        }
        if (controllerFuture != null) return

        val token =
            SessionToken(appContext, ComponentName(appContext, AudioPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controllerFuture = null
                    attachListener(controller)
                    val activeMediaId = controller.currentMediaItem?.mediaId
                    if (!activeMediaId.isNullOrBlank()) {
                        loadLocalMetadataForTrack(activeMediaId)
                    }
                    _state.update { current ->
                        val matchedIndex =
                            if (!activeMediaId.isNullOrBlank()) {
                                current.queue.indexOfFirst { it.path == activeMediaId }
                            } else {
                                controller.currentMediaItemIndex
                            }
                        val safeIdx =
                            if (matchedIndex in current.queue.indices) matchedIndex
                            else current.currentIndex
                        current.copy(
                            isConnected = true,
                            isPlaying = controller.isPlaying,
                            shuffleEnabled = controller.shuffleModeEnabled,
                            repeatMode = controller.repeatMode,
                            playbackSpeed = controller.playbackParameters.speed,
                            currentIndex = safeIdx,
                            positionMs =
                                controller.currentPosition.coerceAtLeast(0L).takeIf { p -> p > 0L }
                                    ?: current.positionMs,
                            durationMs =
                                controller.duration.coerceAtLeast(0L).takeIf { d -> d > 0L }
                                    ?: current.durationMs,
                        )
                    }
                    val actions = pendingActions.toList()
                    pendingActions.clear()
                    actions.forEach { it.invoke() }
                }.onFailure {
                    controllerFuture = null
                    pendingActions.clear()
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    private fun attachListener(controller: MediaController) {
        controller.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) {
                        PlaybackActivityTracker.notifyAudioStarted()
                    }
                    _state.update { it.copy(isPlaying = isPlaying) }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val idx = controller.currentMediaItemIndex
                    val newPath = mediaItem?.mediaId ?: _state.value.queue.getOrNull(idx)?.path
                    if (!newPath.isNullOrBlank()) {
                        loadLocalMetadataForTrack(newPath)
                    }
                    _state.update {
                        val safeIdx = if (idx in it.queue.indices) idx else it.currentIndex
                        persistQueueState(it.queue, safeIdx, controller.currentPosition)
                        it.copy(
                            currentIndex = safeIdx,
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = controller.duration.coerceAtLeast(0L),
                            errorMessage = null,
                            errorKind = null,
                        )
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    _state.update {
                        it.copy(
                            durationMs =
                                controller.duration.coerceAtLeast(0L).takeIf { d -> d > 0L }
                                    ?: it.durationMs,
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                        )
                    }
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    _state.update { it.copy(repeatMode = repeatMode) }
                }

                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
                }

                override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                    _state.update { it.copy(playbackSpeed = playbackParameters.speed) }
                }

                override fun onPlayerError(error: PlaybackException) {
                    val path = _state.value.currentTrack?.path.orEmpty()
                    val exists = PlaybackRepository.isFileAvailable(path)
                    val kind = PlaybackRepository.classifyPlaybackError(exists, error.localizedMessage)
                    val msg =
                        when (kind) {
                            MediaErrorKind.FILE_MISSING -> appContext.getString(R.string.drop_missing_file)
                            MediaErrorKind.UNSUPPORTED_FORMAT ->
                                appContext.getString(R.string.drop_player_unsupported_codec)
                            MediaErrorKind.CORRUPT_OR_UNREADABLE,
                            MediaErrorKind.UNKNOWN ->
                                error.localizedMessage
                                    ?: appContext.getString(R.string.drop_player_unsupported_codec)
                        }
                    _state.update {
                        it.copy(isPlaying = false, errorMessage = msg, errorKind = kind)
                    }
                }
            }
        )
    }

    private fun buildMediaItem(track: PlayableTrack, metadata: LocalMediaMetadata? = null): MediaItem? {
        val uri = PlaybackRepository.resolvePlayableUri(track.path) ?: return null
        val builder =
            MediaMetadata.Builder()
                .setTitle(track.title.ifBlank { metadata?.title ?: track.title })
                .setArtist(track.artist.ifBlank { metadata?.artist.orEmpty() })
        track.artworkUrl?.let { builder.setArtworkUri(Uri.parse(it)) }
        metadata?.embeddedArtwork?.let { bytes ->
            builder.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        return MediaItem.Builder()
            .setMediaId(track.path)
            .setUri(uri)
            .setMediaMetadata(builder.build())
            .build()
    }

    fun playSingle(track: PlayableTrack, upNext: List<PlayableTrack> = emptyList()) {
        val built = PlaybackRepository.buildOrderedPlaylist(track, upNext)
        playQueue(built.tracks, built.currentIndex)
    }

    fun playQueue(tracks: List<PlayableTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        PlaybackActivityTracker.notifyAudioStarted()
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val targetTrack = tracks[safeIndex]
        if (!PlaybackRepository.isFileAvailable(targetTrack.path)) {
            _state.update {
                it.copy(
                    queue = tracks,
                    currentIndex = safeIndex,
                    errorMessage = appContext.getString(R.string.drop_missing_file),
                    errorKind = MediaErrorKind.FILE_MISSING,
                )
            }
            return
        }

        lastMetadataPath = null
        _state.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIndex,
                embeddedArtworkBytes = null,
                currentMetadata = null,
                errorMessage = null,
                errorKind = null,
            )
        }
        val savedPos = PreferenceUtil.getPlaybackPosition(targetTrack.path)
        persistQueueState(tracks, safeIndex, savedPos)

        scope.launch {
            val targetMeta =
                withContext(Dispatchers.IO) {
                    PlaybackRepository.extractLocalMediaMetadata(targetTrack.path)
                }
            lastMetadataPath = targetTrack.path
            _state.update {
                it.copy(
                    embeddedArtworkBytes = targetMeta.embeddedArtwork,
                    currentMetadata = targetMeta,
                    durationMs = if (it.durationMs > 0L) it.durationMs else targetMeta.durationMs,
                )
            }

            ensureConnected {
                val controller = mediaController ?: return@ensureConnected
                val mediaItems =
                    tracks.mapIndexedNotNull { idx, track ->
                        buildMediaItem(track, if (idx == safeIndex) targetMeta else null)
                    }
                if (mediaItems.isEmpty()) {
                    _state.update {
                        it.copy(
                            errorMessage = appContext.getString(R.string.file_unavailable),
                            errorKind = MediaErrorKind.FILE_MISSING,
                        )
                    }
                    return@ensureConnected
                }
                val startItemIndex =
                    mediaItems.indexOfFirst { it.mediaId == targetTrack.path }.coerceAtLeast(0)
                val startPos =
                    if (
                        PlaybackRepository.shouldResumeFromPosition(
                            savedPos,
                            targetMeta.durationMs,
                        )
                    ) {
                        savedPos
                    } else 0L
                controller.setMediaItems(mediaItems, startItemIndex, startPos)
                controller.prepare()
                controller.play()
            }
        }
    }

    fun addToQueue(track: PlayableTrack) {
        if (!PlaybackRepository.isFileAvailable(track.path)) return
        val currentQueue = _state.value.queue
        if (currentQueue.isEmpty()) {
            playSingle(track)
            return
        }
        if (currentQueue.any { it.path == track.path }) return
        val updated = currentQueue + track
        _state.update { it.copy(queue = updated) }
        persistQueueState(updated, _state.value.currentIndex.coerceAtLeast(0), _state.value.positionMs)
        val item = buildMediaItem(track) ?: return
        ensureConnected {
            val controller = mediaController ?: return@ensureConnected
            if (controller.mediaItemCount > 0) {
                controller.addMediaItem(item)
            }
        }
    }

    fun togglePlayPause() {
        val current = _state.value
        ensureConnected {
            val controller = mediaController ?: return@ensureConnected
            if (controller.mediaItemCount == 0 && current.queue.isNotEmpty()) {
                playQueue(current.queue, current.currentIndex.coerceAtLeast(0))
                return@ensureConnected
            }
            if (controller.isPlaying) {
                controller.pause()
            } else {
                PlaybackActivityTracker.notifyAudioStarted()
                controller.play()
            }
        }
    }

    fun pauseIfPlaying() {
        val controller = mediaController
        if (controller != null && controller.isConnected && controller.isPlaying) {
            controller.pause()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        ensureConnected {
            mediaController?.seekTo(clamped)
            _state.update { it.copy(positionMs = clamped) }
        }
    }

    fun seekBy(deltaMs: Long) {
        val current = _state.value.positionMs
        val dur = _state.value.durationMs
        val target =
            if (dur > 0L) (current + deltaMs).coerceIn(0L, dur)
            else (current + deltaMs).coerceAtLeast(0L)
        seekTo(target)
    }

    fun next() {
        ensureConnected {
            val controller = mediaController ?: return@ensureConnected
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
                controller.play()
            } else {
                val queue = _state.value.queue
                val nextIdx =
                    PlaybackRepository.nextIndex(
                        currentIndex = _state.value.currentIndex,
                        size = queue.size,
                        wrapAround = true,
                    )
                if (nextIdx != null && nextIdx < controller.mediaItemCount) {
                    controller.seekToDefaultPosition(nextIdx)
                    controller.play()
                }
            }
        }
    }

    fun previous() {
        ensureConnected {
            val controller = mediaController ?: return@ensureConnected
            if (controller.currentPosition > 3000L) {
                controller.seekTo(0L)
            } else if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
                controller.play()
            } else {
                val queue = _state.value.queue
                val prevIdx =
                    PlaybackRepository.previousIndex(
                        currentIndex = _state.value.currentIndex,
                        size = queue.size,
                        wrapAround = controller.repeatMode == Player.REPEAT_MODE_ALL,
                    )
                if (prevIdx != null && prevIdx < controller.mediaItemCount) {
                    controller.seekToDefaultPosition(prevIdx)
                    controller.play()
                } else {
                    controller.seekTo(0L)
                }
            }
        }
    }

    fun skipToIndex(index: Int) {
        val queue = _state.value.queue
        if (index !in queue.indices) return
        PlaybackActivityTracker.notifyAudioStarted()
        ensureConnected {
            val controller = mediaController ?: return@ensureConnected
            if (index < controller.mediaItemCount) {
                controller.seekToDefaultPosition(index)
                controller.play()
            } else {
                playQueue(queue, index)
            }
        }
    }

    fun removeFromQueue(index: Int) {
        val currentList = _state.value.queue.toMutableList()
        if (index !in currentList.indices) return
        currentList.removeAt(index)
        val controller = mediaController
        if (controller != null && controller.isConnected && index < controller.mediaItemCount) {
            controller.removeMediaItem(index)
        }
        val newIndex =
            when {
                currentList.isEmpty() -> -1
                index < _state.value.currentIndex -> _state.value.currentIndex - 1
                index == _state.value.currentIndex ->
                    _state.value.currentIndex.coerceAtMost(currentList.lastIndex)
                else -> _state.value.currentIndex
            }
        _state.update { it.copy(queue = currentList, currentIndex = newIndex) }
        persistQueueState(currentList, newIndex.coerceAtLeast(0), _state.value.positionMs)
    }

    fun toggleShuffle() {
        ensureConnected {
            val controller = mediaController ?: return@ensureConnected
            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        }
    }

    fun cycleRepeatMode() {
        ensureConnected {
            val controller = mediaController ?: return@ensureConnected
            controller.repeatMode =
                when (controller.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        ensureConnected {
            mediaController?.setPlaybackSpeed(speed)
            _state.update { it.copy(playbackSpeed = speed) }
        }
    }

    fun stopService() {
        mediaController?.let { controller ->
            val currentId = controller.currentMediaItem?.mediaId
            if (!currentId.isNullOrBlank()) {
                PreferenceUtil.savePlaybackPosition(currentId, controller.currentPosition)
            }
            controller.stop()
            controller.clearMediaItems()
        }
        _state.update { it.copy(isPlaying = false, positionMs = 0L) }
    }

    fun releaseController() {
        pendingActions.clear()
        mediaController?.release()
        mediaController = null
        controllerFuture = null
        _state.update { it.copy(isConnected = false, isPlaying = false) }
    }
}
