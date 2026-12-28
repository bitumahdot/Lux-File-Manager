package com.luxfilemanager.feature.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.luxfilemanager.domain.usecase.FileFormatter
import kotlinx.coroutines.delay
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    videoPath: String,
    videoTitle: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    val exoPlayer = remember(videoPath) {
        ExoPlayer.Builder(context).build().apply {
            val uri = if (videoPath.startsWith("content://")) Uri.parse(videoPath) else Uri.fromFile(File(videoPath))
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var currentPos by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var showControls by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var hudText by remember { mutableStateOf<String?>(null) }
    var hudIcon by remember { mutableStateOf<String>("") }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var showSpeedSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val pos = exoPlayer.currentPosition
            val mime = if (uri.toString().endsWith(".vtt", true)) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
            val subConfig = MediaItem.SubtitleConfiguration.Builder(uri)
                .setMimeType(mime)
                .setLanguage("en")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val baseUri = if (videoPath.startsWith("content://")) Uri.parse(videoPath) else Uri.fromFile(File(videoPath))
            val item = MediaItem.Builder()
                .setUri(baseUri)
                .setSubtitleConfigurations(listOf(subConfig))
                .build()
            exoPlayer.setMediaItem(item, pos)
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onTracksChanged(newTracks: Tracks) { tracks = newTracks }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                errorMsg = error.localizedMessage ?: "Unable to play this video format."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            duration = exoPlayer.duration.coerceAtLeast(0L)
            delay(350)
        }
    }

    LaunchedEffect(hudText) {
        if (hudText != null) {
            delay(950)
            hudText = null
        }
    }

    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying && !showSpeedSheet && !showAudioSheet && !showSubtitleSheet) {
            delay(3800)
            showControls = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(controlsLocked) {
                detectTapGestures(
                    onTap = { showControls = !showControls },
                    onDoubleTap = { offset ->
                        if (controlsLocked) return@detectTapGestures
                        if (offset.x < size.width / 2f) {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(target)
                            hudIcon = "seek"; hudText = "-10s"
                        } else {
                            val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
                            exoPlayer.seekTo(target)
                            hudIcon = "seek"; hudText = "+10s"
                        }
                    }
                )
            }
            .pointerInput(controlsLocked) {
                if (controlsLocked) return@pointerInput
                var horizontalDelta = 0f
                var isHorizontal = false
                var startX = 0f
                detectDragGestures(
                    onDragStart = { offset ->
                        startX = offset.x
                        horizontalDelta = 0f
                        isHorizontal = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (!isHorizontal && kotlin.math.abs(dragAmount.x) > kotlin.math.abs(dragAmount.y) * 1.3f) {
                            isHorizontal = true
                        }
                        if (isHorizontal) {
                            horizontalDelta += dragAmount.x
                            val sec = (horizontalDelta / 18f).toLong()
                            hudIcon = "seek"
                            hudText = if (sec >= 0) "+${sec}s" else "${sec}s"
                        } else {
                            val fraction = -dragAmount.y / size.height.coerceAtLeast(1)
                            if (startX < size.width / 2f) {
                                // Left half: Brightness
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    val base = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                    val updated = (base + fraction * 1.4f).coerceIn(0.05f, 1.0f)
                                    lp.screenBrightness = updated
                                    win.attributes = lp
                                    hudIcon = "brightness"
                                    hudText = "Brightness ${(updated * 100).toInt()}%"
                                }
                            } else {
                                // Right half: Volume
                                val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val deltaVol = (fraction * maxVolume * 2.2f).toInt()
                                if (deltaVol != 0) {
                                    val targetVol = (currentVol + deltaVol).coerceIn(0, maxVolume)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    hudIcon = "volume"
                                    hudText = "Volume ${(targetVol * 100 / maxVolume)}%"
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        if (isHorizontal) {
                            val deltaMillis = (horizontalDelta / 18f).toLong() * 1000L
                            val target = (exoPlayer.currentPosition + deltaMillis)
                                .coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
                            exoPlayer.seekTo(target)
                        }
                    }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Gesture HUD Pill
        AnimatedVisibility(visible = hudText != null, modifier = Modifier.align(Alignment.Center)) {
            Surface(shape = RoundedCornerShape(22.dp), color = Color.Black.copy(alpha = 0.72f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when (hudIcon) {
                            "brightness" -> Icons.Rounded.BrightnessMedium
                            "volume" -> Icons.Rounded.VolumeUp
                            else -> Icons.Rounded.Forward10
                        },
                        contentDescription = null,
                        tint = Color.White
                    )
                    Text(
                        text = hudText.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        // Error overlay
        errorMsg?.let { msg ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.8f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Playback Error", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(msg, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Overlay Controls
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.65f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.75f)
                            )
                        )
                    )
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Text(
                        text = videoTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { controlsLocked = !controlsLocked }) {
                        Icon(
                            if (controlsLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Lock controls",
                            tint = Color.White
                        )
                    }
                    if (!controlsLocked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        IconButton(onClick = {
                            runCatching {
                                val params = PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .build()
                                activity?.enterPictureInPictureMode(params)
                            }
                        }) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in picture", tint = Color.White)
                        }
                    }
                }

                // Center Play Controls
                if (!controlsLocked) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Back 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier
                                .size(70.dp)
                                .clickable { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(duration)) },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }
                }

                // Bottom Bar
                if (!controlsLocked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Slider(
                            value = currentPos.coerceIn(0L, duration.coerceAtLeast(1L)).toFloat(),
                            onValueChange = { exoPlayer.seekTo(it.toLong()) },
                            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color(0xFF0A84FF),
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${FileFormatter.formatDuration(currentPos)} / ${FileFormatter.formatDuration(duration)}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row {
                                IconButton(onClick = { showSpeedSheet = true }) {
                                    Icon(Icons.Rounded.Speed, contentDescription = "Speed", tint = Color.White)
                                }
                                IconButton(onClick = { showAudioSheet = true }) {
                                    Icon(Icons.Rounded.Audiotrack, contentDescription = "Audio track", tint = Color.White)
                                }
                                IconButton(onClick = { showSubtitleSheet = true }) {
                                    Icon(Icons.Rounded.Subtitles, contentDescription = "Subtitles", tint = Color.White)
                                }
                                IconButton(onClick = {
                                    isFullscreen = !isFullscreen
                                    activity?.requestedOrientation = if (isFullscreen) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                    }
                                }) {
                                    Icon(
                                        if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                        contentDescription = "Fullscreen",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSpeedSheet) {
        SpeedPickerSheet(
            currentSpeed = playbackSpeed,
            onSelect = {
                playbackSpeed = it
                exoPlayer.setPlaybackSpeed(it)
                showSpeedSheet = false
            },
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showAudioSheet) {
        TrackPickerSheet(
            title = "Audio Track",
            tracks = tracks,
            trackType = C.TRACK_TYPE_AUDIO,
            onSelect = { group, idx ->
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, idx))
                    .build()
                showAudioSheet = false
            },
            onDisable = null,
            onLoadExternal = null,
            onDismiss = { showAudioSheet = false }
        )
    }

    if (showSubtitleSheet) {
        TrackPickerSheet(
            title = "Subtitles",
            tracks = tracks,
            trackType = C.TRACK_TYPE_TEXT,
            onSelect = { group, idx ->
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, idx))
                    .build()
                showSubtitleSheet = false
            },
            onDisable = {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                showSubtitleSheet = false
            },
            onLoadExternal = {
                showSubtitleSheet = false
                subtitlePicker.launch(arrayOf("*/*"))
            },
            onDismiss = { showSubtitleSheet = false }
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedPickerSheet(
    currentSpeed: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text("Playback Speed", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(speed) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = kotlin.math.abs(currentSpeed - speed) < 0.05f, onClick = { onSelect(speed) })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${speed}x", style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
private fun TrackPickerSheet(
    title: String,
    tracks: Tracks,
    trackType: Int,
    onSelect: (Tracks.Group, Int) -> Unit,
    onDisable: (() -> Unit)?,
    onLoadExternal: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val matchingGroups = tracks.groups.filter { it.type == trackType }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            if (onDisable != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDisable)
                        .padding(vertical = 12.dp)
                ) { Text("Off", style = MaterialTheme.typography.bodyLarge) }
            }
            if (matchingGroups.isEmpty()) {
                Text("No embedded tracks detected.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                matchingGroups.forEachIndexed { gIdx, group ->
                    for (tIdx in 0 until group.length) {
                        val fmt = group.getTrackFormat(tIdx)
                        val label = fmt.label ?: fmt.language?.uppercase() ?: "Track ${gIdx + 1}.${tIdx + 1}"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(group, tIdx) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = group.isTrackSelected(tIdx), onClick = { onSelect(group, tIdx) })
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            if (onLoadExternal != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Load external subtitle (.srt / .vtt)",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clickable(onClick = onLoadExternal)
                        .padding(vertical = 10.dp)
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
