package com.nuvio.app.features.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.nuvioTypeScale
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_player_brightness
import nuvio.composeapp.generated.resources.compose_player_volume
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val IndicatorShadow = Shadow(Color.Black.copy(alpha = 0.8f), blurRadius = 10f)
private val IndicatorPillColor = Color.Black.copy(alpha = 0.55f)

/**
 * Visual feedback for touch gestures in the cinematic layout. Every indicator is short-lived and
 * drawn with plain shapes over the picture; nothing here samples or processes the video itself.
 * Side positions are physical (left = back/brightness, right = forward/volume) in every locale,
 * matching where the finger is.
 */
@Composable
internal fun CinematicGestureFeedback(
    feedback: GestureFeedbackState,
    horizontalSafePadding: Dp,
    horizontalPadding: Dp,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            when (feedback.icon) {
                GestureFeedbackIcon.Brightness,
                GestureFeedbackIcon.Volume,
                GestureFeedbackIcon.VolumeMuted,
                -> LevelIndicator(
                    feedback = feedback,
                    trackHeight = minOf(maxHeight * 0.42f, 168.dp),
                    modifier = Modifier
                        .align(
                            if (feedback.icon == GestureFeedbackIcon.Brightness) Alignment.CenterStart else Alignment.CenterEnd,
                        )
                        .padding(horizontal = horizontalSafePadding + 28.dp),
                )

                GestureFeedbackIcon.SeekForward, GestureFeedbackIcon.SeekBackward -> {
                    if (feedback.fromDoubleTap) {
                        DoubleTapSeekRipple(
                            feedback = feedback,
                            forward = feedback.icon == GestureFeedbackIcon.SeekForward,
                        )
                    } else {
                        MessagePill(
                            feedback = feedback,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top))
                                .padding(horizontal = horizontalSafePadding + horizontalPadding)
                                .padding(top = 28.dp),
                        )
                    }
                }

                GestureFeedbackIcon.Speed -> SpeedBoostPill(
                    feedback = feedback,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top))
                        .padding(top = 28.dp),
                )

                GestureFeedbackIcon.Zoom, GestureFeedbackIcon.Message -> MessagePill(
                    feedback = feedback,
                    leadingIcon = if (feedback.icon == GestureFeedbackIcon.Zoom) Icons.Rounded.AspectRatio else null,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top))
                        .padding(top = 28.dp),
                )
            }
        }
    }
}

@Composable
private fun feedbackMessage(feedback: GestureFeedbackState): String =
    feedback.messageRes?.let { stringResource(it, *feedback.messageArgs.toTypedArray()) }
        ?: feedback.message.orEmpty()

@Composable
private fun feedbackSecondaryMessage(feedback: GestureFeedbackState): String? =
    feedback.secondaryMessageRes?.let { stringResource(it, *feedback.secondaryMessageArgs.toTypedArray()) }
        ?: feedback.secondaryMessage

/** A rounded pill at the top: the main text, then the colored secondary text (seek offset). */
@Composable
private fun MessagePill(
    feedback: GestureFeedbackState,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val secondary = feedbackSecondaryMessage(feedback)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(IndicatorPillColor)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Text(
            text = feedbackMessage(feedback),
            color = Color.White,
            style = MaterialTheme.nuvioTypeScale.bodyLg.copy(fontWeight = FontWeight.Bold, shadow = IndicatorShadow),
            maxLines = 1,
        )
        if (secondary != null) {
            Text(
                text = secondary,
                color = feedback.secondaryMessageColor ?: Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.nuvioTypeScale.bodyMd.copy(fontWeight = FontWeight.SemiBold, shadow = IndicatorShadow),
                maxLines = 1,
            )
        }
    }
}

/** "2x" with three chevrons that light up in turn while the long press lasts. */
@Composable
private fun SpeedBoostPill(feedback: GestureFeedbackState, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "speedBoostChevrons")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing), RepeatMode.Restart),
        label = "speedBoostPhase",
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(IndicatorPillColor)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = feedbackMessage(feedback),
            color = Color.White,
            style = MaterialTheme.nuvioTypeScale.bodyLg.copy(fontWeight = FontWeight.Bold, shadow = IndicatorShadow),
        )
        Chevrons(phase = { phase }, mirrored = false, size = 16.dp)
    }
}

@Composable
private fun Chevrons(phase: () -> Float, mirrored: Boolean, size: Dp) {
    // The arrows overlap a little, like a single fast-forward mark.
    Row {
        repeat(3) { index ->
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        translationX = -index * size.toPx() * 0.35f
                        val order = if (mirrored) 2 - index else index
                        val distance = kotlin.math.abs(phase() - order)
                        alpha = (1f - distance.coerceAtMost(1f) * 0.7f)
                        if (mirrored) scaleX = -1f
                    },
            )
        }
    }
}

/** Vertical level bar for brightness (left) and volume (right), with the percentage above. */
@Composable
private fun LevelIndicator(
    feedback: GestureFeedbackState,
    trackHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val isBrightness = feedback.icon == GestureFeedbackIcon.Brightness
    val description = stringResource(
        if (isBrightness) Res.string.compose_player_brightness else Res.string.compose_player_volume,
    )
    val level = feedback.level?.coerceIn(0f, 1f) ?: 0f
    val animatedLevel by animateFloatAsState(level, tween(90), label = "cinematicGestureLevel")
    val icon = when (feedback.icon) {
        GestureFeedbackIcon.Brightness -> Icons.Rounded.Brightness6
        GestureFeedbackIcon.VolumeMuted -> Icons.AutoMirrored.Rounded.VolumeOff
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = (level * 100f).roundToInt().toString(),
            color = Color.White,
            style = MaterialTheme.nuvioTypeScale.bodyMd.copy(fontWeight = FontWeight.Bold, shadow = IndicatorShadow),
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(level, 0f..1f)
                }
                .width(8.dp)
                .height(trackHeight)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = 0.28f)),
        ) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(animatedLevel)
                    .background(if (feedback.isDanger) Color(0xFFFF8A80) else Color.White),
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(IndicatorPillColor)
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * The double-tap seek indicator: a soft half-disc on the tapped side, a ripple that restarts on
 * every extra tap, chevrons running in the seek direction and the accumulated amount.
 */
@Composable
private fun DoubleTapSeekRipple(
    feedback: GestureFeedbackState,
    forward: Boolean,
) {
    val ripple = remember { Animatable(0f) }
    // A new tap changes the accumulated amount, which restarts the ripple.
    LaunchedEffect(feedback.icon, feedback.messageArgs) {
        ripple.snapTo(0f)
        ripple.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
    }
    val transition = rememberInfiniteTransition(label = "doubleTapChevrons")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 750, easing = LinearEasing), RepeatMode.Restart),
        label = "doubleTapPhase",
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val regionWidth = maxWidth * 0.42f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val regionPx = regionWidth.toPx()
                    val radius = maxOf(size.height * 0.95f, regionPx * 1.2f)
                    val centerX = if (forward) size.width - regionPx + radius else regionPx - radius
                    val discCenter = Offset(centerX, size.height / 2f)
                    val disc = Path().apply { addOval(Rect(discCenter, radius)) }
                    clipPath(disc) {
                        drawCircle(Color.White.copy(alpha = 0.10f), radius = radius, center = discCenter)
                        val rippleCenter = Offset(
                            if (forward) size.width - regionPx / 2f else regionPx / 2f,
                            size.height / 2f,
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.22f * (1f - ripple.value)),
                            radius = regionPx * 0.9f * ripple.value,
                            center = rippleCenter,
                        )
                    }
                },
        )
        Column(
            modifier = Modifier
                .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
                .width(regionWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Chevrons(phase = { phase }, mirrored = !forward, size = 22.dp)
            Text(
                text = feedbackMessage(feedback),
                color = Color.White,
                style = MaterialTheme.nuvioTypeScale.bodyMd.copy(fontWeight = FontWeight.Bold, shadow = IndicatorShadow),
                modifier = Modifier.offset(y = 2.dp),
            )
        }
    }
}
