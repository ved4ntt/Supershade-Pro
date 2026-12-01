package com.supershade.plus

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import com.supershade.domain.media.MediaState
import com.supershade.haptics.LocalSuperHaptics
import com.supershade.haptics.SuperHaptics
import com.supershade.ui.shade.AudioOutputChip
import com.supershade.ui.theme.LocalShadeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ====================================================================================
// The Quick Panel media player as One UI 9 draws it: the album art fills the card with the
// song's name, artist and album on top of it, the seek bar is a colourful wave that takes its
// colours from the artwork and moves while the music plays, the controls are circular buttons,
// the player's own extras (shuffle, like, repeat) sit loose beside them, and the output chip
// reads "This Phone". All of it changes colour with the song.
// ====================================================================================

private class PlayerColors(val base: Color, val vibrant: Color, val light: Color, val soft: Color)

/** [c] lifted toward white until it reads as a glow on a dark card. */
private fun bright(c: Color, floor: Float = 0.45f): Color =
    if (c.luminance() >= floor) c else lerp(c, Color.White, (floor - c.luminance()).coerceIn(0f, 0.65f) + 0.15f)

@Composable
private fun rememberPlayerColors(art: Bitmap?, fallback: Color): PlayerColors {
    val colors by produceState(
        initialValue = PlayerColors(fallback, Color.White, Color.White, Color.White),
        key1 = art,
    ) {
        value = if (art == null || art.isRecycled) {
            PlayerColors(fallback, Color.White, Color.White, Color.White)
        } else {
            withContext(Dispatchers.Default) {
                try {
                    val palette = Palette.from(art).generate()
                    val fb = fallback.toArgb()
                    val dominant = palette.getDominantColor(fb)
                    val base = Color(palette.getDarkMutedColor(palette.getMutedColor(dominant)))
                    val vibrant = Color(palette.getVibrantColor(palette.getLightVibrantColor(dominant)))
                    val light = Color(palette.getLightVibrantColor(palette.getVibrantColor(dominant)))
                    val soft = Color(palette.getLightMutedColor(palette.getMutedColor(dominant)))
                    PlayerColors(base, bright(vibrant), bright(light, 0.6f), bright(soft, 0.55f))
                } catch (_: Exception) {
                    PlayerColors(fallback, Color.White, Color.White, Color.White)
                }
            }
        }
    }
    return colors
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
}

/** A round button as One UI 9 has them: a soft circle, or filled with the song's colour for play. */
@Composable
private fun PlayerCircleButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    fill: Color,
    iconTint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .squeezeClick(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(size * 0.5f))
    }
}

/**
 * The wavy seek bar. The played part is a wave in the song's colours that moves while it plays
 * and settles flat when paused; the rest is a flat line. Tap or drag to seek. [position] is read
 * where it is drawn, so the bar moves every frame without recomposing anything.
 */
@Composable
private fun WavyProgress(
    position: () -> Long,
    duration: Long,
    playing: Boolean,
    colors: List<Color>,
    onSeek: (Long) -> Unit,
    onTick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var seeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableStateOf(0f) }
    val latestSeek by rememberUpdatedState(onSeek)
    val latestTick by rememberUpdatedState(onTick)
    val amplitude by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow),
        label = "waveAmplitude",
    )
    val knob by animateFloatAsState(
        targetValue = if (seeking) 1.6f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "waveKnob",
    )
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "wavePhase",
    )
    val track = Color.White.copy(alpha = 0.30f)

    Canvas(
        modifier = modifier
            .height(36.dp)
            .pointerInput(duration) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    seeking = true
                    seekFraction = (down.position.x / w).coerceIn(0f, 1f)
                    var lastStep = (seekFraction * 20).toInt()
                    latestTick()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            latestSeek((seekFraction * duration).toLong())
                            break
                        }
                        change.consume()
                        seekFraction = (change.position.x / w).coerceIn(0f, 1f)
                        val step = (seekFraction * 20).toInt()
                        if (step != lastStep) {
                            latestTick()
                            lastStep = step
                        }
                    }
                    seeking = false
                }
            },
    ) {
        val fraction = if (seeking) seekFraction else (position().toFloat() / max(duration, 1L)).coerceIn(0f, 1f)
        val w = size.width
        val midY = size.height / 2f
        val stroke = 4.dp.toPx()
        val endX = (w * fraction).coerceIn(0f, w)
        // Only follow the phase while the wave is showing, so a paused bar redraws nothing.
        val ph = if (amplitude > 0.002f) phase else 0f
        val amp = 4.5.dp.toPx() * amplitude
        val wavelength = 30.dp.toPx()
        fun waveY(x: Float): Float = midY + amp * sin(2.0 * PI * x / wavelength - ph).toFloat()

        // The part still to play: a flat line.
        drawLine(track, Offset(endX, midY), Offset(w, midY), strokeWidth = stroke, cap = StrokeCap.Round)
        // The part played: the wave, in the song's colours.
        if (endX > 0.5f) {
            val path = Path()
            path.moveTo(0f, waveY(0f))
            var x = 0f
            while (x < endX) {
                x = min(x + 3f, endX)
                path.lineTo(x, waveY(x))
            }
            val brush = if (colors.size >= 2) {
                Brush.horizontalGradient(colors, startX = 0f, endX = max(endX, 1f))
            } else {
                Brush.horizontalGradient(listOf(Color.White, Color.White))
            }
            drawPath(path, brush, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        drawCircle(Color.White, radius = 6.dp.toPx() * knob, center = Offset(endX, waveY(endX)))
    }
}

/** The song's time, redrawn once a second, not every frame. */
@Composable
private fun TimeText(position: () -> Long, countDown: Boolean, duration: Long, seconds: Boolean = true) {
    val shown by remember(position, duration) { derivedStateOf { position() / 1000L } }
    Text(
        text = if (countDown) formatTime(duration) else formatTime(shown * 1000L),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
        color = Color.White.copy(alpha = 0.78f),
    )
}

/**
 * The One UI 9 Quick Panel media player. [collapsed] is the single-row form (art, name, play).
 */
@Composable
fun OneUi9Player(
    media: MediaState,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalSuperHaptics.current ?: remember(context) { SuperHaptics(context) }
    val mediaRepo = org.koin.compose.koinInject<com.supershade.domain.media.MediaRepository>()
    val shade = org.koin.compose.koinInject<com.supershade.viewmodel.ShadeViewModel>()
    val extras = rememberMediaExtras()

    val fallback = MaterialTheme.colorScheme.surfaceVariant
    val colors = rememberPlayerColors(media.albumArt, fallback)
    val base by animateColorAsState(colors.base, tween(700), label = "playerBase")
    val vibrant by animateColorAsState(colors.vibrant, tween(700), label = "playerVibrant")
    val light by animateColorAsState(colors.light, tween(700), label = "playerLight")
    val soft by animateColorAsState(colors.soft, tween(700), label = "playerSoft")

    val duration = media.duration
    // The song's place, run on from the last answer while it plays (read in the draw phase and by TimeText).
    var clock by remember { mutableStateOf(media.position) }
    LaunchedEffect(media.position, media.isPlaying, media.title) {
        // The player's own snapshots come once a second: only re-anchor to one when the clock has
        // really drifted (a seek, a new song, a pause), so the wave never steps back a hair each second.
        val from = if (!media.isPlaying || abs(clock - media.position) > 400L) media.position else clock
        clock = from
        if (media.isPlaying && duration > 0L) {
            val start = SystemClock.elapsedRealtime()
            while (true) {
                withFrameMillis { }
                clock = (from + (SystemClock.elapsedRealtime() - start)).coerceAtMost(duration)
            }
        }
    }
    val position: () -> Long = { clock }

    val appLabel = remember(media.packageName) {
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(media.packageName, 0)).toString()
        } catch (_: Exception) {
            "Media"
        }
    }
    val appIcon = remember(media.packageName) {
        try {
            context.packageManager.getApplicationIcon(media.packageName).toBitmap(48, 48, Bitmap.Config.ARGB_8888)
        } catch (_: Exception) {
            null
        }
    }
    val openPlayer = { if (openPlayerApp(context, mediaRepo, null)) shade.close() }
    val shape = RoundedCornerShape(28.dp)
    val art = media.albumArt?.takeIf { !it.isRecycled }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(shape)
            .background(base.copy(alpha = 0.92f))
            .animateContentSize(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)),
    ) {
        // The art fills the card, the text sits on it (One UI 9), a dark wash keeps it legible.
        if (art != null) {
            Image(
                bitmap = art.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().graphicsLayer { alpha = 0.50f },
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(base.copy(alpha = 0.10f), base.copy(alpha = 0.55f), base.copy(alpha = 0.88f))
                    )
                )
        )

        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            // Header: the app, the output ("This Phone"), and the fold.
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    appLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                AudioOutputChip(packageName = media.packageName, theme = LocalShadeTheme.current)
                Spacer(Modifier.width(6.dp))
                val turn by animateFloatAsState(
                    targetValue = if (collapsed) 180f else 0f,
                    animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
                    label = "foldTurn",
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .squeezeClick {
                            haptics.lightTap()
                            onToggleCollapse()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = if (collapsed) "Expand" else "Collapse",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp).rotate(turn),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            // Song: name, artist and album over the art.
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (art != null) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(if (collapsed) 52.dp else 88.dp)
                            .clip(RoundedCornerShape(if (collapsed) 16.dp else 22.dp))
                            .clickable(onClickLabel = "Open the player") { openPlayer() },
                    )
                    Spacer(Modifier.width(14.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClickLabel = "Open the player") { openPlayer() },
                ) {
                    Text(
                        media.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = if (collapsed) 16.sp else 19.sp, fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = if (collapsed) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        media.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!collapsed && media.album.isNotBlank()) {
                        Text(
                            media.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (collapsed) {
                    Spacer(Modifier.width(10.dp))
                    PlayPauseButton(media.isPlaying, 46.dp, light, haptics, onPlayPause)
                }
            }

            if (!collapsed) {
                if (duration > 0L) {
                    Spacer(Modifier.height(8.dp))
                    WavyProgress(
                        position = position,
                        duration = duration,
                        playing = media.isPlaying,
                        colors = listOf(soft, light, vibrant),
                        onSeek = onSeek,
                        onTick = { haptics.segmentTick() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        TimeText(position, countDown = false, duration = duration)
                        TimeText(position, countDown = true, duration = duration)
                    }
                }
                Spacer(Modifier.height(6.dp))
                // Controls: round buttons in the middle, the player's own extras loose at the sides.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.Start),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (button in extras) {
                            if (button.kind != MediaExtras.Kind.Repeat) MediaExtraButton(button, 36.dp, Color.White) { haptics.lightTap() }
                        }
                    }
                    PlayerCircleButton(Icons.Rounded.SkipPrevious, "Previous", 48.dp, Color.White.copy(alpha = 0.16f), Color.White) {
                        haptics.lightTap()
                        onSkipPrevious()
                    }
                    Spacer(Modifier.width(12.dp))
                    PlayPauseButton(media.isPlaying, 60.dp, light, haptics, onPlayPause)
                    Spacer(Modifier.width(12.dp))
                    PlayerCircleButton(Icons.Rounded.SkipNext, "Next", 48.dp, Color.White.copy(alpha = 0.16f), Color.White) {
                        haptics.lightTap()
                        onSkipNext()
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (button in extras) {
                            if (button.kind == MediaExtras.Kind.Repeat) MediaExtraButton(button, 36.dp, Color.White) { haptics.lightTap() }
                        }
                    }
                }
            }
        }
    }
}

/** Play/pause: filled with the song's colour, the icon turning into the other as it flips. */
@Composable
private fun PlayPauseButton(playing: Boolean, size: Dp, fill: Color, haptics: SuperHaptics, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .squeezeClick {
                if (!playing) haptics.tileToggleOn() else haptics.tileToggleOff()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = playing,
            transitionSpec = {
                (scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), initialScale = 0.5f) + fadeIn(tween(120))) togetherWith
                    (scaleOut(tween(100), targetScale = 0.5f) + fadeOut(tween(90)))
            },
            label = "playPauseIcon",
        ) { isPlaying ->
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.Black.copy(alpha = 0.86f),
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}
