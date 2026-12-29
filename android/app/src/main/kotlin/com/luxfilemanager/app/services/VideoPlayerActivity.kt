package com.luxfilemanager.app.services

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.io.File
import kotlin.math.abs

/**
 * Hardware-accelerated native Media3 video player launched from Flutter.
 * Supports brightness/volume/seek gestures, speed cycle, fullscreen toggle, and PiP.
 */
@OptIn(UnstableApi::class)
class VideoPlayerActivity : Activity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var hudView: TextView
    private var isLandscape = false
    private var speedIndex = 2
    private val speeds = floatArrayOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val path = intent.getStringExtra("path").orEmpty()
        val title = intent.getStringExtra("title").orEmpty().ifBlank { "Video" }
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        playerView = PlayerView(this).apply {
            setShowSubtitleButton(true)
            setShowFastForwardButton(true)
            setShowRewindButton(true)
        }
        root.addView(playerView, FrameLayout.LayoutParams(-1, -1))

        hudView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(40, 20, 40, 20)
            setBackgroundColor(0xAA000000.toInt())
            visibility = View.GONE
        }
        root.addView(hudView, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0x66000000)
            setPadding(24, 36, 24, 20)
        }
        val backBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_revert)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(Color.WHITE)
            setOnClickListener { finish() }
        }
        val titleTv = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 16f
            maxLines = 1
            setPadding(20, 0, 20, 0)
        }
        val speedBtn = TextView(this).apply {
            text = "1.0x"
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(24, 12, 24, 12)
            setOnClickListener {
                speedIndex = (speedIndex + 1) % speeds.size
                val sp = speeds[speedIndex]
                player?.setPlaybackSpeed(sp)
                text = "${sp}x"
                showHud("Speed ${sp}x")
            }
        }
        val rotateBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_rotate)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(Color.WHITE)
            setOnClickListener {
                isLandscape = !isLandscape
                requestedOrientation = if (isLandscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
        val pipBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_view)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(Color.WHITE)
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching {
                        enterPictureInPictureMode(
                            PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                        )
                    }
                }
            }
        }
        topBar.addView(backBtn)
        topBar.addView(titleTv, LinearLayout.LayoutParams(0, -2, 1f))
        topBar.addView(speedBtn)
        topBar.addView(rotateBtn)
        topBar.addView(pipBtn)
        root.addView(topBar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        var startX = 0f
        var startY = 0f
        var gestureMode = 0 // 0=none, 1=vertical, 2=seek
        var startVol = 0
        var startBright = 0.5f
        var startPosMs = 0L
        var seekTargetMs = 0L
        playerView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x; startY = event.y; gestureMode = 0
                    startVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    startBright = window.attributes.screenBrightness.let { if (it < 0f) 0.5f else it }
                    startPosMs = player?.currentPosition ?: 0L
                    seekTargetMs = startPosMs
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - startX
                    val dy = startY - event.y
                    if (gestureMode == 0 && abs(dy) > 40f && abs(dy) > abs(dx) * 1.4f) {
                        gestureMode = 1
                    } else if (gestureMode == 0 && abs(dx) > 48f && abs(dx) > abs(dy) * 1.4f) {
                        gestureMode = 2
                    }
                    when (gestureMode) {
                        1 -> {
                            val frac = dy / v.height.coerceAtLeast(1)
                            if (startX < v.width / 2f) {
                                val b = (startBright + frac * 1.2f).coerceIn(0.05f, 1.0f)
                                window.attributes = window.attributes.apply { screenBrightness = b }
                                showHud("Brightness ${(b * 100).toInt()}%")
                            } else {
                                val nv = (startVol + (frac * maxVol * 1.8f).toInt()).coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nv, 0)
                                showHud("Volume ${nv * 100 / maxVol}%")
                            }
                            true
                        }
                        2 -> {
                            val dur = (player?.duration ?: 0L).coerceAtLeast(0L)
                            if (dur > 0L) {
                                val deltaMs = ((dx / v.width.coerceAtLeast(1)) * 90_000f).toLong()
                                seekTargetMs = (startPosMs + deltaMs).coerceIn(0L, dur)
                                val sec = seekTargetMs / 1000L
                                val min = sec / 60L
                                val rem = sec % 60L
                                showHud("Seek %d:%02d".format(min, rem))
                                true
                            } else false
                        }
                        else -> false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (gestureMode == 2 && event.action == MotionEvent.ACTION_UP) {
                        player?.seekTo(seekTargetMs)
                    }
                    val consumed = gestureMode != 0
                    gestureMode = 0
                    consumed
                }
                else -> false
            }
        }

        setContentView(root)

        if (path.isNotBlank()) {
            val exo = ExoPlayer.Builder(this).build()
            val uri = if (path.startsWith("content://")) Uri.parse(path) else Uri.fromFile(File(path))
            exo.setMediaItem(MediaItem.fromUri(uri))
            exo.prepare()
            exo.playWhenReady = true
            player = exo
            playerView.player = exo
        }
    }

    private fun showHud(msg: String) {
        hudView.text = msg
        hudView.visibility = View.VISIBLE
        hudView.removeCallbacks(hideHudRunnable)
        hudView.postDelayed(hideHudRunnable, 900)
    }

    private val hideHudRunnable = Runnable { hudView.visibility = View.GONE }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}
