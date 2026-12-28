package com.luxfilemanager.feature.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.luxfilemanager.domain.model.MediaQueueItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class AudioPlayerState(
    val queue: List<MediaQueueItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMillis: Long = 0L,
    val durationMillis: Long = 0L,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
) {
    val currentItem: MediaQueueItem? get() = queue.getOrNull(currentIndex)
    val hasActiveTrack: Boolean get() = currentItem != null
}

@Singleton
class AudioPlayerController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    init {
        scope.launch {
            while (isActive) {
                controller?.let { c ->
                    if (c.isPlaying || c.mediaItemCount > 0) {
                        _state.update {
                            it.copy(
                                isPlaying = c.isPlaying,
                                positionMillis = c.currentPosition.coerceAtLeast(0L),
                                durationMillis = c.duration.coerceAtLeast(0L),
                                currentIndex = c.currentMediaItemIndex.coerceAtLeast(0),
                                repeatMode = c.repeatMode,
                                shuffleEnabled = c.shuffleModeEnabled,
                                playbackSpeed = c.playbackParameters.speed
                            )
                        }
                    }
                }
                delay(400)
            }
        }
    }

    private fun ensureController(onReady: (MediaController) -> Unit) {
        controller?.let { onReady(it); return }
        val existing = controllerFuture
        if (existing != null) {
            existing.addListener({
                runCatching { existing.get() }.getOrNull()?.let {
                    controller = it
                    onReady(it)
                }
            }, ContextCompat.getMainExecutor(context))
            return
        }
        val token = SessionToken(context, ComponentName(context, AudioPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { c ->
                controller = c
                c.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying) }
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        _state.update { it.copy(currentIndex = c.currentMediaItemIndex.coerceAtLeast(0)) }
                    }

                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        _state.update { it.copy(errorMessage = error.localizedMessage ?: "Audio playback error.") }
                    }
                })
                onReady(c)
            }.onFailure { e ->
                _state.update { it.copy(errorMessage = e.message ?: "Unable to connect audio service.") }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun playQueue(items: List<MediaQueueItem>, startIndex: Int = 0) {
        if (items.isEmpty()) return
        val safeStart = startIndex.coerceIn(0, items.lastIndex)
        _state.update { it.copy(queue = items, currentIndex = safeStart, errorMessage = null) }
        ensureController { c ->
            val mediaItems = items.map { item ->
                val uri = when {
                    item.uriString.startsWith("content://") -> Uri.parse(item.uriString)
                    item.path.isNotBlank() -> Uri.fromFile(File(item.path))
                    else -> Uri.parse(item.uriString)
                }
                MediaItem.Builder()
                    .setUri(uri)
                    .setMediaId(item.path.ifBlank { item.uriString })
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(item.title)
                            .setArtist(item.subtitle.ifBlank { "Local Audio" })
                            .build()
                    )
                    .build()
            }
            c.setMediaItems(mediaItems, safeStart, 0L)
            c.prepare()
            c.play()
        }
    }

    fun togglePlayPause() {
        ensureController { c -> if (c.isPlaying) c.pause() else c.play() }
    }

    fun seekTo(millis: Long) {
        ensureController { c -> c.seekTo(millis.coerceAtLeast(0L)) }
        _state.update { it.copy(positionMillis = millis.coerceAtLeast(0L)) }
    }

    fun skipNext() = ensureController { it.seekToNextMediaItem() }
    fun skipPrevious() = ensureController { it.seekToPreviousMediaItem() }
    fun skipToIndex(index: Int) = ensureController { c ->
        if (index in 0 until c.mediaItemCount) {
            c.seekToDefaultPosition(index)
            c.play()
        }
    }

    fun cycleRepeatMode() {
        ensureController { c ->
            val next = when (c.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            c.repeatMode = next
            _state.update { it.copy(repeatMode = next) }
        }
    }

    fun toggleShuffle() {
        ensureController { c ->
            val next = !c.shuffleModeEnabled
            c.shuffleModeEnabled = next
            _state.update { it.copy(shuffleEnabled = next) }
        }
    }

    fun setSpeed(speed: Float) {
        ensureController { c ->
            c.setPlaybackSpeed(speed)
            _state.update { it.copy(playbackSpeed = speed) }
        }
    }

    fun stopAndDismiss() {
        controller?.stop()
        controller?.clearMediaItems()
        _state.update { AudioPlayerState() }
    }
}
