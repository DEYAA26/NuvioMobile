package com.nuvio.app.features.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.accentBrush
import com.nuvio.app.core.ui.nuvioTypeScale
import com.nuvio.app.core.ui.themePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_player_chapter_number
import nuvio.composeapp.generated.resources.player_seek_position
import org.jetbrains.compose.resources.stringResource

internal val CinematicTimelineTouchHeight = 40.dp
private val TrackHeight = 4.dp
private val TrackHeightActive = 6.dp
private val ThumbRadius = 7.dp
private val ThumbRadiusActive = 10.dp
private val PreviewFrameWidth = 168.dp
private val PreviewFrameHeight = 94.dp
private val BubbleGap = 18.dp

/**
 * The cinematic seek bar: buffered range, progress, chapter gaps and a thumb that grows while
 * dragging, with a bubble that shows the target time (and a frame when [previewFrames] has one).
 *
 * Playback values are read through providers inside draw and layout blocks, so a position update
 * repaints the bar without recomposing it. The player is asked to seek once, when the finger lifts.
 */
@Composable
internal fun CinematicTimeline(
    durationMs: () -> Long,
    positionMs: () -> Long,
    bufferedPositionMs: () -> Long,
    onScrubChange: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    chapters: List<PlayerChapter> = emptyList(),
    previewFrames: SeekPreviewFrames? = null,
) {
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    val currentDuration by rememberUpdatedState(durationMs)
    val currentOnScrubChange by rememberUpdatedState(onScrubChange)
    val currentOnScrubFinished by rememberUpdatedState(onScrubFinished)
    val isScrubbing = scrubFraction != null
    val thickness by animateFloatAsState(
        targetValue = if (isScrubbing) 1f else 0f,
        animationSpec = tween(durationMillis = if (isScrubbing) 120 else 200),
        label = "cinematicTimelineThickness",
    )
    val accentBrush = MaterialTheme.themePalette.accentBrush()
    val accent = MaterialTheme.colorScheme.primary
    val description = stringResource(Res.string.player_seek_position)

    // Time progresses left to right in every locale, like the rest of the player's timeline.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CinematicTimelineTouchHeight)
                    .semantics { contentDescription = description }
                    .pointerInput(enabled) {
                        if (!enabled) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val duration = currentDuration()
                            if (duration <= 0L || size.width <= 0) return@awaitEachGesture
                            down.consume()
                            var fraction = (down.position.x / size.width).coerceIn(0f, 1f)
                            scrubFraction = fraction
                            currentOnScrubChange((fraction * duration).toLong())
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    val next = (change.position.x / size.width).coerceIn(0f, 1f)
                                    if (next != fraction) {
                                        fraction = next
                                        scrubFraction = next
                                        currentOnScrubChange((next * duration).toLong())
                                    }
                                    change.consume()
                                }
                            } finally {
                                // One seek per gesture, also when the system cancels the touch stream.
                                scrubFraction = null
                                currentOnScrubFinished((fraction * duration).toLong())
                            }
                        }
                    }
                    .drawBehind {
                        val duration = durationMs().coerceAtLeast(0L)
                        val range = duration.coerceAtLeast(1L).toFloat()
                        val played = scrubFraction ?: (positionMs() / range).coerceIn(0f, 1f)
                        val buffered = (bufferedPositionMs() / range).coerceIn(0f, 1f)
                        val trackHeight = lerpPx(TrackHeight.toPx(), TrackHeightActive.toPx(), thickness)
                        val thumbRadius = lerpPx(ThumbRadius.toPx(), ThumbRadiusActive.toPx(), thickness)
                        val horizontalInset = ThumbRadiusActive.toPx()
                        val trackWidth = (size.width - horizontalInset * 2).coerceAtLeast(0f)
                        val top = size.height / 2f - trackHeight / 2f
                        val corner = CornerRadius(trackHeight / 2f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.24f),
                            topLeft = Offset(horizontalInset, top),
                            size = Size(trackWidth, trackHeight),
                            cornerRadius = corner,
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.42f),
                            topLeft = Offset(horizontalInset, top),
                            size = Size(trackWidth * buffered, trackHeight),
                            cornerRadius = corner,
                        )
                        drawRoundRect(
                            brush = accentBrush,
                            topLeft = Offset(horizontalInset, top),
                            size = Size(trackWidth * played, trackHeight),
                            cornerRadius = corner,
                        )
                        if (duration > 0L) {
                            val gap = 2.dp.toPx()
                            chapters.forEach { chapter ->
                                val chapterFraction = chapter.startMs / range
                                if (chapterFraction <= 0f || chapterFraction >= 1f) return@forEach
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.7f),
                                    topLeft = Offset(horizontalInset + trackWidth * chapterFraction - gap / 2f, top),
                                    size = Size(gap, trackHeight),
                                )
                            }
                        }
                        if (enabled && duration > 0L) {
                            val center = Offset(horizontalInset + trackWidth * played, size.height / 2f)
                            if (thickness > 0f) {
                                drawCircle(
                                    color = accent.copy(alpha = 0.25f * thickness),
                                    radius = thumbRadius * 2f,
                                    center = center,
                                )
                            }
                            drawCircle(color = accent, radius = thumbRadius, center = center)
                        }
                    },
            )

            if (isScrubbing) {
                SeekBubble(
                    fraction = { scrubFraction ?: 0f },
                    durationMs = durationMs,
                    chapters = chapters,
                    previewFrames = previewFrames,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }
}

/** The bubble above the thumb: preview frame when available, target time and chapter title. */
@Composable
private fun SeekBubble(
    fraction: () -> Float,
    durationMs: () -> Long,
    chapters: List<PlayerChapter>,
    previewFrames: SeekPreviewFrames?,
    modifier: Modifier = Modifier,
) {
    val targetMs = (fraction() * durationMs()).toLong()
    var frame by remember(previewFrames) { mutableStateOf<ImageBitmap?>(null) }
    if (previewFrames != null) {
        LaunchedEffect(previewFrames) {
            snapshotFlow { seekPreviewBucket((fraction() * durationMs()).toLong()) }
                .collectLatest { bucket ->
                    // Short pause so a fast drag only decodes where the finger settles.
                    delay(PreviewDecodeDebounceMs)
                    previewFrames.frameAt(bucket)?.let { frame = it }
                }
        }
    }
    val settings by PlayerSettingsRepository.uiState.collectAsState()
    val chapterIndex = if (settings.chapterTitleEnabled) PlayerChapters.indexAt(chapters, targetMs) else -1
    val chapterTitle = if (chapterIndex >= 0) {
        chapters[chapterIndex].title ?: stringResource(Res.string.compose_player_chapter_number, chapterIndex + 1)
    } else {
        null
    }
    val textShadow = Shadow(Color.Black.copy(alpha = 0.85f), blurRadius = 10f)

    Column(
        modifier = modifier.layout { measurable, constraints ->
            val trackWidth = constraints.maxWidth
            val placeable = measurable.measure(Constraints())
            val inset = ThumbRadiusActive.roundToPx()
            val center = inset + ((trackWidth - inset * 2) * fraction()).toInt()
            val x = (center - placeable.width / 2).coerceIn(0, (trackWidth - placeable.width).coerceAtLeast(0))
            // Takes no space: the bubble floats above the bar without moving the controls.
            layout(0, 0) {
                placeable.place(x, -placeable.height - BubbleGap.roundToPx() + CinematicTimelineTouchHeight.roundToPx() / 2)
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val currentFrame = frame
        if (currentFrame != null) {
            Image(
                bitmap = currentFrame,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(PreviewFrameWidth, PreviewFrameHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp)),
            )
        }
        Column(
            modifier = Modifier
                .widthIn(max = 220.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = formatPlaybackTime(targetMs),
                color = Color.White,
                style = MaterialTheme.nuvioTypeScale.bodyLg.copy(fontWeight = FontWeight.Bold, shadow = textShadow),
                maxLines = 1,
            )
            if (chapterTitle != null) {
                Text(
                    text = chapterTitle,
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.nuvioTypeScale.labelSm.copy(shadow = textShadow),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A playback time label that recomposes on its own when [text] changes, not its parent. */
@Composable
internal fun CinematicTimeLabel(
    text: () -> String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 44.dp,
) {
    Row(modifier = modifier.widthIn(min = minWidth), horizontalArrangement = Arrangement.Center) {
        Text(
            text = text(),
            color = Color.White,
            style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
                shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 6f),
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Remaining time shown after the bar, with a minus sign. */
internal fun formatRemainingPlaybackTime(positionMs: Long, durationMs: Long): String {
    if (durationMs <= 0L) return "--:--"
    val remainingMs = (durationMs - positionMs.coerceAtLeast(0L)).coerceAtLeast(0L)
    return "-${formatPlaybackTime(remainingMs)}"
}

private fun lerpPx(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction

private const val PreviewDecodeDebounceMs = 60L
