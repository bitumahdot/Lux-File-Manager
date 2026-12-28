package com.luxfilemanager.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.luxfilemanager.core.motion.luxPressScale
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.LuxIconCircleButton
import com.luxfilemanager.core.ui.LuxPillChip
import com.luxfilemanager.domain.usecase.FileFormatter

/**
 * Sleek Aura Minimal floating mini-player capsule seated directly above the pill nav bar.
 * Zero heavy shadow redraws; thin linear progress bar along bottom edge.
 */
@Composable
fun MiniAudioPlayerBar(
    state: AudioPlayerState,
    onOpenFullPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = state.currentItem ?: return
    val palette = LuxTheme.palette
    val progress = if (state.durationMillis > 0L) {
        (state.positionMillis.toFloat() / state.durationMillis.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val interaction = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .luxPressScale(interaction, pressedScale = 0.98f)
            .border(0.5.dp, palette.navHairline, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onOpenFullPlayer),
        shape = RoundedCornerShape(22.dp),
        color = palette.navSurface,
        shadowElevation = if (palette.isDark) 0.dp else 4.dp
    ) {
        Column {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.audioTint.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.AudioFile,
                        contentDescription = null,
                        tint = palette.audioTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${FileFormatter.formatDuration(state.positionMillis)} / ${FileFormatter.formatDuration(state.durationMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play or pause",
                        tint = palette.inkPrimary
                    )
                }
                IconButton(onClick = onSkipNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = palette.inkPrimary)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close player",
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = palette.accent,
                trackColor = Color.Transparent
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioPlayerScreen(
    state: AudioPlayerState,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSelectQueueIndex: (Int) -> Unit
) {
    val palette = LuxTheme.palette
    val current = state.currentItem
    var showQueueSheet by remember { mutableStateOf(false) }
    val playInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LuxIconCircleButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Minimize player",
                onClick = onDismiss,
                size = 42.dp
            )
            Text(
                text = "Now Playing",
                style = MaterialTheme.typography.titleSmall,
                color = palette.inkSecondary
            )
            LuxIconCircleButton(
                icon = Icons.Rounded.QueueMusic,
                contentDescription = "Open queue",
                onClick = { showQueueSheet = true },
                size = 42.dp
            )
        }

        Spacer(modifier = Modifier.weight(0.55f))

        // Static zero-jank sculptural cover surface
        Surface(
            modifier = Modifier.size(236.dp),
            shape = RoundedCornerShape(32.dp),
            color = palette.surface,
            shadowElevation = if (palette.isDark) 0.dp else 4.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .background(palette.audioTint.copy(alpha = 0.11f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AudioFile,
                        contentDescription = null,
                        tint = palette.audioTint,
                        modifier = Modifier.size(54.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(34.dp))

        Text(
            text = current?.title ?: "No track selected",
            style = MaterialTheme.typography.headlineMedium,
            color = palette.inkPrimary,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = current?.subtitle?.ifBlank { "Local Audio" } ?: "Local Audio",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        state.errorMessage?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(err, style = MaterialTheme.typography.bodySmall, color = palette.danger)
        }

        Spacer(modifier = Modifier.height(28.dp))

        val maxDur = state.durationMillis.coerceAtLeast(1L).toFloat()
        Slider(
            value = state.positionMillis.coerceIn(0L, state.durationMillis.coerceAtLeast(1L)).toFloat(),
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..maxDur,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.surfaceMuted
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                FileFormatter.formatDuration(state.positionMillis),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
            Text(
                FileFormatter.formatDuration(state.durationMillis),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (state.shuffleEnabled) palette.accent else palette.inkSecondary
                )
            }
            IconButton(onClick = onSkipPrevious, modifier = Modifier.size(52.dp)) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = palette.accent,
                modifier = Modifier
                    .size(70.dp)
                    .luxPressScale(playInteraction, pressedScale = 0.92f)
                    .clip(CircleShape)
                    .clickable(interactionSource = playInteraction, indication = null, onClick = onTogglePlay)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = palette.accentOn,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            IconButton(onClick = onSkipNext, modifier = Modifier.size(52.dp)) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
            IconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat mode",
                    tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) palette.accent else palette.inkSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        val speeds = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(speeds) { speed ->
                LuxPillChip(
                    label = "${speed}x",
                    selected = kotlin.math.abs(state.playbackSpeed - speed) < 0.05f,
                    onClick = { onSetSpeed(speed) }
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.65f))
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = palette.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Queue (${state.queue.size})", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    itemsIndexed(state.queue) { idx, item ->
                        val active = idx == state.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) palette.accentSoft else Color.Transparent)
                                .clickable {
                                    onSelectQueueIndex(idx)
                                    showQueueSheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (active) Icons.Rounded.PlayArrow else Icons.Outlined.AudioFile,
                                null,
                                tint = if (active) palette.accent else palette.inkSecondary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (active) palette.accent else palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
