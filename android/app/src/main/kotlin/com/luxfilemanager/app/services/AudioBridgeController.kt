package com.luxfilemanager.app.services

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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class AudioBridgeController(
    private val context: Context,
    private val onState: (Map<String, Any?>) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var currentTitle: String = ""
    private var currentPath: String = ""

    init {
        scope.launch {
            while (isActive) {
                controller?.let { c ->
                    if (c.mediaItemCount > 0) emit(c)
                }
                delay(450)
            }
        }
    }

    private fun withController(block: (MediaController) -> Unit) {
        controller?.let(block) ?: run {
            val f = future ?: MediaController.Builder(
                context,
                SessionToken(context, ComponentName(context, AudioPlaybackService::class.java))
            ).buildAsync().also { future = it }
            f.addListener({
                runCatching { f.get() }.onSuccess { c ->
                    controller = c
                    c.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) = emit(c)
                        override fun onPlaybackStateChanged(playbackState: Int) = emit(c)
                    })
                    block(c)
                }
            }, ContextCompat.getMainExecutor(context))
        }
    }

    fun play(path: String, title: String) {
        currentPath = path
        currentTitle = title
        withController { c ->
            val uri = if (path.startsWith("content://")) Uri.parse(path) else Uri.fromFile(File(path))
            val item = MediaItem.Builder()
                .setUri(uri)
                .setMediaId(path)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist("Lux Audio").build())
                .build()
            c.setMediaItem(item)
            c.prepare()
            c.play()
            emit(c)
        }
    }

    fun togglePlay() = withController { if (it.isPlaying) it.pause() else it.play(); emit(it) }
    fun seekTo(ms: Long) = withController { it.seekTo(ms.coerceAtLeast(0L)); emit(it) }
    fun setSpeed(speed: Float) = withController { it.setPlaybackSpeed(speed.coerceIn(0.5f, 2.0f)); emit(it) }
    fun stop() {
        controller?.stop()
        controller?.clearMediaItems()
        currentPath = ""
        currentTitle = ""
        onState(mapOf("active" to false, "isPlaying" to false, "title" to "", "path" to "", "positionMs" to 0L, "durationMs" to 0L, "speed" to 1.0))
    }

    private fun emit(c: MediaController) {
        onState(
            mapOf(
                "active" to (c.mediaItemCount > 0 && currentPath.isNotEmpty()),
                "isPlaying" to c.isPlaying,
                "title" to currentTitle,
                "path" to currentPath,
                "positionMs" to c.currentPosition.coerceAtLeast(0L),
                "durationMs" to c.duration.coerceAtLeast(0L),
                "speed" to c.playbackParameters.speed.toDouble()
            )
        )
    }

    fun dispose() {
        scope.cancel()
        future?.let { MediaController.releaseFuture(it) }
        controller = null
    }
}
