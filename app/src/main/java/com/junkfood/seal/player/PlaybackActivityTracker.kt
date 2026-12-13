package com.junkfood.seal.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates foreground video playback and background audio playback so:
 * 1) Non-critical dialogs (like update reminders) do not interrupt active viewing.
 * 2) Video and audio players never play overlapping sound simultaneously.
 * 3) Picture-in-Picture state is tracked for smooth lifecycle transitions.
 */
object PlaybackActivityTracker {
    private val mutableIsVideoPlaying = MutableStateFlow(false)
    val isVideoPlaying: StateFlow<Boolean> = mutableIsVideoPlaying.asStateFlow()

    private val mutableIsInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = mutableIsInPipMode.asStateFlow()

    @Volatile private var activeVideoPauseHandler: (() -> Unit)? = null

    fun setVideoPlaying(playing: Boolean) {
        mutableIsVideoPlaying.value = playing
    }

    fun setInPipMode(inPip: Boolean) {
        mutableIsInPipMode.value = inPip
    }

    fun registerActiveVideoPauseHandler(handler: (() -> Unit)?) {
        activeVideoPauseHandler = handler
    }

    fun notifyVideoStarted(pauseAudio: () -> Unit) {
        mutableIsVideoPlaying.value = true
        runCatching { pauseAudio() }
    }

    fun notifyAudioStarted() {
        runCatching { activeVideoPauseHandler?.invoke() }
        mutableIsVideoPlaying.value = false
    }
}
